package com.palmnote.domain.util

import com.palmnote.data.db.entity.Wallet

/**
 * 账户分组派生（DB v25 `wallets.groupName`）：
 * - 空串 = 默认分组（界面按语言显示「日常账户 / Daily」）；
 * - 预置「储蓄账户」「投资与信用」用稳定标识存储，切语言不裂组；
 * - 自定义分组直接存用户输入名称，按创建顺序排在预置分组之后；
 * - 空组不出现在派生结果里；组内账户顺序沿用仓储排序（默认在前、sortOrder）。
 */
object WalletGroups {
    const val DEFAULT = ""
    const val SAVINGS = "@savings"
    const val INVESTMENT = "@investment"

    val presetOrder: List<String> = listOf(DEFAULT, SAVINGS, INVESTMENT)

    data class Group(val name: String, val wallets: List<Wallet>)

    fun normalize(raw: String): String = raw.trim()

    fun isPreset(name: String): Boolean = name in presetOrder

    fun derive(wallets: List<Wallet>): List<Group> {
        if (wallets.isEmpty()) return emptyList()
        val buckets = LinkedHashMap<String, MutableList<Wallet>>()
        wallets.forEach { wallet ->
            val key = normalize(wallet.groupName)
            buckets.getOrPut(key) { mutableListOf() }.add(wallet)
        }
        val presets = presetOrder.filter { buckets.containsKey(it) }
        val names = buckets.keys.toList()
        val custom = names
            .filterNot { it in presetOrder }
            .sortedWith(compareBy<String> { name ->
                buckets.getValue(name).minOf { it.createdAt }
            }.thenBy { name -> names.indexOf(name) })
        return (presets + custom).map { name -> Group(name, buckets.getValue(name).toList()) }
    }
}
