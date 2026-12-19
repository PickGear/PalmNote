package com.palmnote.ui.asset

import android.app.Application
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.palmnote.domain.model.ShelfLifeUnit
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.theme.PalmNoteTheme
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/**
 * 新增/编辑物品表单里保质期一栏的**离屏渲染**核对。
 *
 * 版式改版后，位置/保质期不再是表单里的一整段，而是首屏下方的两个单元格，
 * 点开「位置与提醒」底部面板才见到保质期的两种录法。所以这里先滚到单元格、
 * 点开面板，再断言面板里的控件都在。
 *
 * ViewModel 用 mockk 顶掉（配方同 [[palmnote-test-device-limits]] 记的离屏渲染做法）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "zh")
class AssetFormShelfLifeRenderTest {

    @get:Rule
    val compose = createComposeRule()

    private fun mockViewModel(form: AddAssetFormState = AddAssetFormState()): AssetViewModel =
        mockk(relaxed = true) {
            every { formState } returns MutableStateFlow(form)
            every { customCategories } returns MutableStateFlow<List<CategoryItem>>(emptyList())
            every { presetCategoryOverrides } returns MutableStateFlow<Map<String, String>>(emptyMap())
        }

    /** 渲染表单并点开「位置与提醒」面板（保质期在面板里）。 */
    private fun openReminders(form: AddAssetFormState = AddAssetFormState()) {
        compose.setContent {
            PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = mockViewModel(form)) }
        }
        // 表单里有两个可滚动容器（外层 LazyColumn + 分类行的 LazyRow）。语义树前序里
        // 第一个就是最外层那个，即表单列表本身。单元格在首屏以下，LazyColumn 不预组合，先滚过去。
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("保质期"))
        compose.onNodeWithText("保质期").performClick()
    }

    @Test
    fun `表单里有保质期单元格，面板里有两种录法`() {
        openReminders()
        // 「存放位置」首屏单元格与面板标题同名，两处都在树里，取第一个即可
        compose.onAllNodesWithText("存放位置").onFirst().assertExists()
        compose.onNodeWithText("到期日").assertExists()
        compose.onNodeWithText("保质期限").assertExists()
    }

    @Test
    fun `保质期限录法渲染生产日期、时长单位与算出的到期日`() {
        val produced = LocalDate.of(2026, 5, 10)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // 走真实路径构造（withShelfLifePeriod 会把到期日同步进来），别手搓一个半截状态
        val form = AddAssetFormState(shelfLifeMode = SHELF_LIFE_MODE_PERIOD)
            .withShelfLifePeriod(produced, "12", ShelfLifeUnit.MONTH.value)
        openReminders(form)
        compose.onNodeWithText("生产日期").assertExists()
        compose.onNodeWithText("时长").assertExists()
        compose.onNodeWithText("月").assertExists()
        // 生产日期 2026/05/10 + 12 个月 = 2027/05/10（formatDisplayYearDate 为 yyyy/MM/dd）
        compose.onNodeWithText("到期: 2027/05/10").assertExists()
    }
}
