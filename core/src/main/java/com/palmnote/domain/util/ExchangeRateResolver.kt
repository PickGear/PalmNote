package com.palmnote.domain.util

import com.palmnote.data.db.entity.ExchangeRate
import java.math.BigDecimal

/**
 * 锚点汇率换算唯一入口。
 *
 * `exchange_rates.rateToAnchor` 统一表示「1 单位该币种 = x CNY（固定锚点）」；
 * 任意币种对在任意生效日 `day` 的汇率都按 `anchor(from, day) / anchor(to, day)` 实时求交叉，
 * 因此切换展示本位币不会破坏历史汇率，也可以用账单日汇率重新评估历史账单。
 */
object ExchangeRateResolver {
    const val ANCHOR_CURRENCY = "CNY"

    data class RateInfo(val rate: BigDecimal, val effectiveOn: Long, val source: String)

    private fun latestRecord(rates: List<ExchangeRate>, currency: String, day: Long): ExchangeRate? =
        rates.filter { it.currency.equals(currency, true) && it.effectiveOn <= day }
            .maxByOrNull { it.effectiveOn }

    /** 1 单位 [currency] 在 [day] 当日或之前最近一条记录折合多少锚点币；缺记录返回 null。 */
    fun anchorRate(rates: List<ExchangeRate>, currency: String, day: Long): BigDecimal? {
        if (currency.equals(ANCHOR_CURRENCY, true)) return BigDecimal.ONE
        val record = latestRecord(rates, currency, day) ?: return null
        return CurrencyConverter.parseRate(record.rateToAnchor)
    }

    private fun anchorInfo(rates: List<ExchangeRate>, currency: String, day: Long): RateInfo? {
        if (currency.equals(ANCHOR_CURRENCY, true)) {
            return RateInfo(BigDecimal.ONE, Long.MIN_VALUE, ExchangeRate.SOURCE_LEGACY)
        }
        val record = latestRecord(rates, currency, day) ?: return null
        val rate = CurrencyConverter.parseRate(record.rateToAnchor) ?: return null
        return RateInfo(rate, record.effectiveOn, record.source)
    }

    /** 1 单位 [from] 在 [day] 折合多少 [to]；缺任一币种当日汇率返回 null（不按 1:1 兜底）。 */
    fun resolveCross(
        rates: List<ExchangeRate>,
        from: String,
        to: String,
        day: Long
    ): RateInfo? {
        if (from.equals(to, true)) {
            return RateInfo(BigDecimal.ONE, day, ExchangeRate.SOURCE_LEGACY)
        }
        val fromInfo = anchorInfo(rates, from, day) ?: return null
        val toInfo = anchorInfo(rates, to, day) ?: return null
        val rate = CurrencyConverter.crossRate(fromInfo.rate, toInfo.rate)
        val effectiveOn = maxOf(fromInfo.effectiveOn, toInfo.effectiveOn)
        val source = when {
            fromInfo.effectiveOn > toInfo.effectiveOn -> fromInfo.source
            toInfo.effectiveOn > fromInfo.effectiveOn -> toInfo.source
            toInfo.source != ExchangeRate.SOURCE_LEGACY -> toInfo.source
            else -> fromInfo.source
        }
        return RateInfo(rate, effectiveOn, source)
    }

    /** 先按 [day] 求历史汇率；历史缺失时退回 [fallbackDay]（通常是今天）的最近汇率。 */
    fun resolveCrossWithFallback(
        rates: List<ExchangeRate>,
        from: String,
        to: String,
        day: Long,
        fallbackDay: Long
    ): RateInfo? =
        resolveCross(rates, from, to, day)
            ?: if (fallbackDay != day) resolveCross(rates, from, to, fallbackDay) else null

    fun formatRate(rate: BigDecimal): String =
        rate.setScale(12, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
