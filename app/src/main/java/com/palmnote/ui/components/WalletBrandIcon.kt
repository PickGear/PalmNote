package com.palmnote.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.palmnote.app.R
import com.palmnote.ui.theme.AppIcon

/** 可持久化到 Wallet.icon 的品牌图标目录（真正的品牌绘制资源由 [drawableRes] 提供）。 */
data class WalletBrandIcon(
    val icon: AppIcon,
    @StringRes val labelRes: Int,
    @DrawableRes val drawableRes: Int,
    val isBank: Boolean = false
)

val walletPaymentBrandIcons = listOf(
    WalletBrandIcon(AppIcon.WalletCash, R.string.wallet_type_cash, R.drawable.brand_cash),
    WalletBrandIcon(AppIcon.WalletWechat, R.string.wallet_type_wechat, R.drawable.brand_wechat),
    WalletBrandIcon(AppIcon.WalletAlipay, R.string.wallet_type_alipay, R.drawable.brand_alipay),
    WalletBrandIcon(AppIcon.WalletHuabei, R.string.wallet_preset_huabei, R.drawable.brand_huabei),
    WalletBrandIcon(AppIcon.WalletJiebei, R.string.wallet_preset_jiebei, R.drawable.brand_jiebei),
    WalletBrandIcon(AppIcon.WalletJdBaitiao, R.string.wallet_preset_jd_baitiao, R.drawable.brand_jd_baitiao),
    WalletBrandIcon(AppIcon.WalletDouyinPay, R.string.wallet_preset_douyin_pay, R.drawable.brand_douyin_pay),
    WalletBrandIcon(AppIcon.WalletMeituanPay, R.string.wallet_preset_meituan_pay, R.drawable.brand_meituan_pay)
)

val walletBankBrandIcons = listOf(
    WalletBrandIcon(AppIcon.WalletBoc, R.string.wallet_bank_boc, R.drawable.brand_bank_boc, isBank = true),
    WalletBrandIcon(AppIcon.WalletIcbc, R.string.wallet_bank_icbc, R.drawable.brand_bank_icbc, isBank = true),
    WalletBrandIcon(AppIcon.WalletCcb, R.string.wallet_bank_ccb, R.drawable.brand_bank_ccb, isBank = true),
    WalletBrandIcon(AppIcon.WalletAbc, R.string.wallet_bank_abc, R.drawable.brand_bank_abc, isBank = true),
    WalletBrandIcon(AppIcon.WalletBocom, R.string.wallet_bank_bocom, R.drawable.brand_bank_bocom, isBank = true),
    WalletBrandIcon(AppIcon.WalletPsbc, R.string.wallet_bank_psbc, R.drawable.brand_bank_psbc, isBank = true),
    WalletBrandIcon(AppIcon.WalletCmb, R.string.wallet_bank_cmb, R.drawable.brand_cmb, isBank = true),
    WalletBrandIcon(AppIcon.WalletCitic, R.string.wallet_bank_citic, R.drawable.brand_bank_citic, isBank = true),
    WalletBrandIcon(AppIcon.WalletSpdb, R.string.wallet_bank_spdb, R.drawable.brand_bank_spdb, isBank = true),
    WalletBrandIcon(AppIcon.WalletCib, R.string.wallet_bank_cib, R.drawable.brand_bank_cib, isBank = true),
    WalletBrandIcon(AppIcon.WalletCmbc, R.string.wallet_bank_cmbc, R.drawable.brand_bank_cmbc, isBank = true),
    WalletBrandIcon(AppIcon.WalletCeb, R.string.wallet_bank_ceb, R.drawable.brand_bank_ceb, isBank = true),
    WalletBrandIcon(AppIcon.WalletPingan, R.string.wallet_bank_pingan, R.drawable.brand_bank_pingan, isBank = true),
    WalletBrandIcon(AppIcon.WalletCgb, R.string.wallet_bank_cgb, R.drawable.brand_bank_cgb, isBank = true),
    WalletBrandIcon(AppIcon.WalletHuaxia, R.string.wallet_bank_huaxia, R.drawable.brand_bank_huaxia, isBank = true)
)

