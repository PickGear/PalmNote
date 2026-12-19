package com.palmnote.ui.life

import com.palmnote.data.db.dao.FieldNumAggregate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [buildFieldStats] 纯函数口径（统计页「字段统计」的展示模型）：
 * - 无数据（cnt 0 / 聚合 null / 主读数 null）整行丢弃 —— 区块级「无数据自动隐藏」；
 * - 源顺序即展示顺序（模板 sortOrder → 字段 sortOrder 由调用方保证）；
 * - 可累加取 total、率值取 avg；CURRENCY 打货币标。
 */
class LifeStatsFieldStatsTest {

    private fun def(
        key: String,
        sumPrimary: Boolean,
        currency: Boolean = false,
        name: String = "模板"
    ) = NumericFieldDef(
        templateId = 1L,
        templateName = name,
        key = key,
        label = key,
        sumPrimary = sumPrimary,
        currency = currency
    )

    @Test
    fun emptyRowsAreDropped() {
        val out = buildFieldStats(
            listOf(
                def("km", sumPrimary = true) to FieldNumAggregate(total = null, avg = null, cnt = 0),
                def("rating", sumPrimary = false) to null
            )
        )
        assertTrue(out.isEmpty())
    }

    @Test
    fun sumPrimaryUsesTotalAndKeepsAvg() {
        val out = buildFieldStats(
            listOf(def("km", sumPrimary = true) to FieldNumAggregate(total = 42.5, avg = 3.5, cnt = 12))
        )
        assertEquals(1, out.size)
        with(out[0]) {
            assertTrue(sumPrimary)
            assertEquals(42.5, primary, 0.0)
            assertEquals(3.5, avg!!, 0.0)
            assertEquals(12, count)
            assertFalse(currency)
        }
    }

    @Test
    fun avgPrimaryUsesAvgAndCurrencyFlagCarries() {
        val out = buildFieldStats(
            listOf(
                def("rating", sumPrimary = false) to FieldNumAggregate(total = 99.0, avg = 4.5, cnt = 22),
                def("saved", sumPrimary = true, currency = true) to FieldNumAggregate(total = 5000.0, avg = 500.0, cnt = 10)
            )
        )
        assertEquals(2, out.size)
        assertEquals(4.5, out[0].primary, 0.0)
        assertTrue(out[0].avg!! == 4.5)
        assertTrue(out[1].currency)
        assertEquals(5000.0, out[1].primary, 0.0)
    }

    @Test
    fun sourceOrderIsDisplayOrder() {
        val pairs = listOf("b", "a").map { k ->
            def(k, sumPrimary = true) to FieldNumAggregate(total = 1.0, avg = 1.0, cnt = 1)
        }
        assertEquals(listOf("b", "a"), buildFieldStats(pairs).map { it.fieldLabel })
    }
}
