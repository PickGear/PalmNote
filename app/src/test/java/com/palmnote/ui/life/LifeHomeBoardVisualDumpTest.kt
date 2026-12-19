package com.palmnote.ui.life

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.palmnote.data.db.dao.LifeItemDao
import com.palmnote.domain.util.BuiltinTemplates
import com.palmnote.ui.theme.PalmNoteTheme
import java.io.File
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 生活首屏 V27b 的**视觉核对 dump**（打磨期参考，非行为断言；产物进 build/reports/ 不入库）。
 * 浅/深两主题 ×（首屏整版 / 日期弹层内容）。ModalBottomSheet 是独立窗口，decorView 画不到
 * → 弹层帧直渲 [LifeMonthPopup] 内容层。
 * 数据覆盖：安排 6 条（含已完成 / 带 / 不带时刻，首屏露 3 条）、逾期 2 条、
 * 日历事件分布；基准日 = 运行当天。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "zh-w393dp-h852dp-xxhdpi")
class LifeHomeBoardVisualDumpTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val today: LocalDate = LocalDate.now()
    private val plan = BuiltinTemplates.PLAN_CATEGORY
    private val time = BuiltinTemplates.TIME_CATEGORY
    private val record = BuiltinTemplates.RECORD_CATEGORY

    private fun row(
        id: Long,
        title: String,
        status: String = "ACTIVE",
        dueTime: Int? = null,
        category: String = plan,
        templateName: String = "待办",
        icon: String = "checklist",
        color: String = "#5C6BC0",
        updatedMinAgo: Long = 0
    ) = LifeItemDao.LifeBoardItemRow(
        itemId = id,
        title = title,
        status = status,
        fieldsData = "{}",
        createdAt = 0,
        updatedAt = System.currentTimeMillis() - updatedMinAgo * 60_000,
        dueDate = null,
        dueTime = dueTime,
        isDemo = true,
        templateId = id,
        templateName = templateName,
        icon = icon,
        color = color,
        category = category,
        fieldsConfig = "[]",
        isSpecial = false,
        repeatYearly = false
    )

    /** 6 条：纯时间序下前 5 条露出（第 4 条带 08:30 → 时间列占位），第 6 条折进「还有 N 条」。 */
    private val scheduled = listOf(
        row(1, "晨间拉伸", category = record, templateName = "习惯打卡", icon = "calendar_month"),
        row(2, "读《设计心理学》30 页", status = "COMPLETED", updatedMinAgo = 90),
        row(3, "写周报", dueTime = 8 * 60 + 30),
        row(4, "整理书桌", category = record, templateName = "日常记录", icon = "book", updatedMinAgo = 240),
        row(5, "给妈妈打电话", category = time, templateName = "纪念日", icon = "celebration", status = "COMPLETED", updatedMinAgo = 30),
        row(6, "晚饭后散步 30 分钟", dueTime = 19 * 60)
    )

    private val overdue = listOf(
        row(101, "缴物业费", category = time, templateName = "倒计时", icon = "timer_off"),
        row(102, "归还图书馆的书")
    )

    /** 年度重复事件：让「生活事件」卡出现在 dump 里，核对下方日期副行的位置。
     *  两条起步：中间的淡粉分隔线只有在 ≥2 条时才画得出来，要能目视核「线是否居中在两条之间」。 */
    private val yearlyEvents = listOf(
        row(201, "老周生日", templateName = "生日", icon = "cake", color = "#E91E63").copy(
            repeatYearly = true,
            fieldsConfig = """[{"key":"date","label":"日期","type":"DATE","sortOrder":1}]""",
            fieldsData = """{"date":"1990-12-20"}"""
        ),
        row(202, "妈妈生日", templateName = "生日", icon = "cake", color = "#E91E63").copy(
            repeatYearly = true,
            fieldsConfig = """[{"key":"date","label":"日期","type":"DATE","sortOrder":1}]""",
            fieldsData = """{"date":"1966-12-21"}"""
        )
    )

    private val boardRows: List<LifeItemDao.LifeBoardItemRow> = scheduled + overdue + yearlyEvents

    private val dayMap = mapOf(
        today to LifeCalendarViewModel.DayCalInfo(3, setOf(plan, time, record)),
        today.minusDays(1) to LifeCalendarViewModel.DayCalInfo(1, setOf(plan)),
        today.plusDays(2) to LifeCalendarViewModel.DayCalInfo(1, setOf(time)),
        today.plusDays(5) to LifeCalendarViewModel.DayCalInfo(2, setOf(plan, record))
    )

    @Composable
    private fun HomeContent(rows: List<LifeItemDao.LifeBoardItemRow> = boardRows) {
        LifeHomeContent(
            innerPadding = PaddingValues(0.dp),
            selectedDate = today,
            onSelectDate = {},
            dayMap = dayMap,
            scheduledItems = scheduled,
            boardRows = rows,
            overdueItems = overdue,
            onOpenCalendar = {},
            onOpenDetail = {},
            onSetItemStatus = { _, _ -> },
            onOpenFullList = { _, _ -> },
            onOpenCategory = {}
        )
    }

    @Composable
    private fun MonthPopupContent() {
        LifeMonthPopup(
            selectedDate = today,
            dayMap = dayMap,
            onDismiss = {},
            onConfirm = {},
            modifier = Modifier.fillMaxSize()
        )
    }

    private fun dump(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            PalmNoteTheme {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    content()
                }
            }
        }
        compose.waitForIdle()
        val view: View = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/lifehome-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    @Test
    fun `首屏_浅色`() = dump("light-home") { HomeContent() }

    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `首屏_深色`() = dump("dark-home") { HomeContent() }

    @Test
    fun `月历_浅色`() = dump("light-cal") { MonthPopupContent() }

    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `月历_深色`() = dump("dark-cal") { MonthPopupContent() }

    /**
     * 三分类计数**三位数**压测：块内留给「名称 + 数字」的宽度约 56dp，
     * 只要有一个分类到 100+ 就得保证中文两字不被挤成「…」。
     * 只有两位数的日常夹具测不到这条边界，故单列一帧。
     */
    @Test
    fun `分类计数三位数`() {
        val many = List(120) { row(1_000L + it, "压测条目 $it") } +
            List(7) { row(2_000L + it, "压测记录 $it", category = record, templateName = "日常记录", icon = "book") }
        dump("counts3") { HomeContent(rows = many) }
    }
}
