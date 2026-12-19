package com.palmnote.domain.util

import com.palmnote.domain.model.CurrencyMeta
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 多币种换算唯一口径：金额入参/出参均为币种最小单位整数（CNY 分、JPY 円、KWD fils）。
 *
 * 计算全程 BigDecimal，只有落到目标币种最小单位时做一次 HALF_UP 舍入（先乘后舍入），
 * 禁止使用已经舍入过的中间汇率继续乘。
 */
object CurrencyConverter {

    /**
     * [amountMinor] 单位 [from] 按 [rate]（1 单位 from = rate 单位 to）折算成 [to] 的最小单位。
     * 同币种直接返回原值。
     */
    fun convertMinor(
        amountMinor: Long,
        from: CurrencyMeta,
        to: CurrencyMeta,
        rate: BigDecimal
    ): Long {
        if (from.code == to.code) return amountMinor
        val major = BigDecimal.valueOf(amountMinor)
            .divide(BigDecimal.valueOf(from.minorUnitScale), 8, RoundingMode.HALF_UP)
        return major
            .multiply(rate)
            .multiply(BigDecimal.valueOf(to.minorUnitScale))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /** 交叉汇率：1 from = x to，先乘后舍入到 12 位小数（仅用于展示/后续换算前不提前舍入成两位）。 */
    fun crossRate(rateFromToBase: BigDecimal, rateToToBase: BigDecimal): BigDecimal {
        if (rateToToBase.compareTo(BigDecimal.ZERO) == 0) {
            throw ArithmeticException("Zero exchange rate")
        }
        return rateFromToBase.divide(rateToToBase, 12, RoundingMode.HALF_UP)
    }

    /** 解析十进制汇率字符串；空/非法/<=0 返回 null（缺汇率不猜）。 */
    fun parseRate(raw: String): BigDecimal? =
        runCatching { BigDecimal(raw.trim()) }.getOrNull()?.takeIf { it.compareTo(BigDecimal.ZERO) > 0 }
}
