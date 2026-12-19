package com.palmnote.ui.bills

import com.palmnote.data.db.entity.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletPickerFilterTest {

    private val wallets = listOf(
        Wallet(id = 1, name = "招行储蓄卡", type = "BANK_CARD", bankName = "招商银行", cardNumber = "6225", currency = "CNY"),
        Wallet(id = 2, name = "微信零钱", type = "E_WALLET", bankName = "微信", cardNumber = "8821", currency = "CNY"),
        Wallet(id = 3, name = "USD Savings", type = "BANK_CARD", bankName = "Chase", cardNumber = "0042", currency = "USD")
    )

    @Test
    fun `空查询与纯空格返回全部`() {
        assertEquals(wallets, filterWalletsForPicker(wallets, ""))
        assertEquals(wallets, filterWalletsForPicker(wallets, "   "))
    }

    @Test
    fun `按账户名称忽略大小写与首尾空格过滤`() {
        assertEquals(listOf(wallets[2]), filterWalletsForPicker(wallets, "  usd "))
        assertEquals(listOf(wallets[1]), filterWalletsForPicker(wallets, " 微信 "))
    }

    @Test
    fun `按银行名过滤`() {
        assertEquals(listOf(wallets[0]), filterWalletsForPicker(wallets, "招商"))
        assertEquals(listOf(wallets[2]), filterWalletsForPicker(wallets, "chase"))
    }

    @Test
    fun `按卡号尾号过滤`() {
        assertEquals(listOf(wallets[1]), filterWalletsForPicker(wallets, "8821"))
        assertEquals(listOf(wallets[2]), filterWalletsForPicker(wallets, "42"))
    }

    @Test
    fun `按币种过滤`() {
        assertEquals(listOf(wallets[2]), filterWalletsForPicker(wallets, "usd"))
        assertEquals(listOf(wallets[0], wallets[1]), filterWalletsForPicker(wallets, "cny"))
    }

    @Test
    fun `无匹配返回空列表进入无结果态`() {
        assertTrue(filterWalletsForPicker(wallets, "不存在的账户").isEmpty())
    }
}
