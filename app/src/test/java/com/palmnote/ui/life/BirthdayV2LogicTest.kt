package com.palmnote.ui.life

import com.palmnote.data.worker.recordAdvanceDaysOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 生日模板 v2 的纯逻辑钉子：年龄副行（周岁 + 生肖 + 当天态）、卡片倒计时徽标、
 * 每条独立的提前提醒天数解析。
 */
class BirthdayV2LogicTest {

    // ───────── birthdayAgeLine ─────────

    @Test
    fun `年龄副行_将满与生肖`() {
        val line = birthdayAgeLine(
            birth = LocalDate.of(1995, 5, 20),
            today = LocalDate.of(2026, 3, 1),
            lunar = false
        )
        assertTrue("实际: $line", line.startsWith("将满 31 岁"))
        assertTrue("实际: $line", line.contains("属猪"))
    }

    @Test
    fun `年龄副行_当天满岁`() {
        val line = birthdayAgeLine(
            birth = LocalDate.of(1995, 5, 20),
            today = LocalDate.of(2026, 5, 20),
            lunar = false
        )
        assertTrue("实际: $line", line.startsWith("今天满 31 岁"))
        assertTrue("实际: $line", line.endsWith("🎂"))
    }

    @Test
    fun `年龄副行_农历生日按农历滚到下一次`() {
        val line = birthdayAgeLine(
            birth = LocalDate.of(2000, 2, 5),
            today = LocalDate.of(2026, 3, 1),
            lunar = true
        )
        // 农历滚动由 nextYearlyOccurrence 承担（YearlyRepeatTest 已盖）：2026 年正月初一
        // （=2026-02-17）已过 → 滚到 2027 年正月初一 → 周岁按公历出生年到 2027 年 = 27
        assertTrue("实际: $line", line.contains("27 岁"))
        assertTrue("实际: $line", line.contains("属龙"))
    }

    // ───────── birthdayZodiac ─────────

    @Test
    fun `生肖按农历年取_跨越农历年的日期`() {
        // 2020-01-20：公历 2020 年但农历仍属己亥猪年（庚子鼠从 2020-01-25 正月初一起）
        assertEquals("猪", birthdayZodiac(LocalDate.of(2020, 1, 20)))
        assertEquals("鼠", birthdayZodiac(LocalDate.of(2020, 2, 10)))
    }

    // ───────── yearlyCountdownDays ─────────

    private val config = """[{"key":"date","label":"日期","type":"DATE","sortOrder":1}]"""

    @Test
    fun `倒计时_未到期返回天数`() {
        // 只断言天数：文案由 UI 走 resources（life_yearly_today / life_yearly_in_days），
        // 逻辑层再断言中文会在英文语境下把「翻译」测成「回归」。
        val days = yearlyCountdownDays(
            config,
            """{"date":"1990-05-20"}""",
            today = LocalDate.of(2026, 3, 1)
        )
        assertEquals(80L, days)
    }

    @Test
    fun `倒计时_当天返回零`() {
        val days = yearlyCountdownDays(
            config,
            """{"date":"2026-03-01"}""",
            today = LocalDate.of(2026, 3, 1)
        )
        assertEquals(0L, days)
    }

    @Test
    fun `下次发生日期_与徽标同源`() {
        // 副行日期与徽标都由 yearlyNextDate 派生，不能各算各的
        assertEquals(
            LocalDate.of(2026, 5, 20),
            yearlyNextDate(config, """{"date":"1990-05-20"}""", LocalDate.of(2026, 3, 1))
        )
        assertEquals(
            LocalDate.of(2026, 3, 1),
            yearlyNextDate(config, """{"date":"2026-03-01"}""", LocalDate.of(2026, 3, 1))
        )
        assertNull(yearlyNextDate("[]", "{}", LocalDate.of(2026, 3, 1)))
    }

    @Test
    fun `倒计时_无日期字段返回null`() {
        assertNull(yearlyCountdownDays("""[]""", """{}""", LocalDate.of(2026, 3, 1)))
    }

    @Test
    fun `倒计时_字段值损坏返回null`() {
        assertNull(yearlyCountdownDays(config, "{\"date\":\"\"}", LocalDate.of(2026, 3, 1)))
    }

    // ───────── recordAdvanceDaysOf ─────────

    private fun objOf(vararg pairs: Pair<String, String>): JsonObject =
        buildJsonObject { pairs.forEach { (k, v) -> put(k, JsonPrimitive(v)) } }

    @Test
    fun `提前量_字段优先于全局`() {
        assertEquals(7, recordAdvanceDaysOf(objOf("advanceDays" to "7"), global = 3))
    }

    @Test
    fun `提前量_空或非法回退全局`() {
        assertEquals(3, recordAdvanceDaysOf(objOf(), global = 3))
        assertEquals(3, recordAdvanceDaysOf(objOf("advanceDays" to "abc"), global = 3))
        assertEquals(3, recordAdvanceDaysOf(objOf("advanceDays" to "-1"), global = 3))
    }

    @Test
    fun `提前量_数字型原始值同样可读`() {
        // NumberPillRow 落库存字符串；防御性兼容数字型 primitive（content 均为 "7"）
        assertEquals(7, recordAdvanceDaysOf(buildJsonObject { put("advanceDays", JsonPrimitive(7)) }, global = 3))
    }

    @Test
    fun `提前量_零表示仅当天提醒`() {
        assertEquals(0, recordAdvanceDaysOf(objOf("advanceDays" to "0"), global = 3))
    }

    // ───────── Json 辅助自检 ─────────

    @Test
    fun `json解析口径与worker一致`() {
        val obj = Json.decodeFromString<JsonObject>("""{"advanceDays":"5"}""")
        assertEquals("5", (obj["advanceDays"] as? JsonPrimitive)?.content)
    }

    // ───────── personTitledRecordName（人名即标题） ─────────

    @Test
    fun `标题_生日人名加模板名`() {
        assertEquals("妈妈生日", personTitledRecordName("cake", "妈妈", "生日"))
        assertEquals("老周生日", personTitledRecordName("cake", " 老周 ", "生日"))
    }

    @Test
    fun `标题_纪念日同人名口径`() {
        assertEquals("小雨纪念日", personTitledRecordName("celebration", "小雨", "纪念日"))
    }

    @Test
    fun `标题_人名空或模板不符返回null走既有派生链`() {
        assertNull(personTitledRecordName("cake", "", "生日"))
        assertNull(personTitledRecordName("cake", "   ", "生日"))
        assertNull(personTitledRecordName("cake", null, "生日"))
        // 其他模板的 PERSON 字段（如旅行同行人）不当标题
        assertNull(personTitledRecordName("travel", "老王", "旅行"))
    }
}
