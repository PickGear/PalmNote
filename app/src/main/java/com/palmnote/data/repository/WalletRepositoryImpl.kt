package com.palmnote.data.repository
import javax.inject.Inject
import dagger.hilt.android.qualifiers.ApplicationContext

import android.content.Context
import androidx.room.withTransaction
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.dao.ExchangeRateDao
import com.palmnote.data.db.dao.WalletDao
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.CurrencyConverter
import com.palmnote.ui.bills.defaultInstallWalletPresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import com.palmnote.domain.event.DomainEvent
import com.palmnote.domain.repository.BillRepository
import com.palmnote.domain.repository.WalletRepository

/** 演示模式下钱包同样分流：只暴露示例钱包，余额也只算示例（见 AssetRepositoryImpl 说明）。 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class WalletRepositoryImpl @Inject constructor(
    private val walletDao: WalletDao,
    private val billRepository: BillRepository,
    private val appDatabase: AppDatabase,
    @ApplicationContext private val context: Context,
    private val eventBus: com.palmnote.domain.event.EventBus,
    private val preferencesManager: com.palmnote.data.datastore.PreferencesManager,
    private val exchangeRateDao: ExchangeRateDao
) : WalletRepository {

    private fun scopedList(source: kotlinx.coroutines.flow.Flow<List<com.palmnote.data.db.entity.Wallet>>) =
        preferencesManager.demoMode.flatMapLatest { demo ->
            source.map { list -> list.filter { it.isDemo == demo } }
        }

    private fun <T> scoped(block: (Boolean) -> kotlinx.coroutines.flow.Flow<T>) =
        preferencesManager.demoMode.flatMapLatest { demo -> block(demo) }
    override fun getEnabledWallets(): Flow<List<Wallet>> = scopedList(walletDao.getEnabledWallets())

    override fun getAllWallets(): Flow<List<Wallet>> = scopedList(walletDao.getAllWallets())

    override suspend fun getWalletById(id: Long): Wallet? = walletDao.getWalletById(id)

    override fun getWalletByIdFlow(id: Long): Flow<Wallet?> = walletDao.getWalletByIdFlow(id)

    override fun getWalletsByType(type: String): Flow<List<Wallet>> = walletDao.getWalletsByType(type)

    override suspend fun getDefaultWallet(): Wallet? = walletDao.getDefaultWallet()

    override fun getDefaultWalletFlow(): Flow<Wallet?> = walletDao.getDefaultWalletFlow()

    /**
     * 存量重估：总资产/信用卡欠款按最新汇率把外币钱包折算成本位币再加总（流量锁定、存量重估）。
     * 缺汇率的外币钱包不按 1:1 兜底，暂不计入合计（汇率补上后自动纳入）。
     */
    private fun revaluedTotal(select: (Wallet) -> Boolean): Flow<Long?> =
        combine(
            preferencesManager.demoMode,
            walletDao.getAllWallets(),
            exchangeRateDao.getAll(),
            preferencesManager.baseCurrency
        ) { demo, wallets, rates, base ->
            val targets = wallets.filter { it.isEnabled && it.isDemo == demo && select(it) }
            if (targets.isEmpty()) {
                null
            } else {
                val today = java.time.LocalDate.now().toEpochDay()
                val baseMeta = CurrencyMeta.ofOrNull(base) ?: CurrencyMeta.CNY
                var total = 0L
                targets.forEach { wallet ->
                    val meta = CurrencyMeta.ofOrNull(wallet.currency) ?: CurrencyMeta.CNY
                    if (meta.code == baseMeta.code) {
                        total += wallet.currentBalance
                    } else {
                        val rate = com.palmnote.domain.util.ExchangeRateResolver
                            .resolveCross(rates, meta.code, baseMeta.code, today)?.rate
                        if (rate != null) {
                            total += CurrencyConverter.convertMinor(
                                wallet.currentBalance,
                                meta,
                                baseMeta,
                                rate
                            )
                        }
                    }
                }
                total
            }
        }

    override fun getTotalBalance(): Flow<Long?> = revaluedTotal { it.type != Wallet.TYPE_CREDIT_CARD }

    override fun getTotalCreditCardBalance(): Flow<Long?> = revaluedTotal { it.type == Wallet.TYPE_CREDIT_CARD }

    override fun getWalletDistribution(): Flow<List<com.palmnote.domain.util.WalletDistribution.Slice>> =
        combine(
            preferencesManager.demoMode,
            walletDao.getAllWallets(),
            exchangeRateDao.getAll(),
            preferencesManager.baseCurrency
        ) { demo, wallets, rates, base ->
            val scoped = wallets.filter { it.isDemo == demo }
            com.palmnote.domain.util.WalletDistribution.calculate(
                wallets = scoped,
                rates = rates,
                baseCurrency = base,
                todayEpochDay = java.time.LocalDate.now().toEpochDay()
            )
        }

    override fun getEnabledWalletCount(): Flow<Int> = scoped { walletDao.getEnabledWalletCount(it) }

    /** 演示模式下新建的钱包标 `USER`（同账单口径）。 */
    override suspend fun insert(wallet: Wallet): Long {
        val demo = preferencesManager.demoMode.first()
        return walletDao.insert(
            if (demo) wallet.copy(isDemo = true, demoOrigin = com.palmnote.domain.model.DemoOrigin.USER) else wallet
        )
    }

    /**
     * 编辑口径与插入一致：演示模式下编辑示例钱包必须**原地保持示例身份**——
     * 表单重建的实体默认真实行，原样写库会让它静默「毕业」（演示列表丢行、
     * 真实数据漏行），与物品 / 账单侧同一缺陷（2026-11-02）。
     */
    override suspend fun update(wallet: Wallet) {
        val aligned = if (preferencesManager.demoMode.first()) {
            val existing = walletDao.getWalletById(wallet.id)
            if (existing?.isDemo == true) {
                wallet.copy(isDemo = true, demoOrigin = existing.demoOrigin)
            } else wallet
        } else wallet
        walletDao.update(aligned)
    }

    override suspend fun updateBalance(id: Long, balance: Long) {
        walletDao.updateBalance(id, balance)
        runCatching { eventBus.publish(DomainEvent.WalletBalanceChanged(id, balance)) }
    }

    override suspend fun adjustBalance(id: Long, amount: Long) {
        walletDao.adjustBalance(id, amount)
        // 记账/回滚路径不知道新余额，回读后再发（读不到就不发，别发错数）；
        // 整个事件路径 runCatching：桌面刷新失败绝不影响余额更新的主流程
        runCatching {
            val wallet = walletDao.getWalletById(id) ?: return
            eventBus.publish(DomainEvent.WalletBalanceChanged(id, wallet.currentBalance))
        }
    }

    override suspend fun setDefault(id: Long) = walletDao.setAsDefault(id)

    override suspend fun setEnabled(id: Long, enabled: Boolean) = walletDao.setEnabled(id, enabled)

    override suspend fun delete(id: Long) {
        val wallet = walletDao.getWalletById(id)
        walletDao.deleteWallet(id)
        deleteWalletImageFiles(wallet)
    }


    /**
     * 删除钱包及其全部账单。账单部分**必须**走 [BillRepository.deleteByWallet]：
     * 进回收站、回滚钱包余额、解绑报销关联、事务提交后清理图片文件——
     * 此前这里直调 `billDao.deleteByWallet` 硬删，用户删错钱包连反悔的机会都没有
     * （2026-10-11 回收站覆盖度审计发现；BillRepository 里现成的包装版一直没被调用）。
     *
     * 两步各自成事务：账单先进回收站（失败则原样不动），钱包本体随后删。
     * 账单回滚余额动作发生在即将被删的钱包行上，随后随行一起消失，无副作用。
     */
    override suspend fun deleteWalletWithData(walletId: Long) {
        val wallet = walletDao.getWalletById(walletId)
        billRepository.deleteByWallet(walletId)
        appDatabase.withTransaction { walletDao.deleteWallet(walletId) }
        // 事务提交后再清理自定义图标/卡面背景文件，失败回滚时不能先删仍在引用的图
        deleteWalletImageFiles(wallet)
    }

    private fun deleteWalletImageFiles(wallet: Wallet?) {
        wallet?.iconImage?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching { java.io.File(path).delete() }
        }
        wallet?.backgroundImage?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching { java.io.File(path).delete() }
        }
    }

    override suspend fun initDefaultWallets() = appDatabase.withTransaction {
        val existing = getDefaultWallet()
        if (existing != null) return@withTransaction

        // 首次安装只预置三个账户：微信、支付宝、现金（现金为默认账户）。
        defaultInstallWalletPresets.forEachIndexed { index, preset ->
            walletDao.insert(
                Wallet(
                    name = context.getString(preset.nameRes),
                    type = preset.type,
                    icon = preset.icon,
                    color = preset.colorHex(),
                    iconColor = preset.colorHex(),
                    isDefault = preset.isDefaultWallet,
                    currentBalance = 0,
                    initialBalance = 0,
                    sortOrder = index
                )
            )
        }
    }
}
