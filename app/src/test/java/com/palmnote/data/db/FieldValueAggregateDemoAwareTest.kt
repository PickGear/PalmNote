package com.palmnote.data.db

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.db.dao.LIFE_DEMO_META
import com.palmnote.data.db.entity.FieldValue
import com.palmnote.data.db.entity.LifeItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [FieldValueDao.numAggregateDemoAware] 的三条口径（统计页「字段统计」的唯一数据闸门）：
 * - demo 互斥：开演示只聚演示行（meta = LIFE_DEMO_META），关演示只聚用户行；
 * - ARCHIVED 不计入（与统计页 dailyCounts 对齐）；
 * - 模板限定：同 key 字段跨模板不串数。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class FieldValueAggregateDemoAwareTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertItem(templateId: Long, meta: String?, status: String = "ACTIVE"): Long =
        db.lifeItemDao().insertItem(
            LifeItem(templateId = templateId, title = "t", meta = meta, status = status)
        )

    private suspend fun insertNum(itemId: Long, key: String, num: Double) {
        db.fieldValueDao().insertAll(
            listOf(FieldValue(itemId = itemId, fieldKey = key, type = "NUMBER", num = num))
        )
    }

    private fun aggregate(templateId: Long, includeDemo: Boolean) = runBlocking {
        db.fieldValueDao()
            .numAggregateDemoAware(templateId, "km", includeDemo, LIFE_DEMO_META)
            .first()
    }

    @Test
    fun userModeAggregatesUserRowsOnly() = runBlocking {
        // 用户行 10 + 30；演示行 100、归档行 999、别的模板 7 都不许进来
        val u1 = insertItem(templateId = 1, meta = null)
        val u2 = insertItem(templateId = 1, meta = null)
        val demo = insertItem(templateId = 1, meta = LIFE_DEMO_META)
        val archived = insertItem(templateId = 1, meta = null, status = "ARCHIVED")
        val other = insertItem(templateId = 2, meta = null)
        insertNum(u1, "km", 10.0)
        insertNum(u2, "km", 30.0)
        insertNum(demo, "km", 100.0)
        insertNum(archived, "km", 999.0)
        insertNum(other, "km", 7.0)

        val agg = aggregate(templateId = 1, includeDemo = false)
        assertEquals(2, agg?.cnt)
        assertEquals(40.0, agg?.total!!, 0.0)
        assertEquals(20.0, agg?.avg!!, 0.0)
    }

    @Test
    fun demoModeAggregatesDemoRowsOnly() = runBlocking {
        val user = insertItem(templateId = 1, meta = null)
        val demo = insertItem(templateId = 1, meta = LIFE_DEMO_META)
        insertNum(user, "km", 10.0)
        insertNum(demo, "km", 100.0)

        val agg = aggregate(templateId = 1, includeDemo = true)
        assertEquals(1, agg?.cnt)
        assertEquals(100.0, agg?.total!!, 0.0)
    }

    @Test
    fun noDataYieldsZeroCountWithNullAggregates() = runBlocking {
        insertItem(templateId = 1, meta = null)
        val agg = aggregate(templateId = 1, includeDemo = false)
        assertEquals(0, agg?.cnt)
        assertNull(agg?.total)
        assertNull(agg?.avg)
    }
}
