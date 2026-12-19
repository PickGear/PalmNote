package com.palmnote.domain.util

import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.domain.model.BillType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BillMoneyCalculatorTest {

    private fun rate(code: String, toBase: String, source: String = ExchangeRate.SOURCE_AUTO) =
        ExchangeRate(code, toBase, effectiveOn = 100L, source = source, updatedAt = 0L)

    @Test
    fun `同币种不取汇率三层金额一致`() {
        val result = BillMoneyCalculator.compute(
            type = BillType.EXPENSE,
            amountRaw = "12.34",
            formCurrency = "",
            walletCurrency = "CNY",
            baseCurrency = "CNY",
            toWalletCurrency = null,
            rateToWalletInput = "",
            toWalletAmountInput = "",
            rates = emptyList(),
            day = 100L
        )
        assertEquals(1234L, result.amountMinor)
        assertEquals(1234L, result.walletAmountMinor)
        assertEquals(1234L, result.baseAmountMinor)
        assertEquals("1", result.rateToWallet)
        assertEquals("1", result.rateWalletToBase)
        assertNull(result.rateDate)
        assertNull(result.missingRateFrom)
    }

    @Test
    fun `外币消费走账户币种入账并按本位币计入报表`() {
        val result = BillMoneyCalculator.compute(
            type = BillType.EXPENSE,
            amountRaw = "10",
            formCurrency = "USD",
            walletCurrency = "CNY",
            baseCurrency = "CNY",
            toWalletCurrency = null,
            rateToWalletInput = "",
            toWalletAmountInput = "",
            rates = listOf(rate("USD", "7.2")),
            day = 100L
        )
        assertEquals(1000L, result.amountMinor)
        assertEquals(7200L, result.walletAmountMinor)
        assertEquals(7200L, result.baseAmountMinor)
        assertEquals("7.2", result.rateToWallet)
        assertEquals("1", result.rateWalletToBase)
        assertEquals(ExchangeRate.SOURCE_AUTO, result.rateSource)
        assertEquals(100L, result.rateDate)
    }

    @Test
    fun `缺汇率时阻断并返回缺失币种对`() {
        val result = BillMoneyCalculator.compute(
            type = BillType.EXPENSE,
            amountRaw = "10",
            formCurrency = "USD",
            walletCurrency = "CNY",
            baseCurrency = "CNY",
            toWalletCurrency = null,
            rateToWalletInput = "",
            toWalletAmountInput = "",
            rates = emptyList(),
            day = 100L
        )
        assertEquals("USD", result.missingRateFrom)
        assertEquals("CNY", result.missingRateTo)
        assertNull(result.walletAmountMinor)
        assertNull(result.baseAmountMinor)
    }

    @Test
    fun `外币钱包按最新汇率折算本位币`() {
        val result = BillMoneyCalculator.compute(
            type = BillType.EXPENSE,
            amountRaw = "10",
            formCurrency = "",
            walletCurrency = "USD",
            baseCurrency = "CNY",
            toWalletCurrency = null,
            rateToWalletInput = "",
            toWalletAmountInput = "",
            rates = listOf(rate("USD", "7.2")),
            day = 100L
        )
        assertEquals(1000L, result.amountMinor)
        assertEquals(1000L, result.walletAmountMinor)
        assertEquals(7200L, result.baseAmountMinor)
        assertEquals("7.2", result.rateWalletToBase)
    }

    @Test
    fun `跨币种转账自动折算到账金额并换成本位币`() {
        val result = BillMoneyCalculator.compute(
            type = BillType.TRANSFER,
            amountRaw = "1000",
            formCurrency = "",
            walletCurrency = "JPY",
            baseCurrency = "CNY",
            toWalletCurrency = "USD",
            rateToWalletInput = "",
            toWalletAmountInput = "",
            rates = listOf(rate("JPY", "0.048"), rate("USD", "7.2")),
            day = 100L
        )
        assertEquals(1000L, result.amountMinor)
        assertEquals(1000L, result.walletAmountMinor)
        assertEquals(667L, result.toWalletAmountMinor)
        assertEquals(4800L, result.baseAmountMinor)
        assertNull(result.missingRateFrom)
    }

    @Test
    fun `跨币种转账缺汇率时可手填到账金额`() {
        val result = BillMoneyCalculator.compute(
            type = BillType.TRANSFER,
            amountRaw = "100",
            formCurrency = "",
            walletCurrency = "CNY",
            baseCurrency = "CNY",
            toWalletCurrency = "USD",
            rateToWalletInput = "",
            toWalletAmountInput = "15",
            rates = emptyList(),
            day = 100L
        )
        assertEquals(10000L, result.amountMinor)
        assertEquals(1500L, result.toWalletAmountMinor)
        assertEquals("USD", result.toWalletCurrency)
        assertNull(result.missingRateFrom)
    }

    @Test
    fun `零位与三位小数币种按元数据解析`() {
        assertEquals(1000L, com.palmnote.domain.model.CurrencyMeta.JPY.parseMinor("1000"))
        assertEquals(1001L, com.palmnote.domain.model.CurrencyMeta.JPY.parseMinor("1000.6"))
        assertEquals(1234L, com.palmnote.domain.model.CurrencyMeta.KWD.parseMinor("1.234"))
        assertEquals("1000", com.palmnote.domain.model.CurrencyMeta.JPY.toPlainString(1000L))
    }
}
