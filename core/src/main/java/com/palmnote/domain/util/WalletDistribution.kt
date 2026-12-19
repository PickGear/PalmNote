package com.palmnote.domain.util

import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.CurrencyMeta
import kotlin.math.floor

/**
 * 总览卡资产分布（按账户类型分银行 / 电子钱包 / 投资 / 现金 / 其余，当前余额折算本位币）：
 * 与 `getTotalBalance` 同口径——信用卡欠款不参与正资产占比，缺汇率的外币钱包不计入。
 */
object WalletDistribution {
    enum class Segment { BANK, E_WALLET, INVESTMENT, CASH, OTHER }

    data class Slice(val segment: Segment, val amountBaseMinor: Long, val percent: Int)

    fun segmentOf(type: String): Segment = when (type) {
        Wallet.TYPE_BANK_CARD -> Segment.BANK
        Wallet.TYPE_E_WALLET -> Segment.E_WALLET
        Wallet.TYPE_INVESTMENT -> Segment.INVESTMENT
        Wallet.TYPE_CASH -> Segment.CASH
        else -> Segment.OTHER
    }

    fun calculate(
        wallets: List<Wallet>,
        rates: List<ExchangeRate>,
        baseCurrency: String,
        todayEpochDay: Long
    ): List<Slice> {
        val baseMeta = CurrencyMeta.ofOrNull(baseCurrency) ?: CurrencyMeta.CNY
        val totals = LinkedHashMap<Segment, Long>()
        wallets.forEach { wallet ->
            if (!wallet.isEnabled || wallet.type == Wallet.TYPE_CREDIT_CARD) return@forEach
            val meta = CurrencyMeta.ofOrNull(wallet.currency) ?: CurrencyMeta.CNY
            val amountBase = if (meta.code == baseMeta.code) {
                wallet.currentBalance
            } else {
                val rate = ExchangeRateResolver.resolveCross(rates, meta.code, baseMeta.code, todayEpochDay)?.rate
                    ?: return@forEach
                CurrencyConverter.convertMinor(wallet.currentBalance, meta, baseMeta, rate)
            }
            if (amountBase <= 0L) return@forEach
            totals[segmentOf(wallet.type)] = (totals[segmentOf(wallet.type)] ?: 0L) + amountBase
        }
        val grandTotal = totals.values.sum()
        if (grandTotal <= 0L) return emptyList()
        val ordered = Segment.values().mapNotNull { segment ->
            val amount = totals[segment] ?: return@mapNotNull null
            if (amount <= 0L) return@mapNotNull null
            ExactSlice(segment, amount, amount * 100.0 / grandTotal)
        }
        val percents = ordered.map { floor(it.exactPercent).toInt() }.toMutableList()
        var remaining = 100 - percents.sum()
        val remainderOrder = ordered.indices.sortedWith(
            compareByDescending<Int> { ordered[it].exactPercent - floor(ordered[it].exactPercent) }
                .thenBy { it }
        )
        var i = 0
        while (remaining > 0) {
            percents[remainderOrder[i % remainderOrder.size]] += 1
            remaining -= 1
            i += 1
        }
        return ordered.mapIndexed { index, item ->
            Slice(item.segment, item.amountMinor, percents[index])
        }
    }

    private data class ExactSlice(val segment: Segment, val amountMinor: Long, val exactPercent: Double)
}