private val allWalletBrandIcons = walletPaymentBrandIcons + walletBankBrandIcons

/** 根据选中的品牌枚举返回对应绘制资源；普通 AppIcon 返回 null。 */
fun walletBrandIconResForIcon(icon: AppIcon): Int? {
    val key = icon.walletBrand ?: return null
    return allWalletBrandIcons.firstOrNull { it.icon.walletBrand == key }?.drawableRes
}

/** 选中的若是银行品牌图标，返回银行名称文案，用于回填「银行」字段。 */
@StringRes
fun walletBankLabelResForIcon(icon: AppIcon): Int? =
    walletBankBrandIcons.firstOrNull { it.icon == icon }?.labelRes

private val brandNamePatterns: List<Pair<List<String>, Int>> = listOf(
    listOf("现金", "cash") to R.drawable.brand_cash,
    listOf("微信", "wechat", "weixin") to R.drawable.brand_wechat,
    listOf("支付宝", "alipay") to R.drawable.brand_alipay,
    listOf("花呗", "huabei") to R.drawable.brand_huabei,
    listOf("借呗", "jiebei") to R.drawable.brand_jiebei,
    listOf("白条", "baitiao") to R.drawable.brand_jd_baitiao,
    listOf("抖音", "douyin") to R.drawable.brand_douyin_pay,
    listOf("美团", "meituan") to R.drawable.brand_meituan_pay,
    listOf("工商", "icbc") to R.drawable.brand_bank_icbc,
    listOf("建设", "建行", "ccb") to R.drawable.brand_bank_ccb,
    listOf("农业", "农行", "abc") to R.drawable.brand_bank_abc,
    listOf("中国银行", "中行") to R.drawable.brand_bank_boc,
    listOf("交通", "bocom") to R.drawable.brand_bank_bocom,
    listOf("邮储", "邮政", "psbc") to R.drawable.brand_bank_psbc,
    listOf("招商", "招行", "cmb") to R.drawable.brand_cmb,
    listOf("中信", "citic") to R.drawable.brand_bank_citic,
    listOf("浦发", "浦东", "spdb") to R.drawable.brand_bank_spdb,
    listOf("兴业", "cib") to R.drawable.brand_bank_cib,
    listOf("民生", "cmbc") to R.drawable.brand_bank_cmbc,
    listOf("光大", "cebbank") to R.drawable.brand_bank_ceb,
    listOf("平安", "pingan") to R.drawable.brand_bank_pingan,
    listOf("广发", "cgb") to R.drawable.brand_bank_cgb,
    listOf("华夏", "huaxia") to R.drawable.brand_bank_huaxia
)

/** 兼容旧数据：按账户名称识别品牌图标。 */
fun walletBrandIconResByName(name: String): Int? {
    val lower = name.lowercase()
    return brandNamePatterns.firstOrNull { (keywords, _) -> keywords.any { lower.contains(it) } }?.second
}

/** 旧版本默认账户用过的通用图标；只对这些图标回退按名称识别品牌，避免覆盖用户后来手选的图标。 */
private val legacyBrandFallbackIcons = setOf(
    AppIcon.MoreHoriz,
    AppIcon.AccountBalance,
    AppIcon.AccountBalanceWallet,
    AppIcon.Wallet,
    AppIcon.Savings,
    AppIcon.AttachMoney,
    AppIcon.MonetizationOn,
    AppIcon.CreditCard
)

/** 优先使用用户明确选择的品牌图标，其次兼容旧数据按名称匹配。 */
fun walletBrandIconResFor(icon: AppIcon, name: String): Int? {
    walletBrandIconResForIcon(icon)?.let { return it }
    // 旧版本默认现金账户存的是通用 Payments 图标，按名称回退到新现金图标。
    if (icon == AppIcon.Payments && (name.contains("现金") || name.contains("cash", ignoreCase = true))) {
        return R.drawable.brand_cash
    }
    if (icon in legacyBrandFallbackIcons) return walletBrandIconResByName(name)
    return null
}

fun walletBrandIconRes(wallet: com.palmnote.data.db.entity.Wallet): Int? =
    walletBrandIconResFor(wallet.icon, wallet.name)
