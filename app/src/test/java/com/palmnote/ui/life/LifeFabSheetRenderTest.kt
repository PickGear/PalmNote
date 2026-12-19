package com.palmnote.ui.life

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.util.BuiltinTemplates
import com.palmnote.ui.theme.PalmNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 生活页「新建记录」面板 v2（bento 类别卡版）渲染钉。
 *
 * 钉住的契约：
 * - 结构两层：标题行（搜索收进图标钮）+ 类别 bento 大卡（类别头图标/名/计数 + 模板白芯片）；
 * - 「最近使用」整层移除；isSpecial 模板不进面板；
 * - 芯片点击直达表单（onTemplateClick 带对应模板）；
 * - 搜索态：点搜索钮进入（标题行切换为输入行 + 取消），跨分类行式结果，无结果空态，取消回目录态。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// qualifiers：zh 断言资源文案；393×852 真机比例——面板自适应高度需装得下三张类别卡
@Config(sdk = [30], application = Application::class, qualifiers = "zh-w393dp-h852dp-xxhdpi")
class LifeFabSheetRenderTest {

    @get:Rule
    val compose = createComposeRule()

    private var clickedId: Long? = null

    private val templates = listOf(
        tpl(1, "生日", BuiltinTemplates.TIME_CATEGORY),
        tpl(2, "倒计时", BuiltinTemplates.TIME_CATEGORY),
        tpl(3, "待办", BuiltinTemplates.PLAN_CATEGORY),
        tpl(4, "读书笔记", BuiltinTemplates.RECORD_CATEGORY)
    )

    private fun tpl(
        id: Long,
        name: String,
        category: String,
        isSpecial: Boolean = false
    ) = LifeTemplate(
        id = id,
        name = name,
        category = category,
        icon = "cake",
        color = "#E91E63",
        fieldsConfig = "[]",
        layoutType = "card",
        availableLayouts = "[]",
        statusFlowConfig = "[]",
        linkConfig = "[]",
        isSpecial = isSpecial
    )

    private fun setContent(extra: List<LifeTemplate> = emptyList()) {
        clickedId = null
        compose.setContent {
            PalmNoteTheme {
                FabSheet(
                    templates = templates + extra,
                    lastLogByTemplate = emptyMap(),
                    onDismiss = {},
                    onTemplateClick = { clickedId = it.id }
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `目录态渲染类别卡与芯片_无最近使用层`() {
        setContent()
        compose.onNodeWithText("新建记录").assertIsDisplayed()
        // 搜索收进图标钮（cd = 搜索模板）；常驻搜索框不再存在
        compose.onNodeWithContentDescription("搜索模板").assertIsDisplayed()
        // 三张类别卡：类别头（图标 + 名 + 计数）
        compose.onNodeWithText("计划").assertIsDisplayed()
        compose.onNodeWithText("时间").assertIsDisplayed()
        compose.onNodeWithText("记录").assertIsDisplayed()
        // 计数显示（fake 数据 1/2/1）
        compose.onAllNodesWithText("1").assertCountEquals(2)
        compose.onNodeWithText("2").assertIsDisplayed()
        // 模板芯片全部平铺可见；「上次记录」文案不再出现在面板里
        compose.onNodeWithText("生日").assertIsDisplayed()
        compose.onNodeWithText("待办").assertIsDisplayed()
        compose.onNodeWithText("读书笔记").assertIsDisplayed()
        compose.onNodeWithText("从未").assertDoesNotExist()
    }

    @Test
    fun `isSpecial模板不进面板`() {
        setContent(extra = listOf(tpl(9, "专注", BuiltinTemplates.RECORD_CATEGORY, isSpecial = true)))
        compose.onNodeWithText("专注").assertDoesNotExist()
        compose.onNodeWithText("读书笔记").assertIsDisplayed()
    }

    @Test
    fun `芯片点击直达表单`() {
        setContent()
        compose.onNodeWithText("待办").performClick()
        assertEquals(3L, clickedId)
        compose.onNodeWithText("生日").performClick()
        assertEquals(1L, clickedId)
    }

    @Test
    fun `搜索态_输入过滤为行式结果_点击直达`() {
        setContent()
        compose.onNodeWithContentDescription("搜索模板").performClick()
        compose.waitForIdle()
        // 搜索态：标题行切换为输入行 + 取消；类别卡隐藏
        compose.onNodeWithText("取消").assertIsDisplayed()
        compose.onNodeWithText("计划").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("日")
        compose.waitForIdle()
        // 「日」只命中生日（fake 数据）；结果行式带 chevron（cd 无、文本命中）
        compose.onNodeWithText("生日").assertIsDisplayed()
        compose.onNodeWithText("待办").assertDoesNotExist()
        compose.onNodeWithText("生日").performClick()
        assertEquals(1L, clickedId)
    }

    @Test
    fun `搜索无结果_空态居中`() {
        setContent()
        compose.onNodeWithContentDescription("搜索模板").performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("不存在的模板xyz")
        compose.waitForIdle()
        compose.onNodeWithText("未找到相关内容").assertIsDisplayed()
    }

    @Test
    fun `取消回到目录态且搜索词清空`() {
        setContent()
        compose.onNodeWithContentDescription("搜索模板").performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("日")
        compose.onNodeWithText("取消").performClick()
        compose.waitForIdle()
        // 回到目录态：类别卡重现
        compose.onNodeWithText("计划").assertIsDisplayed()
        // 再进搜索态：搜索词已清 → 结果区回到全量平铺基线（「日」的过滤已失效）
        compose.onNodeWithContentDescription("搜索模板").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("待办").assertIsDisplayed()
    }
}
