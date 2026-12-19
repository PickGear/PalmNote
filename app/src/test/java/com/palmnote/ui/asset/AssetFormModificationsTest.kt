package com.palmnote.ui.asset

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.palmnote.ui.components.CategoryItem
import com.palmnote.ui.theme.PalmNoteTheme
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 添加物品页本轮交互改动的离屏断言：
 * 成本方式外移到表单、添加维护进入更多面板、分类卡片不再有「管理分类」入口、
 * 当前估值带「（选填）」标注。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class AssetFormModificationsTest {

    @get:Rule
    val compose = createComposeRule()

    private fun mockViewModel(
        initial: AddAssetFormState = AddAssetFormState()
    ): Pair<AssetViewModel, MutableStateFlow<AddAssetFormState>> {
        val flow = MutableStateFlow(initial)
        val vm: AssetViewModel = mockk(relaxed = true) {
            every { formState } returns flow
            every { customCategories } returns MutableStateFlow<List<CategoryItem>>(emptyList())
            every { presetCategoryOverrides } returns MutableStateFlow<Map<String, String>>(emptyMap())
            every { updateFormField(any()) } answers {
                val update = firstArg<AddAssetFormState.() -> AddAssetFormState>()
                flow.value = update(flow.value)
            }
        }
        return vm to flow
    }

    private fun scrollTo(text: String) {
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text))
    }

    private fun scrollToMoreEntry() {
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("asset_more_entry"))
    }

    @Test
    fun `成本计算方式在表单外部且选中后写回表单`() {
        val (vm, flow) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        scrollTo("按天计算")
        compose.onNodeWithText("按天计算").assertExists()
        compose.onNodeWithText("按次计算").performClick()
        compose.waitForIdle()
        assertEquals("PER_USE", flow.value.costMode)
    }

    @Test
    fun `分类卡片不再显示管理分类入口`() {
        val (vm, _) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        compose.onNodeWithText("分类").assertExists()
        compose.onAllNodesWithText("管理分类").assertCountEquals(0)
    }

    @Test
    fun `当前估值标签带选填后缀`() {
        val (vm, _) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        scrollTo("当前估值（选填）")
        compose.onNodeWithText("当前估值（选填）").assertExists()
    }

    @Test
    fun `更多面板收纳添加维护并移除成本计算方式`() {
        val (vm, _) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        // 未打开面板前，外部表单不存在「添加维护」
        scrollToMoreEntry()
        compose.onAllNodesWithText("添加维护").assertCountEquals(0)

        compose.onNodeWithTag("asset_more_entry").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("添加维护").assertExists()
        compose.onNodeWithText("成本计算方式").assertDoesNotExist()
    }

    @Test
    fun `更多信息入口显示标题与可选内容说明`() {
        val (vm, _) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        scrollToMoreEntry()
        compose.onNodeWithText("更多信息").assertExists()
        compose.onNodeWithText("（备注、物品信息、成本与保障等，选填）").assertExists()
    }

    @Test
    fun `获取方式底部弹窗保留自定义并切换时隐藏购买价格`() {
        val (vm, flow) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        scrollTo("购买")
        compose.onNodeWithText("购买价格").assertExists()

        // 展开下拉：六个固定类别 + 自定义完整出现
        compose.onNodeWithText("购买").performClick()
        compose.waitForIdle()
        listOf("购买", "自制/生产", "交换", "赠与/继承", "租借/共享", "奖励/兑换", "自定义").forEach {
            compose.onAllNodesWithText(it).onFirst().assertExists()
        }

        compose.onAllNodesWithText("自制/生产").onFirst().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("完成").performClick()
        compose.waitForIdle()
        assertEquals("SELF_MADE", flow.value.acquisitionType)
        compose.onAllNodesWithText("购买价格").assertCountEquals(0)
        compose.onNodeWithText("当前估值（选填）").assertExists()

        // 切回购买恢复购买价格
        compose.onNodeWithText("自制/生产").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("购买").onFirst().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("完成").performClick()
        compose.waitForIdle()
        assertEquals("PURCHASE", flow.value.acquisitionType)
        compose.onNodeWithText("购买价格").assertExists()
    }

    @Test
    fun `获取方式选择自定义显示原有输入框`() {
        val (vm, flow) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        scrollTo("购买")
        compose.onNodeWithText("购买").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("自定义").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("完成").performClick()
        compose.waitForIdle()
        assertEquals("CUSTOM", flow.value.acquisitionType)
        compose.onAllNodesWithText("自定义获取方式").onFirst().assertExists()
        compose.onAllNodesWithText("购买价格").assertCountEquals(0)
    }

    @Test
    fun `无法映射的旧获取方式编辑时进入自定义并带出原值`() {
        val (vm, _) = mockViewModel(
            AddAssetFormState(
                id = 1L,
                isEditing = true,
                name = "旧物品",
                category = "DIGITAL",
                acquisitionType = "CUSTOM",
                customAcquisitionLabel = "神秘收藏"
            )
        )
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = 1L, viewModel = vm) } }

        scrollTo("自定义")
        compose.onNodeWithText("自定义").assertExists()
        compose.onNodeWithText("神秘收藏").assertExists()
    }

    @Test
    fun `旧获取方式映射与无法映射时保留原值`() {
        assertEquals("REWARD", nearestAcquisitionType("LOTTERY"))
        assertEquals("REWARD", nearestAcquisitionType("PRIZE"))
        assertEquals("GIFT", nearestAcquisitionType("INHERITANCE"))
        assertEquals(null, nearestAcquisitionType("神秘收藏"))

        assertEquals("REWARD" to "LOTTERY", acquisitionEditFields("LOTTERY"))
        assertEquals("CUSTOM" to "神秘收藏", acquisitionEditFields("神秘收藏"))
        assertEquals("PURCHASE" to "", acquisitionEditFields("PURCHASE"))

        assertEquals("LOTTERY", resolveAcquisitionSaveValue("REWARD", "LOTTERY"))
        assertEquals("神秘收藏", resolveAcquisitionSaveValue("CUSTOM", "神秘收藏"))
        assertEquals("SELF_MADE", resolveAcquisitionSaveValue("SELF_MADE", ""))
    }

    @Test
    fun `自定义文案包含关键词也不被误判为固定类别`() {
        assertEquals(null, nearestAcquisitionType("朋友代购"))
        assertEquals(null, nearestAcquisitionType("自制香薰"))
        assertEquals("CUSTOM" to "朋友代购", acquisitionEditFields("朋友代购"))
        assertEquals("CUSTOM" to "自制香薰", acquisitionEditFields("自制香薰"))
        // 旧版中文文案做精确映射，仍能归到新类别
        assertEquals("GIFT", nearestAcquisitionType("赠送"))
        assertEquals("SELF_MADE", nearestAcquisitionType("自制"))
        // 空自定义保存的占位值不能回填成自定义文案
        assertEquals("CUSTOM" to "", acquisitionEditFields("CUSTOM"))
    }

    @Test
    fun `旧映射类别重选同一项会确认新类别并清掉旧值`() {
        val (vm, flow) = mockViewModel(
            AddAssetFormState(
                id = 1L,
                isEditing = true,
                name = "旧奖品",
                category = "DIGITAL",
                acquisitionType = "REWARD",
                customAcquisitionLabel = "LOTTERY"
            )
        )
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = 1L, viewModel = vm) } }

        scrollTo("获取方式")
        compose.onNodeWithTag("asset_acquisition_entry").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("acq_option_REWARD").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("完成").performClick()
        compose.waitForIdle()
        assertEquals("REWARD", flow.value.acquisitionType)
        assertEquals("", flow.value.customAcquisitionLabel)
        assertEquals(
            "REWARD",
            resolveAcquisitionSaveValue(flow.value.acquisitionType, flow.value.customAcquisitionLabel)
        )
    }

    @Test
    fun `旧映射类别未重新选择直接完成仍保留原值`() {
        val (vm, flow) = mockViewModel(
            AddAssetFormState(
                id = 1L,
                isEditing = true,
                name = "旧奖品",
                category = "DIGITAL",
                acquisitionType = "REWARD",
                customAcquisitionLabel = "LOTTERY"
            )
        )
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = 1L, viewModel = vm) } }

        scrollTo("获取方式")
        compose.onNodeWithTag("asset_acquisition_entry").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("完成").performClick()
        compose.waitForIdle()
        assertEquals("LOTTERY", flow.value.customAcquisitionLabel)
        assertEquals(
            "LOTTERY",
            resolveAcquisitionSaveValue(flow.value.acquisitionType, flow.value.customAcquisitionLabel)
        )
    }

    @Test
    fun `维护间隔规范化与已填项统计`() {
        assertEquals("", normalizeMaintenanceIntervalDays(""))
        assertEquals("", normalizeMaintenanceIntervalDays("0"))
        assertEquals("", normalizeMaintenanceIntervalDays("0000"))
        assertEquals("90", normalizeMaintenanceIntervalDays("90"))
        assertEquals("9", normalizeMaintenanceIntervalDays("009"))
        assertEquals(0, AddAssetFormState(maintenanceIntervalDays = "0").moreInfoFilledCount())
        assertEquals(1, AddAssetFormState(maintenanceIntervalDays = "90").moreInfoFilledCount())
    }

    @Test
    fun `非购买获取方式不把购买价格计入成本`() {
        assertEquals(229900L, resolvePurchasePriceCents("PURCHASE", "2299"))
        assertEquals(0L, resolvePurchasePriceCents("SELF_MADE", "2299"))
        assertEquals(0L, resolvePurchasePriceCents("GIFT", "2299"))
    }

    @Test
    fun `存放位置滑轨选择写回表单`() {
        val (vm, flow) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("存放位置"))
        compose.onNodeWithText("存放位置").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("客厅").performClick()
        compose.waitForIdle()
        assertEquals("客厅", flow.value.location)
    }

    @Test
    fun `保质期滑轨切换模式写回表单`() {
        val (vm, flow) = mockViewModel()
        compose.setContent { PalmNoteTheme { AddAssetScreen(assetId = null, viewModel = vm) } }

        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("保质期"))
        compose.onNodeWithText("保质期").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("到期日").assertExists()
        compose.onNodeWithText("保质期限").performClick()
        compose.waitForIdle()
        assertEquals(SHELF_LIFE_MODE_PERIOD, flow.value.shelfLifeMode)
    }

    @Test
    fun `更多面板成色滑轨选择写回表单`() {
        val (vm, flow) = mockViewModel()
        compose.setContent {
            PalmNoteTheme {
                AssetMoreSheet(
                    formState = AddAssetFormState(),
                    viewModel = vm,
                    onOpenMaintenance = {},
                    onDismiss = {}
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("全新").assertExists()
        compose.onNodeWithText("一般").performClick()
        compose.waitForIdle()
        assertEquals("FAIR", flow.value.condition)
    }

    @Test
    fun `保修日期转换精确到当地日历日`() {
        val base = LocalDate.of(2026, 1, 15).atTime(9, 30)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val utcDay = LocalDate.of(2028, 3, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picked = warrantyDateSelectionMillis(base, utcDay)
        val local = Instant.ofEpochMilli(picked).atZone(ZoneId.systemDefault())
        assertEquals(LocalDate.of(2028, 3, 12), local.toLocalDate())
        assertEquals(9, local.hour)
        assertEquals(30, local.minute)
        assertEquals(utcDay, warrantyInitialPickerMillis(picked))
    }

    @Test
    fun `更多面板点击添加维护触发回调`() {
        // 不在同一 Robolectric 用例里叠两个 Dialog 窗口（ModalBottomSheet + AlertDialog 会卡在窗口同步），
        // 弹窗本体由下一个用例单独验证。
        var opened = false
        val (vm, _) = mockViewModel()
        compose.setContent {
            PalmNoteTheme {
                AssetMoreSheet(
                    formState = AddAssetFormState(),
                    viewModel = vm,
                    onOpenMaintenance = { opened = true },
                    onDismiss = {}
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("添加维护").performClick()
        compose.waitForIdle()
        assertEquals(true, opened)
    }
}
