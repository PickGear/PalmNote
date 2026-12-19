package com.palmnote.data.repository

import android.content.Context
import android.net.Uri
import com.palmnote.app.BuildConfig
import androidx.room.withTransaction
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.dao.ExchangeRateDao
import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.CurrencyConverter
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.ExchangeRateResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 汇率表唯一入口：手动维护 / 文件导入 / 联网更新（用户开关控制，默认关闭）。
 *
 * 表内统一存「1 外币 = x CNY（固定锚点）」的十进制字符串并保留每天的历史记录；
 * 对用户展示、手动编辑与导入仍以当前本位币计价（写入前按交叉汇率换算成锚点汇率）。
 * 切换本位币不再清空历史汇率，历史账单可按账单当天汇率重新评估。
 */
@Singleton
class ExchangeRateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ExchangeRateDao,
    private val preferencesManager: PreferencesManager,
    private val appDatabase: AppDatabase
) {

    companion object {
        private const val RATE_API = "https://open.er-api.com/v6/latest/"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000

        data class ParsedRate(val currency: String, val rate: String, val effectiveOn: Long)

        /** 解析导入文件（文件金额语义为 1 外币 = x 当前本位币）：
         * 支持 JSON `{ "USD": "7.125", ... }` 与 CSV `USD,7.125[,2026-12-15]`。 */
        @Suppress("CyclomaticComplexMethod", "LoopWithTooManyJumpStatements")
        internal fun parseImport(text: String, defaultDay: Long): List<ParsedRate> {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) throw IOException("文件为空")
            val result = mutableListOf<ParsedRate>()
            if (trimmed.startsWith("{")) {
                val json = JSONObject(trimmed)
                val keys = json.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val code = key.uppercase()
                    if (CurrencyMeta.ofOrNull(code) == null) continue
                    val normalized = normalizeRate(json.opt(key)?.toString() ?: continue) ?: continue
                    result += ParsedRate(code, normalized, defaultDay)
                }
            } else {
                trimmed.lineSequence().forEach { line ->
                    val clean = line.trim()
                    if (clean.isEmpty() || clean.startsWith("#")) return@forEach
                    val parts = clean.split(',').map { it.trim() }
                    if (parts.size < 2) return@forEach
                    val code = parts[0].uppercase()
                    if (CurrencyMeta.ofOrNull(code) == null) return@forEach
                    val normalized = normalizeRate(parts.getOrElse(1) { "" }) ?: return@forEach
                    val day = parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.let { rawDay ->
                        rawDay.toLongOrNull() ?: runCatching { LocalDate.parse(rawDay).toEpochDay() }
                            .getOrElse { defaultDay }
                    } ?: defaultDay
                    result += ParsedRate(code, normalized, day)
                }
            }
            if (result.isEmpty()) throw IOException("没有识别到有效汇率（需为支持的币种代码 + 大于 0 的汇率）")
            return result
        }

        private fun normalizeRate(raw: String): String? {
            val rate = CurrencyConverter.parseRate(raw) ?: return null
            return rate.stripTrailingZeros().toPlainString()
        }

        /**
         * 公开接口 `/v6/latest/CNY` 返回的是「1 CNY = x 外币」，
         * 而 `exchange_rates.rateToAnchor` 的约定是「1 外币 = x CNY（锚点）」，这里必须取倒数。
         * 例：接口返回 USD=0.1389 → 入库 1 USD = 7.2 CNY。
         */
        internal fun apiRateToBase(apiValue: String): String? {
            val apiRate = CurrencyConverter.parseRate(apiValue) ?: return null
            return BigDecimal.ONE
                .divide(apiRate, 12, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        }

        private fun readStream(input: java.io.InputStream): String {
            try {
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
                return out.toString("UTF-8")
            } finally {
                input.close()
            }
        }
    }

    /**
     * 一次性清理旧版本反向写入的 AUTO 汇率（1 外币 = x 本位币 曾误存为 1 本位币 = x 外币）。
     * 只清 `AUTO`，不动手动录入/导入的汇率；清完后把上次更新时间归零，让自动更新可以立即重拉。
     */
    suspend fun purgeLegacyReversedAutoRatesOnce() = withContext(Dispatchers.IO) {
        migrationMutex.withLock {
            if (preferencesManager.exchangeRateAutoDirectionFixed.first()) return@withLock
            dao.deleteBySource(ExchangeRate.SOURCE_AUTO)
            preferencesManager.setLastExchangeRateUpdateAt(0L)
            preferencesManager.setExchangeRateAutoDirectionFixed(true)
        }
    }

    private val migrationMutex = Mutex()

    /**
     * 一次性把旧版本「相对当前本位币」的汇率表换算为「相对固定锚点 CNY」。
     * 旧版本若本位币非 CNY，表中包含 CNY 行（1 CNY = y 旧本位币），用它把每行反推为 CNY 锚点汇率。
     */
    @Suppress("LongMethod")
    suspend fun migrateRatesToAnchorOnce() = withContext(Dispatchers.IO) {
        migrationMutex.withLock {
            if (preferencesManager.exchangeRateAnchorMigrated.first()) return@withLock
            val oldBase = preferencesManager.baseCurrency.first()
            if (oldBase != ExchangeRateResolver.ANCHOR_CURRENCY) {
                val rows = dao.getAllOnce()
                val cnyRows = rows.filter { it.currency.equals(ExchangeRateResolver.ANCHOR_CURRENCY, true) }
                    .sortedBy { it.effectiveOn }
                // 旧表非空却没有 CNY 桥梁行（非 CNY 本位币、只手动录过其他币种）：
                // 无法把旧口径「相对旧本位币」反推成锚点「相对 CNY」。此时保留原表，
                // 且**不写迁移标记** —— 否则会把旧口径表误标为已迁移，后续 toAnchorRate
                // 当成锚点汇率使用，产生静默错账。等用户补录/同步到 CNY 汇率后下次再迁移。
                // 迁移成功后锚点表本来就不含 CNY 行（换算时已滤掉），重跑同样走这里：
                // 表保留、标记依赖已落盘的值，绝不会二次清空。
                if (rows.isNotEmpty() && cnyRows.isEmpty()) return@withLock
                val cnyToday = cnyRows.lastOrNull()?.let { CurrencyConverter.parseRate(it.rateToAnchor) }
                fun cnyAt(day: Long): BigDecimal? = cnyRows.filter { it.effectiveOn <= day }
                    .maxByOrNull { it.effectiveOn }
                    ?.let { CurrencyConverter.parseRate(it.rateToAnchor) }
                    ?: cnyToday
                val converted = rows.mapNotNull { row ->
                    if (row.currency.equals(ExchangeRateResolver.ANCHOR_CURRENCY, true)) return@mapNotNull null
                    if (row.currency.equals(oldBase, true)) return@mapNotNull null
                    val oldRate = CurrencyConverter.parseRate(row.rateToAnchor) ?: return@mapNotNull null
                    val cnyRate = cnyAt(row.effectiveOn) ?: return@mapNotNull null
                    val anchorRate = oldRate.divide(cnyRate, 12, RoundingMode.HALF_UP).stripTrailingZeros()
                    row.copy(rateToAnchor = anchorRate.toPlainString())
                }
                // clearAll 与 upsertAll 必须同一事务：若只清不写时进程中断，汇率表被清空且
                // 迁移标记尚未落盘，下次启动会对空表重跑、用户手动汇率永久丢失。
                // converted 为空说明表已是锚点口径（重跑场景）——此时绝不 clearAll，
                // 否则会把已经迁移好的汇率再次清空；直接跳过、交给下方打标记即可（幂等）。
                if (converted.isNotEmpty()) {
                    appDatabase.withTransaction {
                        dao.clearAll()
                        dao.upsertAll(converted)
                    }
                }
            }
            preferencesManager.setExchangeRateAnchorMigrated(true)
        }
    }

    fun observeAll(): Flow<List<ExchangeRate>> = dao.getAll()

    fun latestFlow(currency: String): Flow<ExchangeRate?> = dao.latestFlow(currency)

    suspend fun latest(currency: String): ExchangeRate? = dao.latest(currency)

    suspend fun effectiveOnOrBefore(currency: String, day: Long): ExchangeRate? =
        dao.effectiveOnOrBefore(currency, day)

    /** 把「1 currency = x 当前本位币」换算为锚点汇率（1 currency = ? CNY）后写入。 */
    private suspend fun toAnchorRate(
        displayRate: BigDecimal,
        baseCurrency: String,
        effectiveOn: Long,
        existingRates: List<ExchangeRate>,
        today: Long
    ): BigDecimal {
        if (baseCurrency.equals(ExchangeRateResolver.ANCHOR_CURRENCY, true)) return displayRate
        val baseAnchor = ExchangeRateResolver.anchorRate(existingRates, baseCurrency, effectiveOn)
            ?: ExchangeRateResolver.anchorRate(existingRates, baseCurrency, today)
            ?: throw IOException("缺少 $baseCurrency 汇率，请先更新汇率或手动导入")
        return displayRate.multiply(baseAnchor).setScale(12, RoundingMode.HALF_UP).stripTrailingZeros()
    }

    suspend fun editManual(currency: String, rateToBase: String, effectiveOn: Long) {
        val meta = CurrencyMeta.ofOrNull(currency)
        require(meta != null) { "Unsupported currency" }
        val displayRate = CurrencyConverter.parseRate(rateToBase) ?: error("汇率必须大于 0")
        val base = preferencesManager.baseCurrency.first()
        if (meta.code == base) return
        val today = LocalDate.now().toEpochDay()
        val anchorRate = toAnchorRate(displayRate, base, effectiveOn, dao.getAllOnce(), today)
        dao.upsert(
            ExchangeRate(
                currency = meta.code,
                rateToAnchor = anchorRate.stripTrailingZeros().toPlainString(),
                effectiveOn = effectiveOn,
                source = ExchangeRate.SOURCE_MANUAL,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * 更换本位币（随时可切，有汇率即可；汇率表保留全部历史，不再清空重建）：
     * - 账单/回收站按「账单当天（缺失时回退今天）的锚点交叉汇率」从不可变 `walletAmount` 重算，
     *   反复切换不会产生连续舍入漂移；
     * - 预算/资产/计划清单无交易日期，按今天的交叉汇率统一换算；
     * - 原币金额、账户扣款金额与钱包余额不动；报表 SQL 继续按 baseAmount 聚合。
     */
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    suspend fun changeBaseCurrency(newBase: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val meta = CurrencyMeta.ofOrNull(newBase) ?: throw IOException("不支持的币种")
            val oldBase = preferencesManager.baseCurrency.first()
            if (oldBase == meta.code) return@withContext Result.success(Unit)
            val today = LocalDate.now().toEpochDay()
            val rates = dao.getAllOnce()
            if (!meta.code.equals(ExchangeRateResolver.ANCHOR_CURRENCY, true) &&
                ExchangeRateResolver.anchorRate(rates, meta.code, today) == null
            ) {
                throw IOException("缺少 ${meta.code} 汇率，请先更新汇率或手动导入")
            }
            val oldBaseMeta = CurrencyMeta.of(oldBase)
            val newBaseMeta = meta
            val baseCross = ExchangeRateResolver.resolveCross(rates, oldBase, meta.code, today)
                ?: throw IOException("缺少 ${oldBase} → ${meta.code} 汇率，请先更新汇率或手动导入")
            val oldToNew = baseCross.rate
            fun convertToday(amount: Long): Long =
                CurrencyConverter.convertMinor(amount, oldBaseMeta, newBaseMeta, oldToNew)
            fun dayOf(millis: Long): Long = java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
            fun resolveBill(walletCurrency: String, walletAmount: Long, billDate: Long): Pair<Long, ExchangeRateResolver.RateInfo>? {
                val walletMeta = CurrencyMeta.ofOrNull(walletCurrency) ?: CurrencyMeta.CNY
                val billDay = dayOf(billDate)
                val info = ExchangeRateResolver.resolveCrossWithFallback(
                    rates, walletCurrency, meta.code, billDay, today
                ) ?: return null
                return CurrencyConverter.convertMinor(walletAmount, walletMeta, newBaseMeta, info.rate) to info
            }
            appDatabase.withTransaction {
                val bills = appDatabase.billDao().getAllBillsOnce()
                val updatedBills = bills.mapNotNull { bill ->
                    if (bill.baseCurrency == meta.code) return@mapNotNull null
                    val resolved = resolveBill(bill.walletCurrency, bill.walletAmount, bill.date)
                    if (resolved != null) {
                        val (newAmount, info) = resolved
                        bill.copy(
                            baseCurrency = meta.code,
                            baseAmount = newAmount,
                            rateWalletToBase = ExchangeRateResolver.formatRate(info.rate),
                            rateDate = info.effectiveOn.takeIf { it > 0 } ?: dayOf(bill.date),
                            rateSource = info.source
                        )
                    } else {
                        bill.copy(
                            baseCurrency = meta.code,
                            baseAmount = convertToday(bill.baseAmount),
                            rateDate = today,
                            rateSource = baseCross.source
                        )
                    }
                }
                if (updatedBills.isNotEmpty()) appDatabase.billDao().updateBills(updatedBills)

                val recycleBills = appDatabase.billRecycleBinDao().getAllOnce()
                val updatedRecycle = recycleBills.mapNotNull { bill ->
                    if (bill.baseCurrency == meta.code) return@mapNotNull null
                    val resolved = resolveBill(bill.walletCurrency, bill.walletAmount, bill.date)
                    if (resolved != null) {
                        val (newAmount, info) = resolved
                        bill.copy(
                            baseCurrency = meta.code,
                            baseAmount = newAmount,
                            rateWalletToBase = ExchangeRateResolver.formatRate(info.rate),
                            rateDate = info.effectiveOn.takeIf { it > 0 } ?: dayOf(bill.date),
                            rateSource = info.source
                        )
                    } else {
                        bill.copy(
                            baseCurrency = meta.code,
                            baseAmount = convertToday(bill.baseAmount),
                            rateDate = today,
                            rateSource = baseCross.source
                        )
                    }
                }
                if (updatedRecycle.isNotEmpty()) appDatabase.billRecycleBinDao().updateAll(updatedRecycle)

                val budgets = appDatabase.budgetDao().getAllBudgetsOnce()
                val updatedBudgets = budgets.map { it.copy(totalBudget = convertToday(it.totalBudget)) }
                if (updatedBudgets.isNotEmpty()) appDatabase.budgetDao().updateBudgets(updatedBudgets)

                val assets = appDatabase.assetDao().getAllAssetsOnce()
                val updatedAssets = assets.map {
                    it.copy(
                        purchasePrice = convertToday(it.purchasePrice),
                        currentValue = convertToday(it.currentValue),
                        soldPrice = it.soldPrice?.let { price -> convertToday(price) }
                    )
                }
                if (updatedAssets.isNotEmpty()) appDatabase.assetDao().updateAssets(updatedAssets)

                val recycleAssets = appDatabase.assetRecycleBinDao().getAllOnce()
                val updatedRecycleAssets = recycleAssets.map {
                    it.copy(
                        purchasePrice = convertToday(it.purchasePrice),
                        currentValue = convertToday(it.currentValue),
                        soldPrice = it.soldPrice?.let { price -> convertToday(price) }
                    )
                }
                if (updatedRecycleAssets.isNotEmpty()) {
                    appDatabase.assetRecycleBinDao().updateAll(updatedRecycleAssets)
                }

                val planItems = appDatabase.planListItemDao().getAllItemsOnce()
                val updatedPlanItems = planItems.map {
                    it.copy(unitPrice = it.unitPrice?.let { price -> convertToday(price) })
                }
                if (updatedPlanItems.isNotEmpty()) {
                    appDatabase.planListItemDao().updateItems(updatedPlanItems)
                }
            }
            preferencesManager.setBaseCurrency(meta.code)
            CurrencyUtils.baseCurrency = meta.code
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "切换本位币失败", e))
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val text = context.contentResolver.openInputStream(uri)?.let { readStream(it) }
                ?: throw IOException("无法读取文件")
            val today = LocalDate.now().toEpochDay()
            val base = preferencesManager.baseCurrency.first()
            val parsed = parseImport(text, today)
            val existing = dao.getAllOnce()
            val now = System.currentTimeMillis()
            val converted = parsed.mapNotNull { item ->
                if (item.currency.equals(base, true)) return@mapNotNull null
                val parsedRate = CurrencyConverter.parseRate(item.rate) ?: return@mapNotNull null
                val anchorRate = toAnchorRate(
                    parsedRate, base, item.effectiveOn, existing, today
                )
                ExchangeRate(
                    currency = item.currency,
                    rateToAnchor = anchorRate.stripTrailingZeros().toPlainString(),
                    effectiveOn = item.effectiveOn,
                    source = ExchangeRate.SOURCE_IMPORT,
                    updatedAt = now
                )
            }
            if (converted.isEmpty()) throw IOException("没有可导入的汇率（本位币自身无需导入）")
            dao.upsertAll(converted)
            Result.success(converted.size)
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "导入失败", e))
        }
    }

    /**
     * 从公开汇率接口拉取固定锚点（CNY）基准的汇率并保留每日历史（仅覆盖 [CurrencyMeta.supported]）。
     * 接口返回「1 CNY = x 外币」，入表取倒数换算为「1 外币 = x CNY」（见 [apiRateToBase]）。
     * 与展示本位币无关，切换本位币不会清空历史；缺网络/解析失败返回 failure。
     */
    suspend fun syncFromNetwork(): Result<Int> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val anchor = ExchangeRateResolver.ANCHOR_CURRENCY
            val url = RATE_API + anchor
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "PalmNote/${BuildConfig.VERSION_NAME}")
            }
            conn = c
            val code = c.responseCode
            if (code != 200) throw IOException("更新失败（HTTP $code）")
            val body = readStream(c.inputStream)
            val json = JSONObject(body)
            if (json.optString("result") != "success") {
                throw IOException(json.optString("error-type").ifBlank { "汇率接口返回失败" })
            }
            val rates = json.optJSONObject("rates") ?: throw IOException("汇率数据为空")
            val today = LocalDate.now().toEpochDay()
            val now = System.currentTimeMillis()
            val list = mutableListOf<ExchangeRate>()
            CurrencyMeta.supported.forEach { meta ->
                if (meta.code == anchor) return@forEach
                val raw = rates.opt(meta.code)?.toString() ?: return@forEach
                val rateToAnchor = apiRateToBase(raw) ?: return@forEach
                list += ExchangeRate(
                    currency = meta.code,
                    rateToAnchor = rateToAnchor,
                    effectiveOn = today,
                    source = ExchangeRate.SOURCE_AUTO,
                    updatedAt = now
                )
            }
            if (list.isEmpty()) throw IOException("没有可用的汇率数据")
            dao.upsertAll(list)
            preferencesManager.setLastExchangeRateUpdateAt(now)
            Result.success(list.size)
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "网络不可用", e))
        } finally {
            conn?.disconnect()
        }
    }
}
