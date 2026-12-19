package com.palmnote.domain.util

import com.palmnote.data.db.dao.LifeItemDao
import com.palmnote.ui.life.effectiveDueMillis
import com.palmnote.ui.life.overdueOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * 「周期维护」（内置「物品维护」模板）到期日口径的钉子。
 *
 * 2026-12-14 的缺陷：`dueDate` 镜像的是模板里第一个 DATE 字段 —— 对物品维护就是 `boughtAt`
 * （上次更换日），于是**买回来当天就算逾期**（牙刷 11-14 换的、周期 30 天，10 天后就被
 * 首页挂进逾期区）。正确口径 = `boughtAt + cycle`，且三处（Worker / 镜像列 / 看板投影）同源。
 */
class UpkeepCycleTest {

    private val zone: ZoneId = ZoneId.systemDefault()

    private fun ms(date: String): Long =
        LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun upkeepRow(dueDate: Long?, fieldsData: String) = LifeItemDao.LifeBoardItemRow(
        itemId = 1,
        title = "牙刷",
        status = "ACTIVE",
        fieldsData = fieldsData,
        createdAt = 0,
        updatedAt = 0,
        dueDate = dueDate,
        dueTime = null,
        isDemo = true,
        templateId = 18,
        templateName = "物品维护",
        icon = "build",
        color = "#FF8C42",
        category = BuiltinTemplates.PLAN_CATEGORY,
        fieldsConfig = "[]",
        isSpecial = false,
        repeatYearly = false
    )

    // ───────── upkeepDueMillisOrNull ─────────

    @Test
    fun `到期日_更换日期加周期天数`() {
        assertEquals(
            ms("2026-12-14"),
            upkeepDueMillisOrNull("""{"item":"牙刷","boughtAt":"2026-11-14","cycle":"30"}""")
        )
    }

    @Test
    fun `到期日_接受毫秒形态的更换日期`() {
        val boughtMs = ms("2026-09-20")
        assertEquals(
            ms("2026-12-19"),
            upkeepDueMillisOrNull("""{"boughtAt":"$boughtMs","cycle":"90"}""")
        )
    }

    @Test
    fun `非周期维护_缺周期返回null`() {
        assertNull(upkeepDueMillisOrNull("""{"boughtAt":"2026-11-14"}"""))
    }

    @Test
    fun `非周期维护_缺更换日期返回null`() {
        assertNull(upkeepDueMillisOrNull("""{"boughtAt":"","cycle":"30"}"""))
    }

    @Test
    fun `非周期维护_周期非正数返回null`() {
        assertNull(upkeepDueMillisOrNull("""{"boughtAt":"2026-11-14","cycle":"0"}"""))
        assertNull(upkeepDueMillisOrNull("""{"boughtAt":"2026-11-14","cycle":"-3"}"""))
    }

    @Test
    fun `损坏的fieldsData返回null`() {
        assertNull(upkeepDueMillisOrNull(""))
        assertNull(upkeepDueMillisOrNull("not json"))
    }

    // ───────── 看板投影：存量行的 dueDate 仍是旧值也要修正 ─────────

    @Test
    fun `存量行_到期日按周期算而不是dueDate`() {
        // 库里 dueDate 还存着 boughtAt（修此逻辑之前写入的行）
        val row = upkeepRow(
            dueDate = ms("2026-11-14"),
            fieldsData = """{"item":"牙刷","boughtAt":"2026-11-14","cycle":"30"}"""
        )
        assertEquals(ms("2026-12-14"), row.effectiveDueMillis(LocalDate.of(2026, 12, 4)))
    }

    @Test
    fun `更换后十天不算逾期_到周期当天才逾期`() {
        val row = upkeepRow(
            dueDate = ms("2026-11-14"),
            fieldsData = """{"item":"牙刷","boughtAt":"2026-11-14","cycle":"30"}"""
        )
        assertTrue(
            "换后 10 天不该进逾期区",
            listOf(row).overdueOn(LocalDate.of(2026, 12, 4)).isEmpty()
        )
        assertEquals(
            "周期末次日应判逾期",
            1,
            listOf(row).overdueOn(LocalDate.of(2026, 12, 15)).size
        )
    }

    @Test
    fun `非周期维护行仍按原dueDate`() {
        val row = upkeepRow(
            dueDate = ms("2026-11-14"),
            fieldsData = """{"item":"普通待办"}"""
        ).copy(category = BuiltinTemplates.PLAN_CATEGORY, icon = "checklist")
        assertEquals(ms("2026-11-14"), row.effectiveDueMillis(LocalDate.of(2026, 12, 4)))
    }
}
