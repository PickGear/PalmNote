package com.palmnote.ui.dashboard

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextLayoutResult
import com.palmnote.data.db.entity.Budget
import com.palmnote.domain.model.BudgetPeriod
import com.palmnote.domain.model.BudgetProgress
import com.palmnote.domain.model.BudgetScope
import com.palmnote.ui.theme.PalmNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * 预算预警卡四态（超支 / 达阈值 / 隐私超支 / 隐私充足）的渲染钉。
 *
 * 按设计稿重做为两行卡（标题行：图标块 + 标题 + 剩余天数 + 管理入口；其下「已支出 / 预算」
 * 两列 + 已用比例环）。这里钉住三条卡面契约：
 * 1. **四态卡高完全一致**（含隐私态与超长标签态）——行数与行框固定，不随状态跳变；
 * 2. 隐私态不漏金额、预算、剩余与百分比（金额、进度条、环心都换成遮罩灰块，已用弧也不画）；
 * 3. 数据态已用 / 预算 / 剩余三组数字齐全，格式走 CurrencyUtils 的千分位口径。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// qualifiers=zh：断言的是资源文案（管理 / 已支出 / 剩余），默认 en-US 会解析到 values-en
// qualifiers 带真机尺寸：5 张卡同列总高约 735dp，默认 320×470 窗口会裁掉后两张，
// 导致 onGloballyPositioned 读到 29px / 0px 的假高度（与卡面契约无关）
@Config(sdk = [30], application = Application::class, qualifiers = "zh-w393dp-h852dp-xxhdpi")
class BudgetAlertCardRenderTest {

    private companion object {
        /** 固定基准时刻（2023-11-14T22:13:20Z）：「剩 N 天」由它和窗口决定，钉死后每次运行的帧才一样。 */
        const val NOW = 1_700_000_000_000L
        const val DAY = 24L * 60 * 60 * 1000
    }

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** 月预算的进度：额度 ¥3,000；[spentCents] 分。长标签态走 BOOK 维度挂一个超长账本名。 */
    private fun progress(spentCents: Long, longBookName: String? = null): BudgetProgress {
        val budget = if (longBookName == null) {
            Budget(totalBudget = 300_000L)
        } else {
            Budget(scope = BudgetScope.BOOK.name, bookId = 1L, totalBudget = 300_000L)
        }
        // previousSpent 带上：环比行会撑高支出列（16+36+14 → 69dp），四态都带才比得准
        return BudgetProgress(
            budget,
            spentCents,
            windowStart = NOW - 20 * DAY,
            windowEnd = NOW + 10 * DAY,
            previousSpent = 402_180L
        )
    }

    private fun cardState(
        progress: BudgetProgress,
        bookNames: Map<Long, String> = emptyMap()
    ): DashboardState = DashboardState(
        budgetStatus = progress,
        bookNames = bookNames,
        budgetReminderEnabled = true
    )

