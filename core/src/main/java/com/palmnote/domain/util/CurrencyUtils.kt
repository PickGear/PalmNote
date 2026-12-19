package com.palmnote.domain.util

import android.content.Context
import com.palmnote.R
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.model.Money
import java.text.DecimalFormat

object CurrencyUtils {

    /**
     * 当前本位币代码（全局）：旧页面用 [formatCurrency] / [formatCompact] 展示的汇总之类数值
     * 均以本位币计价，符号与小数位随「设置 → 币种与汇率」切换。由 App 启动收集与切换本位币时更新。
     */
    @Volatile
    var baseCurrency: String = "CNY"

    private fun grouped(minor: Long, decimals: Int): String {
        val pattern = if (decimals > 0) "#,##0.${"0".repeat(decimals)}" else "#,##0"
        val value = java.math.BigDecimal.valueOf(minor).movePointLeft(decimals)
        return DecimalFormat(pattern).format(value)
    }

    /** 按币种元数据格式化最小单位金额：CNY 2 位、JPY 0 位、KWD 3 位，符号随币种变化。 */
    @Suppress("UnusedParameter")
    fun formatCurrency(context: Context, minor: Long, currencyCode: String): String {
        val meta = CurrencyMeta.ofOrNull(currencyCode) ?: CurrencyMeta.CNY
        val sign = if (minor < 0) "-" else ""
        return sign + meta.symbol + grouped(kotlin.math.abs(minor), meta.decimals)
    }

    /** 紧凑展示（万/亿缩写），按币种小数位输出。 */
    fun formatCompact(context: Context, minor: Long, currencyCode: String): String {
        val meta = CurrencyMeta.ofOrNull(currencyCode) ?: CurrencyMeta.CNY
        val sign = if (minor < 0) "-" else ""
        val major = java.math.BigDecimal.valueOf(kotlin.math.abs(minor))
            .movePointLeft(meta.decimals)
        val yi = java.math.BigDecimal("100000000")
        val wan = java.math.BigDecimal("1000000")
        fun withSymbol(raw: String): String = sign + raw.replaceFirst("¥", meta.symbol)
        return when {
            major >= yi -> withSymbol(
                context.getString(
                    R.string.currency_compact_yi,
                    twoDecimals.format(major.divide(yi, 4, java.math.RoundingMode.HALF_UP))
                )
            )
            major >= wan -> withSymbol(
                context.getString(
                    R.string.currency_compact_wan,
                    twoDecimals.format(major.divide(java.math.BigDecimal("10000"), 4, java.math.RoundingMode.HALF_UP))
                )
            )
            else -> formatCurrency(context, minor, currencyCode)
        }
    }
    private val twoDecimals = DecimalFormat("#.##")

    /**
     * 本位币金额（最小单位）转字符串，如 123456 → ¥1,234.56；随 [baseCurrency] 切换符号与小数位。
     * 负数负号放币符前（-¥1,234.56），与 [formatCompact] / 小组件侧 formatMoneyCompact 同一约定，
     * 避免同一个数在详情页和卡片上出现「¥-」与「-¥」两种写法。
     */
    fun formatCurrency(context: Context, amount: Money): String =
        formatCurrency(context, amount.cents, baseCurrency)

    /**
     * 本位币金额紧凑格式：≥1亿 显示亿，≥100万 显示万；随 [baseCurrency] 切换符号与小数位。
     * 负数（信用卡欠款超过资产时净资产为负）负号放币符前（-¥280.00），
     * 与小组件侧 formatMoneyCompact 同一约定，别让币符夹在中间变成「¥-280」。
     */
    fun formatCompact(context: Context, amount: Money): String =
        formatCompact(context, amount.cents, baseCurrency)
}
