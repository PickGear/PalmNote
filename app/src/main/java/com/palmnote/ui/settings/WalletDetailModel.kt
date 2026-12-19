package com.palmnote.ui.settings

import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.BillType
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 近 6 个月支出趋势的一根柱：yearMonth 是账单表同款 "yyyy-MM"。 */
data class WalletMonthExpense(
    val yearMonth: String,
    val expense: Long
)

/**
 * 账户详情页的派生统计。金额一律按「该账户币种」的入账金额计：
 * 支出/收入取 walletAmount（入账侧取 toWalletAmount），不混入账单原币种的 amount。
 */
data class WalletDetailStats(
    val billCount: Int = 0,
    val totalExpense: Long = 0L,
    val totalIncome: Long = 0L,
    val monthExpense: Long = 0L,
    val monthIncome: Long = 0L,
    /** 由旧到新，固定 6 项（含无支出的月份，值为 0）。 */
    val recentMonths: List<WalletMonthExpense> = emptyList()
) {
    /** 本月结余 = 本月收入 - 本月支出（与账单页「结余」同口径，不含转账）。 */
    val monthBalance: Long get() = monthIncome - monthExpense
}

/** 某个账户在某个月的收支合计（账户币种；不含转账）。 */
data class WalletFlowTotals(
    val expense: Long = 0L,
    val income: Long = 0L
) {
    val balance: Long get() = income - expense
}

/**
 * 信用卡的额度与账期视图数据（由 [WalletDetailCalculator.creditCardInsight] 推导）。
 * 额度/已用都是账户币种的最小单位；账期日号只存 1..28（见 Wallet.billingDay 注释）。
 */
data class CreditCardInsight(
    val creditLimit: Long,
    val debt: Long,
    val availableCredit: Long,
    /** 已用比例 0f..1f（欠款 ≥ 额度时钳到 1）；额度未设置时为 0f。 */
    val usedRatio: Float,
    val billingDay: Int,
    val repayDay: Int,
    val nextBillingDate: LocalDate?,
    val nextRepayDate: LocalDate?,
    /** 距下次还款日的天数：0 = 今天；未设置还款日时为 null。 */
    val daysToRepay: Long?
) {
    val hasCreditLimit: Boolean get() = creditLimit > 0L
    val hasSchedule: Boolean get() = billingDay > 0 || repayDay > 0
}

object WalletDetailCalculator {

    const val TREND_MONTHS = 6

    /** 账期日号上限：1..28 保证每个月都存在这一天，避开月末与闰年 2 月。 */
    const val MAX_CYCLE_DAY = 28

    /** 账户账单页的月份小计：只算 walletId 命中的支出/收入，转账不计（与 [compute] 同口径）。 */
    fun monthTotals(bills: List<Bill>, walletId: Long, yearMonth: String): WalletFlowTotals {
        var expense = 0L
        var income = 0L
        bills.forEach { bill ->
            if (bill.yearMonth != yearMonth || bill.walletId != walletId) return@forEach
            when (bill.type) {
                BillType.EXPENSE -> expense += bill.walletAmount
                BillType.INCOME -> income += bill.walletAmount
                BillType.TRANSFER -> Unit
            }
        }
        return WalletFlowTotals(expense, income)
    }

    /**
     * @param bills 该账户作为转出方或转入方的全部流水（顺序不限）
     * @param today 以它所在年月作为「本月」，并作为近 6 个月趋势的终点
     */
    fun compute(bills: List<Bill>, walletId: Long, today: YearMonth): WalletDetailStats {
        val months = (TREND_MONTHS - 1 downTo 0).map { today.minusMonths(it.toLong()).toString() }
        val monthIndex = months.withIndex().associate { it.value to it.index }
        val expenseByMonth = LongArray(months.size)
        val currentMonth = today.toString()
        var billCount = 0
        var totalExpense = 0L
        var totalIncome = 0L
        var monthExpense = 0L
        var monthIncome = 0L

        bills.forEach { bill ->
            val outgoing = bill.walletId == walletId
            val incoming = bill.toWalletId == walletId
            if (!outgoing && !incoming) return@forEach
            billCount += 1
            // 转账既不算支出也不算收入（与报表口径一致）：只计入笔数、
            // 出现在「最近账单」里。本账户作为转入方时 bill.type 仍可能是 EXPENSE（别人付的钱），
            // 所以只有 walletId 命中的一侧才计入收支。
            when (bill.type) {
                BillType.EXPENSE -> if (outgoing) {
                    val amount = bill.walletAmount
                    totalExpense += amount
                    if (bill.yearMonth == currentMonth) monthExpense += amount
                    monthIndex[bill.yearMonth]?.let { expenseByMonth[it] += amount }
                }

                BillType.INCOME -> if (outgoing) {
                    val amount = bill.walletAmount
                    totalIncome += amount
                    if (bill.yearMonth == currentMonth) monthIncome += amount
                }

                BillType.TRANSFER -> Unit
            }
        }

        return WalletDetailStats(
            billCount = billCount,
            totalExpense = totalExpense,
            totalIncome = totalIncome,
            monthExpense = monthExpense,
            monthIncome = monthIncome,
            recentMonths = months.mapIndexed { index, yearMonth ->
                WalletMonthExpense(yearMonth, expenseByMonth[index])
            }
        )
    }

    /**
     * 信用卡额度/账期视图数据。
     * - 非信用卡，或信用卡但额度/账单日/还款日都没设置 → 返回 null（页面改渲染「去设置」引导卡）；
     * - 欠款口径同 Wallet：`currentBalance` 正数 = 欠钱，负数（溢缴）按 0 计；
     * - 可用额度 = 额度 - 欠款，钳在 0..额度。
     */
    fun creditCardInsight(wallet: Wallet, today: LocalDate): CreditCardInsight? {
        if (wallet.type != Wallet.TYPE_CREDIT_CARD) return null
        val limit = wallet.creditLimit.coerceAtLeast(0L)
        val billingDay = wallet.billingDay.coerceIn(0, MAX_CYCLE_DAY)
        val repayDay = wallet.repayDay.coerceIn(0, MAX_CYCLE_DAY)
        if (limit == 0L && billingDay == 0 && repayDay == 0) return null
        val debt = wallet.currentBalance.coerceAtLeast(0L)
        val available = if (limit > 0L) (limit - debt).coerceIn(0L, limit) else 0L
        val ratio = if (limit > 0L) (debt.toFloat() / limit.toFloat()).coerceIn(0f, 1f) else 0f
        val nextBilling = nextMonthlyDay(today, billingDay)
        val nextRepay = nextMonthlyDay(today, repayDay)
        return CreditCardInsight(
            creditLimit = limit,
            debt = debt,
            availableCredit = available,
            usedRatio = ratio,
            billingDay = billingDay,
            repayDay = repayDay,
            nextBillingDate = nextBilling,
            nextRepayDate = nextRepay,
            daysToRepay = nextRepay?.let { ChronoUnit.DAYS.between(today, it) }
        )
    }

    /**
     * 下一个「每月第 day 天」（含今天：今天正好是该日则返回今天）。
     * day 不在 1..28 返回 null；day 在今天之前则顺延到下个月。
     */
    fun nextMonthlyDay(today: LocalDate, day: Int): LocalDate? {
        if (day !in 1..MAX_CYCLE_DAY) return null
        val thisMonth = today.withDayOfMonth(day)
        return if (thisMonth < today) thisMonth.plusMonths(1) else thisMonth
    }
}
