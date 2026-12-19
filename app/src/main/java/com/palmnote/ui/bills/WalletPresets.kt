package com.palmnote.ui.bills

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.palmnote.app.R
import com.palmnote.data.db.entity.Wallet
import com.palmnote.ui.theme.AppIcon
import java.util.Locale

enum class WalletPresetCategory(@StringRes val labelRes: Int) {
    COMMON(R.string.wallet_category_common),
    CREDIT(R.string.wallet_category_credit),
    INVESTMENT(R.string.wallet_category_investment),
    TOP_UP(R.string.wallet_category_topup),
    OTHER(R.string.wallet_category_other)
}

data class WalletPreset(
    val id: String,
    @StringRes val nameRes: Int,
    val type: String,
    val icon: AppIcon,
    val color: Color,
    val category: WalletPresetCategory,
    val isDefaultWallet: Boolean = false
) {
    fun colorHex(): String = String.format(Locale.US, "#%06X", color.toArgb() and 0xFFFFFF)
}

/**
 * 添加账户的统一账户类型目录：既用于「更多账户类型」弹窗，也用于自定义外露的 4 个常用入口。
 * 注意：id 会持久化到 DataStore，不要随意改名。
 */
val walletPresets = listOf(
    // 普通账户
    WalletPreset(
        "cash", R.string.wallet_type_cash, Wallet.TYPE_CASH,
        AppIcon.WalletCash, Color(0xFFE0A93B), WalletPresetCategory.COMMON, isDefaultWallet = true
    ),
    WalletPreset(
        "wechat", R.string.wallet_type_wechat, Wallet.TYPE_E_WALLET,
        AppIcon.WalletWechat, Color(0xFF07C160), WalletPresetCategory.COMMON
    ),
    WalletPreset(
        "alipay", R.string.wallet_type_alipay, Wallet.TYPE_E_WALLET,
        AppIcon.WalletAlipay, Color(0xFF1677FF), WalletPresetCategory.COMMON
    ),
    WalletPreset(
        "debit_card", R.string.wallet_type_debit_card, Wallet.TYPE_BANK_CARD,
        AppIcon.CreditCard, Color(0xFF2196F3), WalletPresetCategory.COMMON
    ),
    WalletPreset(
        "other", R.string.wallet_type_other, Wallet.TYPE_OTHER,
        AppIcon.AccountBalance, Color(0xFF9E9E9E), WalletPresetCategory.COMMON
    ),
    // 信用账户
    WalletPreset(
        "credit_card", R.string.wallet_type_credit_card, Wallet.TYPE_CREDIT_CARD,
        AppIcon.CreditCard, Color(0xFF9C27B0), WalletPresetCategory.CREDIT
    ),
    WalletPreset(
        "huabei", R.string.wallet_preset_huabei, Wallet.TYPE_CREDIT_CARD,
        AppIcon.WalletHuabei, Color(0xFF1677FF), WalletPresetCategory.CREDIT
    ),
    WalletPreset(
        "jiebei", R.string.wallet_preset_jiebei, Wallet.TYPE_CREDIT_CARD,
        AppIcon.WalletJiebei, Color(0xFF2F7CF6), WalletPresetCategory.CREDIT
    ),
    WalletPreset(
        "jd_baitiao", R.string.wallet_preset_jd_baitiao, Wallet.TYPE_CREDIT_CARD,
        AppIcon.WalletJdBaitiao, Color(0xFFE1251B), WalletPresetCategory.CREDIT
    ),
    WalletPreset(
        "douyin_pay", R.string.wallet_preset_douyin_pay, Wallet.TYPE_CREDIT_CARD,
        AppIcon.WalletDouyinPay, Color(0xFF161823), WalletPresetCategory.CREDIT
    ),
    WalletPreset(
        "meituan_pay", R.string.wallet_preset_meituan_pay, Wallet.TYPE_CREDIT_CARD,
        AppIcon.WalletMeituanPay, Color(0xFFFFD100), WalletPresetCategory.CREDIT
    ),
    WalletPreset(
        "credit_other", R.string.wallet_type_other, Wallet.TYPE_CREDIT_CARD,
        AppIcon.CreditCard, Color(0xFF9C27B0), WalletPresetCategory.CREDIT
    ),
    // 投资账户
    WalletPreset(
        "stock", R.string.wallet_preset_stock, Wallet.TYPE_INVESTMENT,
        AppIcon.ShowChart, Color(0xFFF59E0B), WalletPresetCategory.INVESTMENT
    ),
    WalletPreset(
        "fund", R.string.wallet_preset_fund, Wallet.TYPE_INVESTMENT,
        AppIcon.PieChart, Color(0xFFE11D48), WalletPresetCategory.INVESTMENT
    ),
    WalletPreset(
        "invest_other", R.string.wallet_type_other, Wallet.TYPE_INVESTMENT,
        AppIcon.TrendingUp, Color(0xFFFF9800), WalletPresetCategory.INVESTMENT
    ),
    // 充值账户
    WalletPreset(
        "meal_card", R.string.wallet_preset_meal_card, "TOP_UP",
        AppIcon.Restaurant, Color(0xFFF97316), WalletPresetCategory.TOP_UP
    ),
    WalletPreset(
        "transit_card", R.string.wallet_preset_transit_card, "TOP_UP",
        AppIcon.DirectionsBus, Color(0xFF3B82F6), WalletPresetCategory.TOP_UP
    ),
    WalletPreset(
        "member_card", R.string.wallet_preset_member_card, "TOP_UP",
        AppIcon.CardMembership, Color(0xFFEAB308), WalletPresetCategory.TOP_UP
    ),
    WalletPreset(
        "topup_other", R.string.wallet_type_other, "TOP_UP",
        AppIcon.AddCard, Color(0xFF00BCD4), WalletPresetCategory.TOP_UP
    ),
    // 其他
    WalletPreset(
        "borrow_in", R.string.wallet_preset_borrow_in, Wallet.TYPE_OTHER,
        AppIcon.SwapHoriz, Color(0xFFEC4899), WalletPresetCategory.OTHER
    ),
    WalletPreset(
        "lend_out", R.string.wallet_preset_lend_out, Wallet.TYPE_OTHER,
        AppIcon.PriceCheck, Color(0xFFF59E0B), WalletPresetCategory.OTHER
    )
)

