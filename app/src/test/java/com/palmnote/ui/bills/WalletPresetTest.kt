package com.palmnote.ui.bills

import com.palmnote.data.db.entity.Wallet
import com.palmnote.ui.components.resolvedIconColorHex
import com.palmnote.ui.components.walletBankBrandIcons
import com.palmnote.ui.components.walletBankLabelResForIcon
import com.palmnote.ui.components.walletBrandIconResByName
import com.palmnote.ui.components.walletBrandIconResFor
import com.palmnote.ui.components.walletBrandIconResForIcon
import com.palmnote.ui.components.walletPaymentBrandIcons
import com.palmnote.ui.theme.AppIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletPresetTest {

    @Test
    fun `fresh install presets are wechat alipay and cash with cash as default`() {
        assertEquals(listOf("wechat", "alipay", "cash"), defaultInstallWalletPresets.map { it.id })
        assertEquals(
            listOf(Wallet.TYPE_E_WALLET, Wallet.TYPE_E_WALLET, Wallet.TYPE_CASH),
            defaultInstallWalletPresets.map { it.type }
        )
        assertEquals(listOf("cash"), defaultInstallWalletPresets.filter { it.isDefaultWallet }.map { it.id })
        // 现金预设统一使用金色系图标与卡面色。
        assertEquals("#E0A93B", findWalletPreset("cash")?.colorHex())
    }

    @Test
    fun `preset catalog has unique ids and complete categories`() {
        val ids = walletPresets.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        WalletPresetCategory.entries.forEach { category ->
            assertTrue(category.name, walletPresets.any { it.category == category })
        }
        val expectedQuick = listOf("cash", "wechat", "alipay", "debit_card")
        assertEquals(expectedQuick, DEFAULT_WALLET_QUICK_PRESET_IDS)
        assertTrue(expectedQuick.all { id -> walletPresets.any { it.id == id } })
    }

    @Test
    fun `normalizeQuickPresetIds filters unknown deduplicates and falls back`() {
        assertEquals(DEFAULT_WALLET_QUICK_PRESET_IDS, normalizeQuickPresetIds(emptyList()))
        assertEquals(DEFAULT_WALLET_QUICK_PRESET_IDS, normalizeQuickPresetIds(listOf("unknown", " ")))
        assertEquals(
            listOf("wechat", "cash", "credit_card", "fund"),
            normalizeQuickPresetIds(listOf("wechat", "wechat", "unknown", "cash", "credit_card", "fund", "stock"))
        )
        assertEquals(
            listOf("wechat", "cash", "credit_card", "fund"),
            resolveQuickPresets(listOf("wechat", "cash", "credit_card", "fund")).map { it.id }
        )
    }

    @Test
    fun `brand catalog maps every wallet brand icon to a drawable`() {
        val all = walletPaymentBrandIcons + walletBankBrandIcons
        assertEquals(all.size, all.map { it.icon }.distinct().size)
        all.forEach { brand ->
            assertNotNull(brand.icon.name, walletBrandIconResForIcon(brand.icon))
        }
        assertNull(walletBrandIconResForIcon(AppIcon.Payments))
        assertNotNull(walletBrandIconResForIcon(AppIcon.WalletCash))
        assertNotNull(walletBrandIconResFor(AppIcon.Payments, "现金"))
        assertNotNull(walletBrandIconResFor(AppIcon.Payments, "Cash"))
        assertNull(walletBrandIconResFor(AppIcon.Star, "现金"))
        assertNull(walletBrandIconResFor(AppIcon.Star, "微信"))
        assertNotNull(walletBrandIconResFor(AppIcon.MoreHoriz, "微信"))
        assertNotNull(walletBrandIconResFor(AppIcon.AccountBalance, "支付宝"))
        assertNotNull(walletBrandIconResFor(AppIcon.CreditCard, "招商银行"))
        assertTrue(walletPaymentBrandIcons.any { it.icon == AppIcon.WalletCash })
        assertNotNull(walletBrandIconResFor(AppIcon.WalletIcbc, "任意名称"))
        // 用户手选通用 Payments 图标时不再被名称里的“招商银行”覆盖。
        assertNull(walletBrandIconResFor(AppIcon.Payments, "招商银行"))
        assertNotNull(walletBrandIconResByName("支付宝"))
        assertNotNull(walletBrandIconResByName("美团月付"))
        assertNull(walletBrandIconResByName("零钱"))
    }

    @Test
    fun `icon color is independent from card background color`() {
        val legacy = Wallet(name = "现金", color = "#E0A93B", iconColor = "")
        assertEquals("#E0A93B", legacy.resolvedIconColorHex())
        val custom = Wallet(name = "现金", color = "#1677FF", iconColor = "#E0A93B")
        assertEquals("#E0A93B", custom.resolvedIconColorHex())
    }

    @Test
    fun `only bank card presets can pick bank brand icons`() {
        assertTrue(walletPresetSupportsBankIcon("debit_card"))
        assertTrue(walletPresetSupportsBankIcon("credit_card"))
        assertTrue(walletPresetSupportsBankIcon("credit_other"))
        listOf(
            "cash", "wechat", "alipay", "other",
            "huabei", "jiebei", "jd_baitiao", "douyin_pay", "meituan_pay",
            "stock", "fund", "invest_other",
            "meal_card", "transit_card", "member_card", "topup_other",
            "borrow_in", "lend_out"
        ).forEach { id ->
            assertTrue(id, findWalletPreset(id) != null)
            assertFalse(id, walletPresetSupportsBankIcon(id))
        }
        assertFalse(walletPresetSupportsBankIcon(null))
    }

    @Test
    fun `bank icon selection exposes bank name label and payment icons do not`() {
        assertNotNull(walletBankLabelResForIcon(AppIcon.WalletIcbc))
        assertNotNull(walletBankLabelResForIcon(AppIcon.WalletCmb))
        assertNull(walletBankLabelResForIcon(AppIcon.WalletAlipay))
        assertNull(walletBankLabelResForIcon(AppIcon.Payments))
        assertFalse(walletPaymentBrandIcons.any { it.isBank })
        assertTrue(walletBankBrandIcons.all { it.isBank })
    }
}
