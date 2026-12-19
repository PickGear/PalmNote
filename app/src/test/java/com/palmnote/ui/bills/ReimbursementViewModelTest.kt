package com.palmnote.ui.bills

import android.content.Context
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.entity.Bill
import com.palmnote.domain.model.BillType
import com.palmnote.domain.repository.BillRepository
import com.palmnote.domain.repository.ReimbursementAllocation
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** 报销收入落库前的金额口径：三层金额必须与支出快照自洽，尤其账户币种与支出币种不同时。 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReimbursementViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repo: BillRepository
    private lateinit var prefs: PreferencesManager

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = mockk {
            every { getUnreimbursedBills() } returns flowOf(emptyList())
            every { getReimbursedBills() } returns flowOf(emptyList())
            every { getPendingReimbursementSummary() } returns flowOf(null)
            every { getTotalReimbursedAmount() } returns flowOf(null)
            coEvery { createReimbursementIncome(any(), any()) } returns 1L
            coEvery { applyReimbursement(any(), any(), any(), any()) } returns Unit
        }
        prefs = mockk {
            every { presetCategoryOverrides } returns flowOf(emptyMap())
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `本位币支出用外币钱包报销时 walletAmount 按快照汇率换算`() = runTest(dispatcher) {
        // 支出 100.00 CNY（本位币、可进报销列表），用 USD 钱包支付，快照 1 CNY = 0.14 USD
        val expense = Bill(
            amount = 10000,
            type = BillType.EXPENSE,
            category = "餐饮",
            date = 0L,
            yearMonth = "2026-12",
            currency = "CNY",
            walletCurrency = "USD",
            walletAmount = 1400,
            baseCurrency = "CNY",
            baseAmount = 10000,
            rateToWallet = "0.14",
            rateWalletToBase = "7.142857142857"
        )
        val vm = ReimbursementViewModel(repo, prefs, mockk<Context>())

        // 报销 60.00 CNY
        vm.markReimbursed(expense, amount = 6000, date = 0L, createIncome = true)
        testScheduler.advanceUntilIdle()

        val incomeSlot = slot<Bill>()
        coVerify { repo.createReimbursementIncome(capture(incomeSlot), any<List<ReimbursementAllocation>>()) }
        val income = incomeSlot.captured
        assertEquals("币种跟随支出", "CNY", income.currency)
        assertEquals("baseAmount 是本位币报销额", 6000L, income.baseAmount)
        assertEquals("walletCurrency 跟随支出账户", "USD", income.walletCurrency)
        assertEquals("60.00 CNY × 0.14 = 8.40 USD", 840L, income.walletAmount)
        assertEquals("快照汇率原样保留", "0.14", income.rateToWallet)
        assertEquals("反向汇率原样保留", "7.142857142857", income.rateWalletToBase)
    }

    @Test
    fun `同币种账户报销 walletAmount 与 amount 等值`() = runTest(dispatcher) {
        val expense = Bill(
            amount = 10000,
            type = BillType.EXPENSE,
            category = "餐饮",
            date = 0L,
            yearMonth = "2026-12",
            currency = "CNY",
            walletCurrency = "CNY",
            walletAmount = 10000,
            baseCurrency = "CNY",
            baseAmount = 10000,
            rateToWallet = "1"
        )
        val vm = ReimbursementViewModel(repo, prefs, mockk<Context>())

        vm.markReimbursed(expense, amount = 6000, date = 0L, createIncome = true)
        testScheduler.advanceUntilIdle()

        val incomeSlot = slot<Bill>()
        coVerify { repo.createReimbursementIncome(capture(incomeSlot), any<List<ReimbursementAllocation>>()) }
        assertEquals(6000L, incomeSlot.captured.walletAmount)
    }
}