    @Test
    fun `四种状态与长标签卡高完全一致`() {
        // 超支：¥22,607 / ¥3,000；达阈值：87%；两种隐私态；长标签态必触发省略。
        val cases = listOf(
            "over" to (cardState(progress(2_260_700L)) to false),
            "threshold" to (cardState(progress(261_000L)) to false),
            "hiddenOver" to (cardState(progress(2_260_700L)) to true),
            "hiddenNormal" to (cardState(progress(261_000L)) to true),
            "longLabel" to (
                cardState(
                    progress(2_100_000L, longBookName = "一个特别特别特别长的账本名称用来撑爆标签行"),
                    bookNames = mapOf(1L to "一个特别特别特别长的账本名称用来撑爆标签行")
                ) to false
            )
        )
        // onGloballyPositioned 在重组/测量中会多次回调，且中间态可能只有末行胶囊的 29px。
        // 收集每次观测取最大值才是稳定卡高（覆盖式赋值会把中间态当终值）。
        val observed = cases.associate { it.first to mutableListOf<Int>() }
        compose.setContent {
            PalmNoteTheme {
                // 首页列表带 16dp 页边距（DashboardScreen 的 contentPadding），卡片实际宽度
                // 是 393-32 = 361dp。画布同样留出，否则满宽渲染会把横向拥挤掩盖掉。
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    cases.forEach { (key, pair) ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { observed.getValue(key).add(it.size.height) }
                        ) {
                            BudgetAlertCard(state = pair.first, amountsHidden = pair.second)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.waitUntil { observed.values.all { it.isNotEmpty() } }

        val heights = observed.mapValues { (_, samples) -> samples.maxOrNull() ?: 0 }
        val base = heights.getValue("over")
        listOf("threshold", "hiddenOver", "hiddenNormal", "longLabel").forEach { key ->
            // 允许 1px（@3x 约 0.33dp）的差：末行两列的行框是 sp，隐私态那块是 dp 占位，
            // 两者在亚像素取整上会差 1px。这是取整抖动，不是布局契约破坏——
            // 真正的问题（如漏了行框下限）会差 16dp 以上，2px 容差照样抓得到。
            val h = heights.getValue(key)
            assertTrue("「$key」卡高 ${h}px 与超支态 ${base}px 相差超过 1px", abs(base - h) <= 1)
        }
        assertTrue("卡高应非零", base > 0)
    }

    @Test
    fun `数据态三组数字齐全且格式带千分位`() {
        compose.setContent {
            PalmNoteTheme {
                BudgetAlertCard(state = cardState(progress(261_000L)))
            }
        }
        compose.waitForIdle()

        // 两栏：本月支出 ¥2,610.00 ｜ 本月预算 ¥3,000.00（剩余已从卡面移除，可由两数倒推）
        compose.onNodeWithText("已支出").assertExists()
        compose.onNodeWithText("¥2,610.00").assertExists()
        compose.onNodeWithText("预算").assertExists()
        compose.onNodeWithText("¥3,000.00").assertExists()
        compose.onNodeWithText("管理").assertExists()
        // 第三行默认给「剩余」（¥3,000.00 − ¥2,610.00），环比要用户开启才显示
        compose.onNodeWithText("剩余 ¥390.00").assertExists()
        // 比例写在环心，与弧长同口径
        compose.onNodeWithText("87%").assertExists()
        // 环心只有裸数字，读屏念「87%」听不出是什么比例——语义里必须带「已用」
        compose.onNodeWithContentDescription("已用 87%").assertExists()
    }

    /**
     * 默认模式（剩余 / 超出）下，上期没有支出记录也必须显示「剩余」，**不能空着**。
     *
     * 这是 2026-11-28 真机反馈的回归钉：「已支出」下方整行空白，看起来像卡坏了。
     * 剩余额任何一期都算得出（limit − spent），所以默认模式不受上期数据影响。
     *
     * 两种空态都要覆盖：null（没查上期 / 上期未开始记账）与 0（上期有行但支出为 0）。
     */
    @Test
    fun `默认模式上月无支出时第三行仍显示剩余`() {
        // 两种空态并列渲染：null（没查上期 / 上期未开始记账）与 0（上期有行但支出为 0）
        val cards = listOf<Long?>(null, 0L).map { prev ->
            BudgetProgress(
                budget = Budget(totalBudget = 300_000L),
                spent = 261_000L,
                windowStart = NOW - 20 * DAY,
                windowEnd = NOW + 10 * DAY,
                previousSpent = prev
            )
        }
        compose.setContent {
            PalmNoteTheme {
                Column {
                    cards.forEach { BudgetAlertCard(state = cardState(it)) }
                }
            }
        }
        compose.waitForIdle()

        // 剩余 ¥3,000.00 − ¥2,610.00 = ¥390.00，两张卡各一行
        assertEquals(
            "上月无记录时第三行必须是「剩余」，不能空着",
            2,
            compose.onAllNodesWithText("剩余 ¥390.00").fetchSemanticsNodes().size
        )
        // 无数据就是无数据：环比一个都不该出现
        assertEquals(
            0,
            compose.onAllNodesWithText("较上月", substring = true).fetchSemanticsNodes().size
        )
    }

    /**
     * 剩余金额可能比支出更长：预算九位数、支出一块钱时，剩余 15 个字符。
     *
     * 这一行没接 autoSize 时会被省略号吃掉尾数——`剩余 ¥999,999,998…` 读不出还剩多少，
     * 比不显示更糟。断言走 hasVisualOverflow，与主金额同一条标准。
     */
    @Test
    fun `超长剩余金额不截断`() {
        val p = BudgetProgress(
            budget = Budget(totalBudget = 99_999_999_900L),
            spent = 100L,
            windowStart = NOW - 20 * DAY,
            windowEnd = NOW + 10 * DAY
        )
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(p)) }
        }
        compose.waitForIdle()
        assertNoOverflow("¥999,999,998.00")
    }

