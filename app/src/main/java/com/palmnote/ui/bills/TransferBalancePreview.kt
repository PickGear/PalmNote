package com.palmnote.ui.bills

import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.model.Money

/** 转账双槽下方的转后余额带数据（仅当所有输入完整且币种口径一致时可用）。 */
data class TransferBalancePreview(
    val fromAfterMinor: Long,
    val toAfterMinor: Long
)

/** 解析转账手续费输入（空 / 非法返回 null；空串按 0 处理由调用方区分）。 */
fun parseTransferFeeMinor(raw: String, currency: String): Long? {
    if (raw.isBlank()) return 0L
    val meta = CurrencyMeta.ofOrNull(currency) ?: return null
    val minor = meta.parseMinor(raw) ?: return null
    return minor.takeIf { it >= 0L }
}

/**
 * 计算转后余额；任何一项缺失/不一致都返回 null，让调用方整条隐藏余额带。
 * 口径：转出后 = 转出账户余额 - 实际扣款金额 - 手续费；转入后 = 转入账户余额 + 实际到账金额。
 */
fun computeTransferBalancePreview(
    amountRaw: String,
    fromWallet: Wallet?,
    toWallet: Wallet?,
    walletAmountMinor: Long?,
    toWalletAmountMinor: Long?,
    toWalletCurrency: String?,
    feeMinor: Long = 0L
): TransferBalancePreview? {
    val validAmount = amountRaw.isNotBlank() && Money.parse(amountRaw)?.isPositive == true
    if (!validAmount || fromWallet == null || toWallet == null) return null
    if (walletAmountMinor == null || toWalletAmountMinor == null) return null
    if (toWallet.currency != toWalletCurrency) return null
    if (feeMinor < 0L) return null
    return TransferBalancePreview(
        fromAfterMinor = fromWallet.currentBalance - walletAmountMinor - feeMinor,
        toAfterMinor = toWallet.currentBalance + toWalletAmountMinor
    )
}
