package com.palmnote.domain.util

import com.palmnote.data.db.dao.BudgetSpendRow
import com.palmnote.data.db.entity.Budget
import com.palmnote.domain.model.BudgetPeriod
import com.palmnote.domain.model.BudgetProgress
import com.palmnote.domain.model.BudgetScope
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 预算进度的纯计算：给定「预算模板 + 区间支出聚合行 + 当前时刻」，算出每条预算用掉多少。
 *
 * 刻意不碰数据库与 Flow——周/月/年窗口和三种口径的换算全在这里，
 * 用 JVM 单测就能钉住，不必起 Robolectric。
 */
object BudgetCalculator {

    /** 某周期在当前时刻的窗口（含首含尾，毫秒）。周与全 App 口径一致：周一起始。 */
    fun windowOf(period: BudgetPeriod, now: Long): Pair<Long, Long> = when (period) {
        BudgetPeriod.WEEK -> DateUtils.getWeekStartForDate(now) to DateUtils.getWeekEndForDate(now)
        BudgetPeriod.MONTH -> DateUtils.getMonthStartForDate(now) to DateUtils.getMonthEndForDate(now)
        BudgetPeriod.YEAR -> DateUtils.getYearStartForDate(now) to DateUtils.getYearEndForDate(now)
    }

    /**
     * 上一期**同期**的窗口（含首含尾）：从上一期起点，到「与本期内已过天数相同」的那一天为止。
     *
     * 卡片上的环比拿它和本期比。本期支出只算到今天，上期若取整期，每月上旬必然是
     * 「5 天对 28 天」的大幅下降，绿箭头只是月初的假象；取同期才是同口径。
     *
     * - 上一期的定位：拿「本期起点前 1 毫秒」去求窗口，自然落到上一周 / 上一月 / 上一年。
     *   不手写 -7 天 / -1 个月 / -1 年：月份长度不等、闰年会出错，而窗口函数本身已经
     *   处理了边界。一处技巧省掉三套日期算术。
     * - 同期日 = 上期起点 + 本期内已过的天数（0 起）：月对日、周对星期几、年对 day-of-year。
     * - 上期比本期短时（3 月 31 日对 2 月）截到上期最后一天。
     */
    fun previousWindowOf(period: BudgetPeriod, now: Long): Pair<Long, Long> {
        val currentStart = windowOf(period, now).first
        val (previousStart, previousEnd) = windowOf(period, currentStart - 1L)
        val previousStartDate = DateUtils.millisToLocalDate(previousStart)
        val elapsedDays = ChronoUnit.DAYS.between(
            DateUtils.millisToLocalDate(currentStart),
            DateUtils.millisToLocalDate(now)
        )
        val sameDay = minOf(
            previousStartDate.plusDays(elapsedDays),
            DateUtils.millisToLocalDate(previousEnd)
        )
        // 同期日整天都算进去：结束时刻与周期窗口同一口径（当天 23:59:59.999）
        val sameDayEnd = sameDay.plusDays(1)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1L
        return previousStart to sameDayEnd
    }

    /**
     * 一条预算用掉多少（分）。
     *
     * - 总额：所有账本所有分类求和；
     * - 账本：该账本的支出；
     * - 分类：该分类的支出（跨账本）。
     */
    fun spentOf(budget: Budget, rows: List<BudgetSpendRow>): Long = when (budget.scopeEnum) {
        BudgetScope.TOTAL -> rows.sumOf { it.total }
        BudgetScope.BOOK -> rows.filter { it.accountBookId == budget.bookId }.sumOf { it.total }
        BudgetScope.CATEGORY -> rows.filter { it.category == budget.category }.sumOf { it.total }
    }

    /**
     * 把全部预算换算成进度列表。
     *
     * [rowsByPeriod] 是每个周期的支出聚合行（仓库层一次查好三种窗口，避免每条约一次 SQL）。
     * 结果按「严重程度降序、比例降序」排，调用方取第一条就是最该提醒的那条。
     */
    fun compute(
        budgets: List<Budget>,
        rowsByPeriod: Map<BudgetPeriod, List<BudgetSpendRow>>,
        now: Long,
        /**
         * 上一期**同期**各周期的支出聚合行（用于环比）。传空 = 不算环比，[BudgetProgress.previousSpent] 为 null。
         */
        previousRowsByPeriod: Map<BudgetPeriod, List<BudgetSpendRow>> = emptyMap()
    ): List<BudgetProgress> = budgets.map { budget ->
        val period = budget.periodEnum
        val (start, end) = windowOf(period, now)
        val previousRows = previousRowsByPeriod[period]
        BudgetProgress(
            budget = budget,
            spent = spentOf(budget, rowsByPeriod[period].orEmpty()),
            windowStart = start,
            windowEnd = end,
            // 没查上期就不给值（null），别退化成 0 让 UI 显示成「比上期少 100%」
            previousSpent = previousRows?.let { spentOf(budget, it) }
        )
    }.sortedWith(compareByDescending<BudgetProgress> { it.severity }.thenByDescending { it.ratio })
}
