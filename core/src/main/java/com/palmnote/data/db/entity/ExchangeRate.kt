package com.palmnote.data.db.entity

import androidx.room.Entity

/**
 * 汇率表：统一存「1 单位该币种 = x 固定锚点币种（CNY）」的十进制字符串（禁止 Double）。
 *
 * 与当前展示本位币解耦：切换本位币不再清空汇率历史，任何币种对在任意账单日都能按
 * `anchor(from) / anchor(to)` 得到交叉汇率；展示/记账时再按 [ExchangeRateResolver] 折算。
 * [effectiveOn] 是生效日（epoch day），同一币种同一天唯一；[source] 记录来源
 * （MANUAL / IMPORT / AUTO）。查询取账单日当日或之前最近一条。
 */
@Entity(tableName = "exchange_rates", primaryKeys = ["currency", "effectiveOn"])
data class ExchangeRate(
    val currency: String,
    val rateToAnchor: String,
    val effectiveOn: Long,
    val source: String,
    val updatedAt: Long
) {
    companion object {
        const val SOURCE_MANUAL = "MANUAL"
        const val SOURCE_IMPORT = "IMPORT"
        const val SOURCE_AUTO = "AUTO"
        const val SOURCE_LEGACY = "LEGACY"
    }
}
