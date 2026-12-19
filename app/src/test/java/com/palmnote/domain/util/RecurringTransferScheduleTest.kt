package com.palmnote.domain.util

import com.palmnote.domain.model.RecurringFrequency
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringTransferScheduleTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(y: Int, m: Int, d: Int, h: Int = 9, min: Int = 30): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `按月遇到短月回退到月末并保持原始锚定日`() {
        val jan31 = millis(2026, 1, 31)
        val anchor = RecurringTransferSchedule.anchorDay(jan31, zone)
        assertEquals(31, anchor)
        val feb = RecurringTransferSchedule.nextOccurrence(jan31, RecurringFrequency.MONTHLY, anchor, zone)
        assertEquals(millis(2026, 2, 28), feb)
        val mar = RecurringTransferSchedule.nextOccurrence(feb, RecurringFrequency.MONTHLY, anchor, zone)
        assertEquals(millis(2026, 3, 31), mar)
    }

    @Test
    fun `闰年二月二十九按年顺延到平年二月二十八`() {
        val leap = millis(2028, 2, 29)
        val anchor = RecurringTransferSchedule.anchorDay(leap, zone)
        val next = RecurringTransferSchedule.nextOccurrence(leap, RecurringFrequency.YEARLY, anchor, zone)
        assertEquals(millis(2029, 2, 28), next)
    }

    @Test
    fun `每周与每日保留本地时间点`() {
        val start = millis(2026, 12, 18, 8, 15)
        val weekly = RecurringTransferSchedule.nextOccurrence(start, RecurringFrequency.WEEKLY, 18, zone)
        assertEquals(millis(2026, 12, 25, 8, 15), weekly)
        val daily = RecurringTransferSchedule.nextOccurrence(start, RecurringFrequency.DAILY, 18, zone)
        assertEquals(millis(2026, 12, 19, 8, 15), daily)
    }

    @Test
    fun `firstAfter 跳过已过期的多个周期`() {
        val start = millis(2026, 10, 18)
        val anchor = RecurringTransferSchedule.anchorDay(start, zone)
        val now = millis(2026, 12, 19)
        val next = RecurringTransferSchedule.firstAfter(start, RecurringFrequency.MONTHLY, anchor, now, zone)
        assertEquals(millis(2027, 1, 18), next)
    }

    @Test
    fun `firstAfter 在起点尚未到期时保持起点`() {
        val from = millis(2027, 1, 18)
        val now = millis(2026, 12, 19)
        assertEquals(
            from,
            RecurringTransferSchedule.firstAfter(from, RecurringFrequency.MONTHLY, 18, now, zone)
        )
    }
}
