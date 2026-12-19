package com.palmnote.domain.util

import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.data.db.entity.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletDistributionTest {

    private val today = 20_000L

    private fun wallet(
        id: Long,
        type: String,
        balance: Long,
        currency: String = "CNY",
        enabled: Boolean = true
    ) = Wallet(
        id = id,
        name = "w$id",
        type = type,
        currentBalance = balance,
        currency = currency,
        isEnabled = enabled
    )

    @Test
    fun `按银行电子钱包投资现金与其他汇总并排除信用卡与停用账户`() {
        val wallets = listOf(
            wallet(1, Wallet.TYPE_BANK_CARD, 6_000),
            wallet(2, Wallet.TYPE_E_WALLET, 1_000),
            wallet(3, Wallet.TYPE_INVESTMENT, 2_000),
            wallet(4, Wallet.TYPE_CASH, 500),
            wallet(5, Wallet.TYPE_OTHER, 500),
            wallet(6, Wallet.TYPE_CREDIT_CARD, 5_000),
            wallet(7, Wallet.TYPE_E_WALLET, 1_000, enabled = false)
        )
        val slices = WalletDistribution.calculate(wallets, emptyList(), "CNY", today)
        assertEquals(
            listOf(
                WalletDistribution.Segment.BANK to 60,
                WalletDistribution.Segment.E_WALLET to 10,
                WalletDistribution.Segment.INVESTMENT to 20,
                WalletDistribution.Segment.CASH to 5,
                WalletDistribution.Segment.OTHER to 5
            ),
            slices.map { it.segment to it.percent }
        )
        assertEquals(10_000L, slices.sumOf { it.amountBaseMinor })
    }

    @Test
    fun `金额为0或负数的段隐藏`() {
        val wallets = listOf(
            wallet(1, Wallet.TYPE_BANK_CARD, 1_000),
            wallet(2, Wallet.TYPE_INVESTMENT, 0),
            wallet(3, Wallet.TYPE_CASH, -10)
        )
        val slices = WalletDistribution.calculate(wallets, emptyList(), "CNY", today)
        assertEquals(listOf(WalletDistribution.Segment.BANK), slices.map { it.segment })
    }

    @Test
    fun `外币按汇率折算本位币，缺汇率钱包不计入`() {
        val rates = listOf(
            ExchangeRate("USD", "7.0", effectiveOn = 19_000L, source = ExchangeRate.SOURCE_MANUAL, updatedAt = 1)
        )
        val wallets = listOf(
            wallet(1, Wallet.TYPE_BANK_CARD, 100_00, currency = "CNY"),
            wallet(2, Wallet.TYPE_E_WALLET, 10_00, currency = "USD"),
            wallet(3, Wallet.TYPE_E_WALLET, 999_00, currency = "EUR")
        )
        val slices = WalletDistribution.calculate(wallets, rates, "CNY", today)
        val bank = slices.first { it.segment == WalletDistribution.Segment.BANK }
        val ewallet = slices.first { it.segment == WalletDistribution.Segment.E_WALLET }
        assertEquals(10_000L, bank.amountBaseMinor)
        assertEquals(7_000L, ewallet.amountBaseMinor)
        assertEquals(59, bank.percent)
        assertEquals(41, ewallet.percent)
    }

    @Test
    fun `多段占比按最大余数取整且总和恒为100`() {
        val wallets = listOf(
            wallet(1, Wallet.TYPE_BANK_CARD, 100),
            wallet(2, Wallet.TYPE_E_WALLET, 100),
            wallet(3, Wallet.TYPE_CASH, 100)
        )
        val slices = WalletDistribution.calculate(wallets, emptyList(), "CNY", today)
        assertEquals(100, slices.sumOf { it.percent })
        assertEquals(listOf(34, 33, 33), slices.map { it.percent })
    }

    @Test
    fun `无非资产余额时返回空列表`() {
        val wallets = listOf(
            wallet(1, Wallet.TYPE_CREDIT_CARD, 100_00),
            wallet(2, Wallet.TYPE_BANK_CARD, 0)
        )
        assertTrue(WalletDistribution.calculate(wallets, emptyList(), "CNY", today).isEmpty())
    }
}