    /**
     * 开了环比但上月没记账：显示「较上月 —」，**不能静默换回剩余**。
     *
     * 静默回退会让用户以为开关没生效（真机上就发生过：选了「较上月」看不出变化）。
     * 明确写出来，用户才知道是「没有可比数据」而不是「功能坏了」。
     */
    @Test
    fun `开启环比但上月无记录时显示占位`() {
        val p = BudgetProgress(
            budget = Budget(totalBudget = 300_000L),
            spent = 261_000L,
            windowStart = NOW - 20 * DAY,
            windowEnd = NOW + 10 * DAY,
            previousSpent = null
        )
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(p), showTrend = true) }
        }
        compose.waitForIdle()

        compose.onNodeWithText("较上月同期 —").assertExists()
        // 不再退回「剩余」：两个读数不能都占着这一行
        assertEquals(
            0,
            compose.onAllNodesWithText("剩余", substring = true).fetchSemanticsNodes().size
        )
    }

    /**
     * 第三行内容由设置决定：默认「剩余 / 超出」，开启后「较上月」。
     *
     * 两种情况用同一组数据（上月 ¥4,021.80 → 本期 ¥2,610.00），
     * 断言互斥——开启环比时剩余必须消失，否则两种读数会同时占着那一行。
     */
    @Test
    fun `第三行按设置切换环比与剩余`() {
        compose.setContent {
            PalmNoteTheme {
                Column {
                    BudgetAlertCard(state = cardState(progress(261_000L)), showTrend = true)
                    BudgetAlertCard(state = cardState(progress(261_000L)), showTrend = false)
                }
            }
        }
        compose.waitForIdle()

        // 环比一例
        compose.onNodeWithText("较上月", substring = true).assertExists()
        // 剩余一例（只有 showTrend=false 那张画出剩余）
        assertEquals(
            1,
            compose.onAllNodesWithText("剩余 ¥390.00").fetchSemanticsNodes().size
        )
    }

    /** 指定周期的进度：额度 ¥3,000、已花 ¥2,610，环比数据由调用方给。 */
    private fun progressOf(period: BudgetPeriod, previousSpent: Long?): BudgetProgress = BudgetProgress(
        budget = Budget(period = period.name, totalBudget = 300_000L),
        spent = 261_000L,
        windowStart = NOW - 2 * DAY,
        windowEnd = NOW + 4 * DAY,
        previousSpent = previousSpent
    )

    /**
     * 环比前缀跟着预算的周期走：周预算写「较上周同期」、年预算写「较去年同期」。
     *
     * 自动口径下卡面可能选中的是周 / 年预算，标题写「本周总预算」而副行写「较上月同期」就是自相矛盾；
     * 无数据时的占位（「较去年同期 —」）同理。
     */
    @Test
    fun `环比前缀按预算周期显示`() {
        compose.setContent {
            PalmNoteTheme {
                Column {
                    BudgetAlertCard(
                        state = cardState(progressOf(BudgetPeriod.WEEK, previousSpent = 402_180L)),
                        showTrend = true
                    )
                    BudgetAlertCard(
                        state = cardState(progressOf(BudgetPeriod.YEAR, previousSpent = null)),
                        showTrend = true
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("较上周同期", substring = true).assertExists()
        compose.onNodeWithText("较去年同期 —").assertExists()
        assertEquals(
            "卡上没有月预算，不该出现「较上月同期」",
            0,
            compose.onAllNodesWithText("较上月同期", substring = true).fetchSemanticsNodes().size
        )
    }

    /**
     * 1.5× 字体下环比行不能被横向截断。
     *
     * 第三行文案的自适应下限按实际高度定（9dp ÷ 字体缩放），所以「较上月同期 ↓ 35.1%」
     * 在 1.5× 下缩到 8sp 仍完整显示。下限若写成固定的 9sp，这一句要 132dp，超出支出列的 122dp，
     * 末尾的百分比会被裁掉——这条钉子就是用来拦它的。英文与 360dp 宽的机型同理。
     */
    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-xxhdpi", fontScale = 1.5f)
    fun `大字体下环比行不截断`() {
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(progress(261_000L)), showTrend = true) }
        }
        compose.waitForIdle()
        assertNoOverflow("较上月同期", horizontalOnly = true)
    }

    @Test
    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi", fontScale = 1.5f)
    fun `大字体下英文环比行不截断`() {
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(progress(261_000L)), showTrend = true) }
        }
        compose.waitForIdle()
        assertNoOverflow("vs last month", horizontalOnly = true)
    }

    @Test
    @Config(qualifiers = "zh-w360dp-h800dp-xxhdpi", fontScale = 1.5f)
    fun `窄屏大字体下环比行不截断`() {
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(progress(261_000L)), showTrend = true) }
        }
        compose.waitForIdle()
        assertNoOverflow("较上月同期", horizontalOnly = true)
    }

    /**
     * 1.5× 字体下环心两行字不能顶出圆环。
     *
     * 环的外径定死 52dp、描边 5dp，内径只有 42dp。环心文字若跟着系统字体放大，
     * 「87%」会压到描边上、「已使用」被环线穿过——所以它的字号按实际高度封顶。
     * 断言环内两行字的行框不超过标准字体下的尺寸（留 2dp 余量）；用行框而不是四角点，
     * 是因为行框自带行间留白，按角点量在标准字体下也会探出内圈。
     */
    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-xxhdpi", fontScale = 1.5f)
    fun `大字体下环心文字不超出圆环`() = assertRingTextInside()

    @Test
    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi", fontScale = 1.5f)
    fun `大字体下英文环心文字不超出圆环`() = assertRingTextInside()

    private fun assertRingTextInside() {
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(progress(261_000L))) }
        }
        compose.waitForIdle()

        val density = compose.activity.resources.displayMetrics.density
        val ring = compose.onNodeWithContentDescription("87%", substring = true).fetchSemanticsNode().boundsInRoot
        val anyText = SemanticsMatcher("hasText") { it.config.contains(SemanticsProperties.Text) }
        val ringTexts = compose.onAllNodes(anyText, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filter { ring.contains(it.boundsInRoot.topLeft) }
        assertEquals("环心应有百分比与「已使用」两行字", 2, ringTexts.size)
        ringTexts.forEach { node ->
            val text = node.config[SemanticsProperties.Text].joinToString { it.text }
            val (maxWidth, maxHeight) = if (text.contains('%')) 32f to 19f else 32f to 14f
            val size = node.boundsInRoot.size
            assertTrue(
                "环心「$text」的行框 ${size.width / density}×${size.height / density}dp 超出 " +
                    "${maxWidth}×${maxHeight}dp",
                size.width / density <= maxWidth && size.height / density <= maxHeight
            )
        }
    }

    @Test
    fun `超支态百分比四舍五入`() {
        compose.setContent {
            PalmNoteTheme {
                BudgetAlertCard(state = cardState(progress(2_260_700L)))
            }
        }
        compose.waitForIdle()

        // 753.57% 四舍五入成 754%（截断会得到 753%，与隐私态那条反向断言正是同一处边界）
        compose.onNodeWithText("754%").assertExists()
        // 超支时支出金额仍在，且是红字（色值在 dump 帧里核对）
        compose.onNodeWithText("¥22,607.00").assertExists()
    }

    @Test
    fun `隐私态不漏金额剩余与百分比`() {
        compose.setContent {
            PalmNoteTheme {
                Column {
                    BudgetAlertCard(state = cardState(progress(2_260_700L)), amountsHidden = true)
                    BudgetAlertCard(state = cardState(progress(261_000L)), amountsHidden = true)
                }
            }
        }
        compose.waitForIdle()

        // 两张隐私卡都不出现任何金额、剩余、百分比数字
        // 超支态是 2260700×100/300000 = 753.57 → 754%（不是 753%，别写错成永远成立的假断言）
        listOf("¥22,607.00", "¥2,610.00", "¥3,000.00", "754%", "87%", "较上月", "剩余", "超出").forEach { text ->
            assertEquals(
                "隐私态泄漏了「$text」",
                0,
                compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size
            )
        }
        // 标签保留（它们不含金额），管理入口仍在
        assertEquals(2, compose.onAllNodesWithText("管理").fetchSemanticsNodes().size)
        // 金额、进度、环心都换成遮罩灰块（同净资产卡），不再用短横线：
        // 短横线读起来像「没有数据」，灰块才是「有值但被藏起来」
        assertEquals(0, compose.onAllNodesWithText("—").fetchSemanticsNodes().size)
    }

    /**
     * 超长金额不截断：金额拉到 12 位（¥123,456.78），中文与英文各跑一遍。
     *
     * 断言走 TextLayoutResult.hasVisualOverflow，而不是「节点存在」——节点存在不代表没被
     * 省略号吃掉尾数，而金额被截断等于显示错误：`¥123,456…` 和 `¥123,456.78` 是两回事。
     */
    @Test
    fun `超长金额不截断`() {
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(progress(12_345_678L))) }
        }
        compose.waitForIdle()
        assertNoOverflow("¥123,456.78")
    }

    @Test
    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    fun `英文界面下长金额不截断`() {
        compose.setContent {
            PalmNoteTheme { BudgetAlertCard(state = cardState(progress(12_345_678L))) }
        }
        compose.waitForIdle()
        // 英文的「Spent / Budget / Manage」是全卡横向占用最难的一档，连最长金额一起压
        compose.onNodeWithText("Spent").assertExists()
        compose.onNodeWithText("Budget").assertExists()
        compose.onNodeWithText("Manage").assertExists()
        assertNoOverflow("¥123,456.78")
        // 预算列也要能容下同样长的数
        assertNoOverflow("¥3,000.00")
    }

    /**
     * 断言某段文字没有被截断。
     *
     * 默认看完整溢出（hasVisualOverflow）。第三行那几段副行要传 [horizontalOnly]：
     * 行框钉死 14dp，1.5× 字体下缩放后的行高仍略高于框，纵向必然超出，但字形完整、
     * 父容器也不裁它，那不是截断；真正会丢信息的是横向——百分比被切掉就是错的数。
     */
    private fun assertNoOverflow(text: String, horizontalOnly: Boolean = false) {
        val node = compose.onNodeWithText(text, substring = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertTrue("没取到「$text」的排版结果", results.isNotEmpty())
        assertTrue(
            "「$text」被截断了（hasVisualOverflow）",
            results.none { if (horizontalOnly) it.didOverflowWidth else it.hasVisualOverflow }
        )
    }
}
