package com.palmnote.data.worker

import android.app.Application
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.app.R
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.entity.LifeItem
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.model.ReminderSpec
import com.palmnote.domain.repository.LifeItemRepository
import com.palmnote.domain.repository.LifeTemplateRepository
import com.palmnote.ui.notification.NotificationHelper
import io.mockk.CapturingSlot
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/**
 * 物品维护周期提醒（UPKEEP）的**触发与去重**核对：跑真实 `doWork()`，数据源换 mock。
 *
 * 钉住的行为：
 * - **表单 ISO 日期能触发**：DatePillRow 写的是 `LocalDate.toString()`，worker 取数口曾只认
 *   毫秒——那会让表单建的条目（含倒计时/生日/纪念日四个同口 kind）全部静默不提醒，这里用 ISO 钉住；
 * - **同一周期只提醒一次**（回写 lastUpkeepRemind，二跑静默；换新后 due 前移自然重新武装）；
 * - 到期当天与过期后都提醒，记录级 `reminder=false` 关得掉。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "zh")
class LifeDailyCheckWorkerUpkeepTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() = unmockkAll()

    /** 表单形态：DatePillRow 落库 ISO 字符串。 */
    private fun isoFromToday(days: Long): String = LocalDate.now().plusDays(days).toString()

    private fun upkeepItem(
        boughtIso: String,
        cycleDays: Long = 90,
        reminder: Boolean? = null,
        lastUpkeepRemind: String? = null,
        id: Long = 1L
    ): LifeItem {
        val obj = buildString {
            append("{\"boughtAt\":\"").append(boughtIso).append("\",\"cycle\":\"").append(cycleDays).append("\"")
            if (reminder != null) append(",\"reminder\":").append(reminder)
            if (lastUpkeepRemind != null) append(",\"lastUpkeepRemind\":\"").append(lastUpkeepRemind).append("\"")
            append("}")
        }
        return LifeItem(id = id, templateId = 1L, title = "净水器滤芯", fieldsData = obj)
    }

    /** [updateSlot] 非空时捕获 updateFieldsData 的写入（去重标记回写断言用）。 */
    private fun buildWorker(items: List<LifeItem>, updateSlot: CapturingSlot<String>? = null): LifeDailyCheckWorker {
        val pm = mockk<PreferencesManager>(relaxed = true) {
            every { dailyReminderEnabled } returns flowOf(false)
            every { billReminderEnabled } returns flowOf(false)
            every { assetExpiryReminderEnabled } returns flowOf(false)
            every { reminderAdvanceDays } returns flowOf(3)
        }
        val itemRepo = mockk<LifeItemRepository>(relaxed = true) {
            coEvery { countItemsCreatedBetween(any(), any()) } returns 0
        }
        every { itemRepo.getActiveItemsByTemplate(any(), any()) } returns flowOf(items)
        if (updateSlot != null) {
            val s = updateSlot
            coEvery { itemRepo.updateFieldsData(any(), capture(s)) } just Runs
        }
        val spec = ReminderSpec(ReminderSpec.Kind.UPKEEP, dateKey = "boughtAt")
        val template = LifeTemplate(
            id = 1L,
            name = "物品维护",
            category = "计划",
            icon = "build",
            color = "#0891B2",
            description = "",
            fieldsConfig = "[]",
            layoutType = "card",
            availableLayouts = """["card","list"]""",
            statusFlowConfig = "{}",
            linkConfig = "{}",
            reminderConfig = spec.toJson()
        )
        val templateRepo = mockk<LifeTemplateRepository>(relaxed = true) {
            every { getAllVisibleTemplates() } returns flowOf(listOf(template))
        }
        return LifeDailyCheckWorker(
            context = context,
            params = mockk(relaxed = true),
            templateRepo = templateRepo,
            itemRepo = itemRepo,
            focusRepo = mockk(relaxed = true),
            reportRepo = mockk(relaxed = true),
            billRepo = mockk(relaxed = true),
            assetRepo = mockk(relaxed = true),
            pm = pm
        )
    }

    private fun stubNotifications() {
        mockkObject(NotificationHelper)
        every { NotificationHelper.show(any(), any(), any(), any(), any(), any(), any()) } just Runs
    }

    private fun verifyNoNotification() =
        verify(exactly = 0) { NotificationHelper.show(any(), any(), any(), any(), any(), any(), any()) }

    /** 捕获维护提醒的正文（跑一次 doWork）。 */
    private suspend fun runAndCaptureMessage(items: List<LifeItem>): String {
        stubNotifications()
        val message = slot<String>()
        every { NotificationHelper.show(any(), any(), any(), capture(message), any(), any(), any()) } just Runs
        buildWorker(items).doWork()
        verify(exactly = 1) {
            NotificationHelper.show(any(), any(), any(), capture(message), any(), any(), any())
        }
        return message.captured
    }

    private fun dueTodayMs(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `表单 ISO 日期到期当天提醒并回写去重标记`() = runBlocking {
        stubNotifications()
        val written = slot<String>()
        buildWorker(listOf(upkeepItem(boughtIso = isoFromToday(-90))), updateSlot = written).doWork()
        assertTrue(written.isCaptured)
        // 回写的 lastUpkeepRemind = 到期日毫秒（due = bought + 90 天 = 今天）
        val obj = written.captured
        assertTrue(obj.contains("lastUpkeepRemind"))
        verify {
            NotificationHelper.show(
                any(),
                any(),
                any(),
                match { it.contains("今天") },
                any(), any(), any()
            )
        }
    }

    @Test
    fun `同周期第二次运行不再提醒`() = runBlocking {
        stubNotifications()
        val reminded = upkeepItem(boughtIso = isoFromToday(-90), lastUpkeepRemind = dueTodayMs().toString())
        buildWorker(listOf(reminded)).doWork()
        verifyNoNotification()
    }

    @Test
    fun `过期后仍提醒并带天数`() = runBlocking {
        val message = runAndCaptureMessage(listOf(upkeepItem(boughtIso = isoFromToday(-95))))
        assertTrue(message.contains("已过 5 天"))
    }

    @Test
    fun `未到期不提醒`() = runBlocking {
        stubNotifications()
        buildWorker(listOf(upkeepItem(boughtIso = isoFromToday(-10)))).doWork()
        verifyNoNotification()
    }

    @Test
    fun `记录级提醒开关关得掉`() = runBlocking {
        stubNotifications()
        buildWorker(listOf(upkeepItem(boughtIso = isoFromToday(-95), reminder = false))).doWork()
        verifyNoNotification()
    }

    @Test
    fun `毫秒日期仍兼容`() = runBlocking {
        val millis90DaysAgo = dueTodayMs() - 90L * 24 * 3_600_000
        val message = runAndCaptureMessage(listOf(upkeepItem(boughtIso = millis90DaysAgo.toString())))
        assertTrue(message.isNotEmpty())
    }
}
