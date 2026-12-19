package com.palmnote.domain.util

import com.palmnote.domain.model.RecurringFrequency
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** 周期转账的日期推算：保留本地时间点，按月/年遇到短月回退到月末，并保持原始锚定日。 */
object RecurringTransferSchedule {
    fun anchorDay(date: Long, zone: ZoneId = ZoneId.systemDefault()): Int =
        Instant.ofEpochMilli(date).atZone(zone).dayOfMonth

    fun nextOccurrence(
        from: Long,
        frequency: RecurringFrequency,
        anchorDay: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val local = Instant.ofEpochMilli(from).atZone(zone).toLocalDateTime()
        val next: LocalDateTime = when (frequency) {
            RecurringFrequency.DAILY -> local.plusDays(1)
            RecurringFrequency.WEEKLY -> local.plusWeeks(1)
            RecurringFrequency.MONTHLY -> {
                val targetMonth = local.plusMonths(1)
                targetMonth.withDayOfMonth(anchorDay.coerceIn(1, targetMonth.toLocalDate().lengthOfMonth()))
            }
            RecurringFrequency.YEARLY -> {
                val targetYear = local.plusYears(1)
                targetYear.withDayOfMonth(anchorDay.coerceIn(1, targetYear.toLocalDate().lengthOfMonth()))
            }
        }
        return next.atZone(zone).toInstant().toEpochMilli()
    }

    /** 从 [from] 起推进到严格晚于 [after] 的第一次执行时间。 */
    fun firstAfter(
        from: Long,
        frequency: RecurringFrequency,
        anchorDay: Int,
        after: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        var cursor = from
        var guard = 0
        while (cursor <= after && guard < 1000) {
            cursor = nextOccurrence(cursor, frequency, anchorDay, zone)
            guard++
        }
        return cursor
    }
}