/** 首次安装预设的三个默认账户（顺序：微信、支付宝、现金；现金设为默认账户）。 */
val defaultInstallWalletPresets: List<WalletPreset> =
    listOf("wechat", "alipay", "cash").mapNotNull { id -> walletPresets.firstOrNull { it.id == id } }

/** 添加账户页外露的 4 个常用账户，用户可自定义替换。 */
val DEFAULT_WALLET_QUICK_PRESET_IDS: List<String> = listOf("cash", "wechat", "alipay", "debit_card")

/** 允许在更换图标时选用银行品牌图标的预设：仅储蓄卡、信用卡等银行卡类账户。 */
val BANK_ICON_PRESET_IDS: Set<String> = setOf("debit_card", "credit_card", "credit_other")

/** 其他预设（微信、支付宝、花呗、借呗、白条、月付、现金等）只能使用通用图标库。 */
fun walletPresetSupportsBankIcon(presetId: String?): Boolean = presetId in BANK_ICON_PRESET_IDS

fun findWalletPreset(id: String): WalletPreset? = walletPresets.firstOrNull { it.id == id }

/** 清洗持久化的外露预设：去空白/去重/过滤未知 id，最多 4 个；为空时回退默认四项。 */
fun normalizeQuickPresetIds(ids: List<String>): List<String> {
    val valid = ids.map { it.trim() }.filter { id -> walletPresets.any { it.id == id } }.distinct().take(4)
    return valid.ifEmpty { DEFAULT_WALLET_QUICK_PRESET_IDS }
}

fun resolveQuickPresets(ids: List<String>): List<WalletPreset> =
    normalizeQuickPresetIds(ids).mapNotNull { id -> walletPresets.firstOrNull { it.id == id } }

val walletTypeResIds = mapOf(
    "CASH" to R.string.wallet_type_cash,
    "E_WALLET" to R.string.wallet_type_e_wallet,
    "BANK_CARD" to R.string.wallet_type_bank_card,
    "CREDIT_CARD" to R.string.wallet_type_credit_card,
    "INVESTMENT" to R.string.wallet_type_investment,
    "TOP_UP" to R.string.wallet_type_top_up,
    "OTHER" to R.string.wallet_type_other
)

val walletColorOptions = listOf(
    Color(0xFF4CAF50), // Green
    Color(0xFF07C160), // WeChat Green
    Color(0xFF1677FF), // Alipay Blue
    Color(0xFF2196F3), // Blue
    Color(0xFF9C27B0), // Purple
    Color(0xFFFF9800), // Orange
    Color(0xFF00BCD4), // Cyan
    Color(0xFFE91E63), // Pink
    Color(0xFF795548), // Brown
    Color(0xFF607D8B), // Blue Grey
    Color(0xFFF44336), // Red
    Color(0xFF3F51B5), // Indigo
    Color(0xFF009688), // Teal
    Color(0xFFFF5722), // Deep Orange
    Color(0xFF9E9E9E), // Grey
    Color(0xFF333333)  // Dark
)
