package com.palmnote.ui.settings

import android.content.Context
import com.palmnote.app.R
import com.palmnote.domain.util.WalletGroups

/** 账户分组标识 → 当前语言显示名（预置组本地化；自定义组原样显示）。 */
object WalletGroupLabels {
    fun label(context: Context, groupName: String): String = when (groupName) {
        WalletGroups.DEFAULT -> context.getString(R.string.wallet_group_daily)
        WalletGroups.SAVINGS -> context.getString(R.string.wallet_group_savings)
        WalletGroups.INVESTMENT -> context.getString(R.string.wallet_group_investment)
        else -> groupName
    }

    fun presets(context: Context): List<Pair<String, String>> = listOf(
        WalletGroups.DEFAULT to context.getString(R.string.wallet_group_daily),
        WalletGroups.SAVINGS to context.getString(R.string.wallet_group_savings),
        WalletGroups.INVESTMENT to context.getString(R.string.wallet_group_investment)
    )
}
