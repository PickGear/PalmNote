package com.palmnote.ui.bills

import com.palmnote.data.db.entity.Wallet

/** 选择账户弹层搜索过滤：按名称 / 银行名 / 卡号（含尾号）/ 币种，忽略大小写与首尾空格。 */
fun filterWalletsForPicker(wallets: List<Wallet>, query: String): List<Wallet> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return wallets
    return wallets.filter { wallet ->
        wallet.name.contains(keyword, ignoreCase = true) ||
            wallet.bankName.contains(keyword, ignoreCase = true) ||
            wallet.cardNumber.contains(keyword, ignoreCase = true) ||
            wallet.currency.contains(keyword, ignoreCase = true)
    }
}
