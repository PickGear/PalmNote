package com.palmnote.ui.components

import android.content.Context
import androidx.annotation.StringRes
import com.palmnote.app.R
import com.palmnote.data.db.entity.Wallet

/** 预置用途标签的稳定 id；自定义标签直接以文本存储。 */
val WALLET_PRESET_USAGE_TAG_IDS: List<String> = listOf(
    "daily_payment",
    "salary",
    "life_reserve",
    "investing"
)

object WalletUsageTagLabels {
    @StringRes
    fun presetLabelRes(tagId: String): Int? = when (tagId) {
        "daily_payment" -> R.string.wallet_usage_tag_daily_payment
        "salary" -> R.string.wallet_usage_tag_salary
        "life_reserve" -> R.string.wallet_usage_tag_life_reserve
        "investing" -> R.string.wallet_usage_tag_investing
        else -> null
    }

    fun label(context: Context, tagId: String): String =
        presetLabelRes(tagId)?.let(context::getString) ?: tagId
}

fun parseWalletUsageTags(raw: String): List<String> =
    raw.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

/** 兼容 v28 之前的旧数据：usageTags 为空时回退读取旧的 description。 */
fun walletUsageTags(wallet: Wallet): List<String> =
    parseWalletUsageTags(wallet.usageTags.ifBlank { wallet.description })

fun walletUsageTagsLabel(context: Context, wallet: Wallet): String =
    walletUsageTags(wallet)
        .joinToString("、") { WalletUsageTagLabels.label(context, it) }

/** 卡面胶囊空间有限：最多展示前两个标签，其余折叠为「等N项」（N 为标签总数）。 */
fun walletUsageTagsBadgeLabel(context: Context, wallet: Wallet): String {
    val tags = walletUsageTags(wallet)
    if (tags.isEmpty()) return ""
    val shown = tags.take(2).joinToString(" · ") { WalletUsageTagLabels.label(context, it) }
    return if (tags.size > 2) {
        "$shown ${context.getString(R.string.wallet_usage_tags_total, tags.size)}"
    } else {
        shown
    }
}
