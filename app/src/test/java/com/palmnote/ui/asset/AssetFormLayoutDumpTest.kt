package com.palmnote.ui.asset

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * **出图用的诊断类，不是断言测试**（同 `DetailRowHeightSpecTest` 的性质：只打印/出图，不断言）。
 *
 * 用途：改表单布局时把那一屏画成 PNG 自己看一眼——「占不占地方、好不好看」没法用断言判断，
 * 而真机上又要靠点击才能走到这一屏。图落在 `app/build/reports/asset-form-*.png`，不进版本库。
 *
 * 注：`captureToImage()` 在 Robolectric 下会超时，所以走 `decorView.draw(Canvas)`；
 * `@GraphicsMode(NATIVE)` 是让文字真的画出来（否则是空图）。
 * 面板（底表）是独立窗口，要画 `ShadowDialog.getLatestDialog()` 的 decorView。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class AssetFormLayoutDumpTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun viewModel(form: AddAssetFormState): AssetViewModel {
        val flow = MutableStateFlow(form)
        return mockk(relaxed = true) {
            every { formState } returns flow
            every { customCategories } returns MutableStateFlow<List<CategoryItem>>(emptyList())
            every { presetCategoryOverrides } returns MutableStateFlow<Map<String, String>>(emptyMap())
            every { updateFormField(any()) } answers {
                val update = firstArg<AddAssetFormState.() -> AddAssetFormState>()
                flow.value = update(flow.value)
            }
        }
    }

    private fun dump(
        name: String,
        form: AddAssetFormState,
        openMoreSheet: Boolean = false,
        openReminders: Boolean = false,
        openAcquisition: Boolean = false,
        scrollToLabel: String? = null,
        remindersLabel: String = "保质期",
        clickLabel: String? = null,
        fromDialog: Boolean = false
    ) {
        compose.setContent {
            PalmNoteTheme { AddAssetScreen(assetId = if (form.isEditing) 1L else null, viewModel = viewModel(form)) }
        }
        if (scrollToLabel != null) {
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(scrollToLabel))
        }
        if (openReminders) {
            // 单元格在首屏以下，LazyColumn 不会预先组合，先滚过去再点
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(remindersLabel))
            compose.onNodeWithText(remindersLabel).performClick()
        }
        if (openMoreSheet) {
            // 「更多信息（选填）」收纳行：点标题打开更多面板（分类宫格也有「更多」磁贴，用 tag 定位入口）
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("asset_more_entry"))
            compose.onNodeWithTag("asset_more_entry").performClick()
        }
        if (openAcquisition) {
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("asset_acquisition_entry"))
            compose.onNodeWithTag("asset_acquisition_entry").performClick()
        }
        if (clickLabel != null) {
            compose.onNodeWithText(clickLabel).performClick()
        }
        compose.waitForIdle()

        val activityView = compose.activity.window.decorView
        val dialogView = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView
        val view = if (fromDialog) dialogView ?: activityView else activityView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/asset-form-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    private fun epoch(y: Int, m: Int, d: Int): Long =
        LocalDate.of(y, m, d).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `添加页首屏`() = dump("add-top", AddAssetFormState())

    /** 加高画布看整页长度：改版前后对比用。 */
    @Config(qualifiers = "zh-rCN-w393dp-h1200dp-xxhdpi")
    @Test
    fun `添加页整屏`() = dump("add-full", AddAssetFormState())

    @Test
    fun `保质期面板`() = dump(
        "shelf-life",
        AddAssetFormState(),
        openReminders = true,
        fromDialog = true
    )

    @Test
    fun `位置面板`() = dump(
        "location",
        AddAssetFormState(location = "卧室"),
        openReminders = true,
        remindersLabel = "存放位置",
        fromDialog = true
    )

    @Test
    fun `更多面板`() = dump(
        "more-empty",
        AddAssetFormState(),
        openMoreSheet = true,
        fromDialog = true
    )

    @Test
    fun `非购买获取方式隐藏购买价格`() = dump(
        "non-purchase",
        AddAssetFormState(acquisitionType = "SELF_MADE", currentValue = "1800"),
        scrollToLabel = "获取方式"
    )

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文非购买获取方式`() = dump(
        "en-non-purchase",
        AddAssetFormState(acquisitionType = "RENT_SHARE", currentValue = "1800"),
        scrollToLabel = "Acquisition"
    )

    @Test
    fun `获取方式底部弹窗`() = dump(
        "acquisition-sheet",
        AddAssetFormState(),
        openAcquisition = true,
        fromDialog = true
    )

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文获取方式底部弹窗`() = dump(
        "en-acquisition-sheet",
        AddAssetFormState(),
        openAcquisition = true,
        fromDialog = true
    )

    @Test
    fun `自定义获取方式输入框`() = dump(
        "custom-acquisition",
        AddAssetFormState(
            acquisitionType = "CUSTOM",
            customAcquisitionLabel = "朋友代购",
            currentValue = "1800"
        ),
        scrollToLabel = "获取方式"
    )

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文自定义获取方式输入框`() = dump(
        "en-custom-acquisition",
        AddAssetFormState(
            acquisitionType = "CUSTOM",
            customAcquisitionLabel = "Handmade gift",
            currentValue = "1800"
        ),
        scrollToLabel = "Acquisition"
    )

    @Test
    fun `旧获取方式原值保留提示`() = dump(
        "legacy-acquisition",
        AddAssetFormState(
            id = 1L,
            isEditing = true,
            name = "旧奖品测试",
            category = "DIGITAL",
            acquisitionType = "REWARD",
            customAcquisitionLabel = "LOTTERY"
        ),
        scrollToLabel = "原记录：抽奖（保存时保留原值）"
    )

    @Test
    fun `分类联动首图颜色`() = dump(
        "category-accent",
        AddAssetFormState(category = "DIGITAL")
    )

    @Test
    fun `分类切换后联动颜色同步更新`() = dump(
        "category-switched",
        AddAssetFormState(category = "DIGITAL"),
        clickLabel = "食品"
    )

    @Test
    fun `保质期限录法`() = dump(
        "period",
        AddAssetFormState(shelfLifeMode = SHELF_LIFE_MODE_PERIOD)
            .withShelfLifePeriod(epoch(2026, 5, 10), "12", com.palmnote.domain.model.ShelfLifeUnit.MONTH.value),
        openReminders = true,
        fromDialog = true
    )

    @Test
    fun `编辑页首屏`() = dump("edit-filled", filledForm())

    @Test
    fun `编辑页位置与保障`() = dump(
        "edit-meta",
        filledForm(),
        scrollToLabel = "存放位置"
    )

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文编辑页位置与保障`() = dump(
        "en-meta",
        filledForm(),
        scrollToLabel = "Storage Location"
    )

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文更多信息入口`() = dump(
        "en-more-entry",
        filledForm(),
        scrollToLabel = "More info"
    )

    @Test
    fun `编辑页更多信息`() = dump(
        "edit-more",
        filledForm(),
        openMoreSheet = true,
        fromDialog = true
    )

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文更多面板`() = dump(
        "en-more",
        filledForm(),
        openMoreSheet = true,
        fromDialog = true
    )

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文添加页`() = dump("en-add-top", AddAssetFormState())

    @Config(qualifiers = "en-w393dp-h852dp-xxhdpi")
    @Test
    fun `英文位置与提醒`() = dump(
        "en-reminders",
        AddAssetFormState(shelfLifeMode = SHELF_LIFE_MODE_PERIOD)
            .withShelfLifePeriod(epoch(2026, 5, 10), "12", com.palmnote.domain.model.ShelfLifeUnit.MONTH.value),
        openReminders = true,
        remindersLabel = "Shelf Life",
        fromDialog = true
    )

    private fun filledForm(): AddAssetFormState = AddAssetFormState(
        id = 1L,
        name = "索尼 WH-1000XM5 头戴式降噪耳机（黑色长名称测试）",
        category = "DIGITAL",
        brand = "Sony",
        model = "WH-1000XM5",
        acquisitionType = "PURCHASE",
        quantity = "1",
        purchasePrice = "2299.00",
        acquisitionDate = epoch(2026, 3, 12),
        purchaseChannel = "京东自营",
        location = "卧室",
        warrantyExpireDate = epoch(2028, 3, 12),
        description = "长备注测试：这是一副用于通勤与办公的头戴式降噪耳机，平时主要挂在卧室置物架上。",
        costMode = "DAILY",
        condition = "GOOD",
        conditionTouched = true,
        serialNumber = "SN20260001",
        currentValue = "1800",
        maintenanceIntervalDays = "90",
        insuranceCompany = "平安保险",
        insurancePolicyNo = "PA-123456",
        depreciationRate = "15",
        isEditing = true
    )
}

