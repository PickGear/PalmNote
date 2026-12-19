package com.palmnote.ui.dashboard

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.palmnote.data.db.entity.Budget
import com.palmnote.domain.model.BudgetPeriod
import com.palmnote.domain.model.BudgetProgress
import com.palmnote.ui.theme.PalmNoteTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 预算预警卡四行重做的视觉核对 dump（打磨期参考，非行为断言；产物进 build/reports/ 不入库）。
 * 浅/深两主题 ×（达阈值 / 超支 / 隐私）。配方同 FabSheetVisualDumpTest。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "zh-w393dp-h852dp-xxhdpi")
class BudgetAlertCardVisualDumpTest {

    private companion object {
        const val DAY = 24L * 60 * 60 * 1000
    }

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    // 窗口以「今天」为基准推算（已过 20 天、还剩 10 天）：卡片上要显示「剩 N 天」，基准固定的话永远算出 0 天。
    private fun state(
        spentCents: Long,
        previousSpent: Long? = 402_180L,
        totalBudget: Long = 300_000L,
        period: BudgetPeriod = BudgetPeriod.MONTH
    ) = DashboardState(
        budgetStatus = BudgetProgress(
            budget = Budget(period = period.name, totalBudget = totalBudget),
            spent = spentCents,
            windowStart = System.currentTimeMillis() - 20 * DAY,
            windowEnd = System.currentTimeMillis() + 10 * DAY,
            // 上期同期 ¥4,021.80：与本期 ¥2,607.00 差 ¥1,414.80 / 35.2%，和设计稿同一组数
            previousSpent = previousSpent
        ),
        budgetReminderEnabled = true
    )

    private fun dump(
        name: String,
        amountsHidden: Boolean = false,
        over: Boolean = false,
        forceDark: Boolean? = null,
        /** 覆盖支出额，用来出「长金额触发字号降档」的帧。 */
        spentOverride: Long? = null,
        /** 覆盖上期同期支出：null = 上期同期没有记账记录，第三行应显示「较上月同期 —」。 */
        previousSpent: Long? = 402_180L,
        /** 第三行显示环比（true）还是剩余 / 超出（false，默认）。 */
        showTrend: Boolean = false,
        /** 覆盖总额度，用来出「剩余金额比支出更长」的帧。 */
        totalBudget: Long = 300_000L,
        /** 换周期出帧：环比前缀跟着它走（较上周 / 较上月 / 较去年）。 */
        period: BudgetPeriod = BudgetPeriod.MONTH
    ) {
        compose.setContent {
            // forceDark 模拟「应用设置里强制浅/深」，与系统 night 开关不一致的场景
            PalmNoteTheme(darkTheme = forceDark ?: isSystemInDarkTheme()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    // 与首页一致留出 16dp 页边距：卡片实际宽度 361dp，
                    // 满宽渲染会看不出真实宽度下的挤压与省略。
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        BudgetAlertCard(
                            state = state(
                                spentCents = spentOverride ?: if (over) 2_260_700L else 260_700L,
                                previousSpent = previousSpent,
                                totalBudget = totalBudget,
                                period = period
                            ),
                            amountsHidden = amountsHidden,
                            showTrend = showTrend
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        val view: View = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/budget-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    @Test
    fun `阈值_浅色`() = dump("threshold-light")

    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `阈值_深色`() = dump("threshold-dark")

    @Test
    fun `超支_浅色`() = dump("over-light", over = true)

    @Test
    fun `隐私_浅色`() = dump("hidden-light", amountsHidden = true)

    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `超支_深色`() = dump("over-dark", over = true)

    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `隐私_深色`() = dump("hidden-dark", amountsHidden = true)

    // 英文文案更长（Spent / Left / Manage），历史上出现过标签被截断的回归，留帧盯住
    @Test
    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    fun `阈值_英文`() = dump("threshold-en")

    // 极端额度：预算九位数、支出一块钱，剩余 15 个字符 —— 验 autoSize 降到几档、有没有省略号
    @Test
    fun `超长剩余_浅色`() = dump("huge-remain-light", spentOverride = 100L, totalBudget = 99_999_999_900L)

    // 设置开启「较上期」：第三行换环比，剩余不再显示
    @Test
    fun `环比模式_浅色`() = dump("trend-light", showTrend = true)

    // 环比前缀跟着预算周期走：周预算写「较上周同期」，不能一律写「较上月同期」
    @Test
    fun `环比模式_周预算_浅色`() = dump("trend-week-light", showTrend = true, period = BudgetPeriod.WEEK)

    // 1.5× 字体：环比行靠「下限按实际高度定」缩字号才放得进支出列，这一帧盯住它是否完整、缩到多小
    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-xxhdpi", fontScale = 1.5f)
    fun `环比模式_大字体_浅色`() = dump("trend-light-15x", showTrend = true)

    // 英文同样按周期写（vs last month），大字体下与中文同一套下限
    @Test
    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi", fontScale = 1.5f)
    fun `环比模式_英文_大字体`() = dump("trend-en-15x", showTrend = true)

    // 1.5× 字体的默认态：环心两行字的字号按实际高度封顶，这一帧盯住「87% / 已使用」是否都留在环内
    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-xxhdpi", fontScale = 1.5f)
    fun `阈值_大字体_浅色`() = dump("threshold-light-15x")

    // 开启环比但上期无记录：显示「较上月 —」，而不是静默换回剩余
    @Test
    fun `环比无数据_浅色`() = dump("trend-empty-light", showTrend = true, previousSpent = null)

    // 上月无记账：环比算不出来，第三行必须回退「剩余 ¥393.00」——真机上一度整行空白
    @Test
    fun `上月无记录_浅色`() = dump("no-prev-light", previousSpent = null)

    // 深色卡面上深绿会糊掉，这一帧确认「剩余」改走 DarkSuccess 亮绿
    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `上月无记录_深色`() = dump("no-prev-dark", previousSpent = null)

    // 长金额：¥123,456.78 / -¥120,456.78，中英文各一帧，看 autoSize 降到几档、有没有截断
    @Test
    fun `超长金额_浅色`() = dump("long-light", spentOverride = 12_345_678L)

    @Test
    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    fun `超长金额_英文`() = dump("long-en", spentOverride = 12_345_678L)

    // 系统与设置不一致的两帧：轨道透明度必须跟**实际主题**走，不能跟系统 night 开关走。
    // 这两帧就是证明：系统深色 + 强制浅色时轨道应保持浅色档（不偏重）；
    // 系统浅色 + 强制深色时轨道应提到深色档（不消失）。
    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `系统深色_应用强制浅色`() = dump("force-light-on-dark-system", forceDark = false)

    @Test
    fun `系统浅色_应用强制深色`() = dump("force-dark-on-light-system", forceDark = true)
}
