package com.palmnote.ui.settings

import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.BillType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class WalletDetailCalculatorTest {

    private val today = YearMonth.of(2026, 12)
    private val walletId = 7L

    private fun bill(
        type: BillType,
        walletAmount: Long,
        yearMonth: String,
        walletId: Long? = this.walletId,
        toWalletId: Long? = null,
        toWalletAmount: Long? = null
    ) = Bill(
        amount = walletAmount,
        type = type,
        category = "其他",
        date = 0L,
        yearMonth = yearMonth,
        walletId = walletId,
        toWalletId = toWalletId,
        walletAmount = walletAmount,
        toWalletAmount = toWalletAmount
    )

    @Test
    fun `totals and current month follow wallet amount and skip transfers`() {
        val bills = listOf(
            bill(BillType.EXPENSE, 1200, "2026-12"),
            bill(BillType.EXPENSE, 800, "2026-11"),
            bill(BillType.INCOME, 5000, "2026-12"),
            // 转出到别的账户：不计收支，只计笔数
            bill(BillType.TRANSFER, 3000, "2026-12", toWalletId = 9L, toWalletAmount = 3000),
            // 从别的账户转入本账户：本账户是 toWalletId，不计支出
            bill(BillType.TRANSFER, 2000, "2026-12", walletId = 9L, toWalletId = walletId, toWalletAmount = 2000),
            // 与本账户无关的账单不参与统计
            bill(BillType.EXPENSE, 9999, "2026-12", walletId = 9L)
        )

        val stats = WalletDetailCalculator.compute(bills, walletId, today)

        assertEquals(5, stats.billCount)
        assertEquals(2000L, stats.totalExpense)
        assertEquals(5000L, stats.totalIncome)
        assertEquals(1200L, stats.monthExpense)
        assertEquals(5000L, stats.monthIncome)
        assertEquals(3800L, stats.monthBalance)
    }

    @Test
    fun `recent months are six buckets oldest to newest and zero filled`() {
        val bills = listOf(
            bill(BillType.EXPENSE, 100, "2026-07"),
            bill(BillType.EXPENSE, 250, "2026-07"),
            bill(BillType.EXPENSE, 400, "2026-12"),
            // 超出 6 个月窗口（2026-06）：仍进累计，不进趋势
            bill(BillType.EXPENSE, 900, "2026-06"),
            // 未来月份（异常数据）：不进趋势，也不进本月
            bill(BillType.EXPENSE, 50, "2027-01")
        )

        val stats = WalletDetailCalculator.compute(bills, walletId, today)

        assertEquals(
            listOf("2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12"),
            stats.recentMonths.map { it.yearMonth }
        )
        assertEquals(listOf(350L, 0L, 0L, 0L, 0L, 400L), stats.recentMonths.map { it.expense })
        assertEquals(1700L, stats.totalExpense)
        assertEquals(400L, stats.monthExpense)
    }

    @Test
    fun `income side is excluded when bill only targets the wallet`() {
        // 收入只挂在 toWalletId（非正常记账，但旧数据可能残留）：不应计入本账户收入
        val stats = WalletDetailCalculator.compute(
            listOf(bill(BillType.INCOME, 1000, "2026-12", walletId = 9L, toWalletId = walletId)),
            walletId,
            today
        )
        assertEquals(0L, stats.totalIncome)
        assertEquals(0L, stats.monthIncome)
        assertEquals(1, stats.billCount)
    }

    @Test
    fun `empty bills produce zeroed stats with six zero buckets`() {
        val stats = WalletDetailCalculator.compute(emptyList(), walletId, today)
        assertEquals(WalletDetailStats(), stats.copy(recentMonths = emptyList()))
        assertEquals(6, stats.recentMonths.size)
        assertEquals(true, stats.recentMonths.all { it.expense == 0L })
    }

    private fun creditWallet(
        currentBalance: Long = 0L,
        creditLimit: Long = 0L,
        billingDay: Int = 0,
        repayDay: Int = 0
    ) = Wallet(
        id = walletId,
        name = "信用卡",
        type = Wallet.TYPE_CREDIT_CARD,
        initialBalance = 0L,
        currentBalance = currentBalance,
        creditLimit = creditLimit,
        billingDay = billingDay,
        repayDay = repayDay
    )

    @Test
    fun `credit insight is null for non credit wallets`() {
        val wallet = Wallet(id = walletId, name = "储蓄卡", type = Wallet.TYPE_BANK_CARD)
        assertNull(WalletDetailCalculator.creditCardInsight(wallet, LocalDate.of(2026, 12, 18)))
    }

    @Test
    fun `credit insight is null when limit and schedule are all unset`() {
        assertNull(
            WalletDetailCalculator.creditCardInsight(
                creditWallet(currentBalance = 5000L),
                LocalDate.of(2026, 12, 18)
            )
        )
    }

    @Test
    fun `credit insight computes available credit and usage ratio`() {
        val insight = WalletDetailCalculator.creditCardInsight(
            creditWallet(currentBalance = 252410L, creditLimit = 5000000L, billingDay = 25, repayDay = 13),
            LocalDate.of(2026, 12, 18)
        )!!
        assertEquals(5000000L, insight.creditLimit)
        assertEquals(252410L, insight.debt)
        assertEquals(5000000L - 252410L, insight.availableCredit)
        assertEquals(252410f / 5000000f, insight.usedRatio, 0.0001f)
        // 今天 12-18：账单日 25 在本月未到（12-25），还款日 13 已过 → 顺延到 2027-01-13
        assertEquals(LocalDate.of(2026, 12, 25), insight.nextBillingDate)
        assertEquals(LocalDate.of(2027, 1, 13), insight.nextRepayDate)
        assertEquals(26L, insight.daysToRepay)
        assertEquals(true, insight.hasCreditLimit)
        assertEquals(true, insight.hasSchedule)
    }

    @Test
    fun `credit insight clamps ratio and available when debt exceeds limit`() {
        val insight = WalletDetailCalculator.creditCardInsight(
            creditWallet(currentBalance = 9000000L, creditLimit = 5000000L, repayDay = 18),
            LocalDate.of(2026, 12, 18)
        )!!
        assertEquals(0L, insight.availableCredit)
        assertEquals(1f, insight.usedRatio, 0f)
        // 今天正好是还款日：返回今天，倒计时 0 天
        assertEquals(LocalDate.of(2026, 12, 18), insight.nextRepayDate)
        assertEquals(0L, insight.daysToRepay)
        // 只有还款日：账单日未设置
        assertNull(insight.nextBillingDate)
    }

    @Test
    fun `credit insight treats overpaid balance as zero debt`() {
        val insight = WalletDetailCalculator.creditCardInsight(
            creditWallet(currentBalance = -3000L, creditLimit = 100000L),
            LocalDate.of(2026, 12, 18)
        )!!
        assertEquals(0L, insight.debt)
        assertEquals(100000L, insight.availableCredit)
        assertEquals(0f, insight.usedRatio, 0f)
        assertEquals(false, insight.hasSchedule)
    }

    @Test
    fun `next monthly day includes today and rolls over to next month`() {
        val today = LocalDate.of(2026, 12, 18)
        assertEquals(LocalDate.of(2026, 12, 18), WalletDetailCalculator.nextMonthlyDay(today, 18))
        assertEquals(LocalDate.of(2026, 12, 20), WalletDetailCalculator.nextMonthlyDay(today, 20))
        assertEquals(LocalDate.of(2027, 1, 5), WalletDetailCalculator.nextMonthlyDay(today, 5))
        assertEquals(LocalDate.of(2026, 12, 28), WalletDetailCalculator.nextMonthlyDay(today, 28))
        assertEquals(LocalDate.of(2027, 1, 1), WalletDetailCalculator.nextMonthlyDay(today, 1))
        assertNull(WalletDetailCalculator.nextMonthlyDay(today, 0))
        assertNull(WalletDetailCalculator.nextMonthlyDay(today, 29))
    }
}
