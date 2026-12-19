package com.palmnote.ui.life

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 日期弹层的两个纯计算：tab 高亮派生、近三月下界。
 *
 * 这两处都是「看起来只有一行、错了却很难发现」的类型：tab 高亮错位会让用户以为点错了，
 * 下界算错（跨年、月末）会让整月格子变灰而没人报错。
 */
class LifeCalSelectionTest {

    @Test
    fun `tabIndexOf 本月与近三月共用月历视图但高亮不同档`() {
        assertEquals(0, tabIndexOf(LifeCalStage.CALENDAR, nearThreeMonths = false))
        assertEquals(1, tabIndexOf(LifeCalStage.CALENDAR, nearThreeMonths = true))
        assertEquals(2, tabIndexOf(LifeCalStage.YEAR, nearThreeMonths = false))
        assertEquals(3, tabIndexOf(LifeCalStage.MONTH, nearThreeMonths = false))
        // 从近三月进快选：高亮应跟着视图走，不受范围开关影响
        assertEquals(2, tabIndexOf(LifeCalStage.YEAR, nearThreeMonths = true))
        assertEquals(3, tabIndexOf(LifeCalStage.MONTH, nearThreeMonths = true))
    }

    @Test
    fun `nearThreeStart 取前两个月的一号_跨年`() {
        // 1 月往前推 2 个月 = 上一年 11 月，不是 12 月
        assertEquals(LocalDate.of(2026, 11, 1), nearThreeStart(LocalDate.of(2027, 1, 15)))
        assertEquals(LocalDate.of(2026, 11, 1), nearThreeStart(LocalDate.of(2027, 1, 1)))
        assertEquals(LocalDate.of(2025, 11, 1), nearThreeStart(LocalDate.of(2026, 1, 31)))
    }

    @Test
    fun `nearThreeStart 不受月末天数影响`() {
        // 3 月 31 日往前推两个月是 1 月 31 日 -> 取 1 月 1 日；不能出现 1 月 31 日这种把范围收窄的结果
        assertEquals(LocalDate.of(2026, 1, 1), nearThreeStart(LocalDate.of(2026, 3, 31)))
        // 5 月 31 日往前推两个月是 3 月 31 日 -> 3 月 1 日
        assertEquals(LocalDate.of(2026, 3, 1), nearThreeStart(LocalDate.of(2026, 5, 31)))
        // 闰年 2 月末
        assertEquals(LocalDate.of(2028, 2, 1), nearThreeStart(LocalDate.of(2028, 4, 30)))
    }

    @Test
    fun `nearThreeStart 覆盖三个自然月`() {
        val today = LocalDate.of(2026, 12, 13)
        val start = nearThreeStart(today)
        assertEquals(10, start.monthValue)
        // 下界含当月共 3 个月：10 / 11 / 12
        assertEquals(
            3,
            java.time.temporal.ChronoUnit.MONTHS.between(start, today.withDayOfMonth(1)) + 1
        )
    }
}
