package com.palmnote.ui.bills

import com.palmnote.data.db.entity.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransferBalancePreviewTest {

    private fun wallet(id: Long, balance: Long, currency: String) = Wallet(
        id = id,
        name = "w$id",
        currentBalance = balance,
        currency = currency
    )

    @Test
fun `手续费从转出后余额扣除`() {
        val from = wallet(1, 10_000, "CNY")
        val to = wallet(2, 5_000, "CNY")
        val result = computeTransferBalancePreview("50", from, to, 5_000, 5_000, "CNY", feeMinor = 200)
        assertEquals(TransferBalancePreview(4_800, 10_000), result)
    }

    @Test
    fun `同币种展示转出与转入后余额`() {
        val from = wallet(1, 10_000, "CNY")
        val to = wallet(2, 5_000, "CNY")
        val result = computeTransferBalancePreview("500", from, to, 50_000, 50_000, "CNY")
        assertEquals(TransferBalancePreview(-40_000, 55_000), result)
    }

    @Test
    fun `跨币种有汇率时按各自记账金额计算`() {
        val from = wallet(1, 100_000, "CNY")
        val to = wallet(2, 20_000, "USD")
        val result = computeTransferBalancePreview("100", from, to, 10_000, 1_400, "USD")
        assertEquals(TransferBalancePreview(90_000, 21_400), result)
    }

    @Test
    fun `跨币种缺汇率不展示余额带`() {
        val from = wallet(1, 100_000, "CNY")
        val to = wallet(2, 20_000, "USD")
        assertNull(computeTransferBalancePreview("100", from, to, 10_000, null, "USD"))
    }

    @Test
    fun `金额为空或无效不展示余额带`() {
        val from = wallet(1, 100_000, "CNY")
        val to = wallet(2, 20_000, "CNY")
        assertNull(computeTransferBalancePreview("", from, to, 10_000, 10_000, "CNY"))
        assertNull(computeTransferBalancePreview("abc", from, to, 10_000, 10_000, "CNY"))
        assertNull(computeTransferBalancePreview("0", from, to, 0, 0, "CNY"))
    }

    @Test
    fun `转入钱包币种与预览币种不一致不展示余额带`() {
        val from = wallet(1, 100_000, "CNY")
        val to = wallet(2, 20_000, "USD")
        assertNull(computeTransferBalancePreview("100", from, to, 10_000, 14_000, "CNY"))
    }

    @Test
    fun `账户缺失不展示余额带`() {
        val to = wallet(2, 20_000, "CNY")
        assertNull(computeTransferBalancePreview("100", null, to, 10_000, 10_000, "CNY"))
        assertNull(computeTransferBalancePreview("100", wallet(1, 100, "CNY"), null, 10_000, 10_000, "CNY"))
    }
}
