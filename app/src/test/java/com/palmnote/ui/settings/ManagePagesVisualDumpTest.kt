package com.palmnote.ui.settings

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.palmnote.data.db.entity.AccountBook
import com.palmnote.data.db.entity.AssetRecycleBin
import com.palmnote.data.db.entity.BillRecycleBin
import com.palmnote.data.db.entity.LifeRecycleBin
import com.palmnote.domain.model.BillType
import com.palmnote.ui.bills.AccountBookManageScreen
import com.palmnote.ui.bills.BillState
import com.palmnote.ui.bills.BillViewModel
import com.palmnote.ui.theme.AppIcon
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

/**
 * **出图用的诊断类，不是断言测试**（同 `AssetFormLayoutDumpTest`）：
 * 把账本管理 / 分类管理 / 回收站三个页面及账本、分类的表单离屏画成 PNG，
 * 落盘到 `app/build/reports/manage-*.png`（不进版本库），用于核对间距、描边、换行。
 *
 * 注：`captureToImage()` 在 Robolectric 下会超时，走 `decorView.draw(Canvas)`；
 * `@GraphicsMode(NATIVE)` 让文字真的画出来。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class ManagePagesVisualDumpTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** 造一张 256×256 示例图，模拟用户上传并裁剪后的自定义图标文件。 */
    private fun sampleIconFile(): File {
        val sample = File("build/reports/sample-custom-icon.png")
        sample.parentFile?.mkdirs()
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF2E7D6B.toInt())
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFFFFC857.toInt()
        canvas.drawCircle(128f, 128f, 64f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawRect(118f, 88f, 138f, 168f, paint)
        sample.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return sample
    }

    private fun books() = listOf(
        AccountBook(
            id = -1L, name = "全账本", bookType = "ALL", isAllBooks = true,
            color = AccountBook.ALL_BOOKS_COLOR, icon = AppIcon.AutoStories,
            description = "汇总所有账本数据"
        ),
        AccountBook(
            id = 1L, name = "日常", bookType = "DAILY", isDefault = true,
            color = "#34A853", icon = AppIcon.MenuBook, description = "记录日常生活开支"
        ),
        AccountBook(
            id = 2L, name = "2026 年家庭旅行与日常开销", bookType = "TRAVEL",
            color = "#29B6F6", icon = AppIcon.Flight, description = "旅行途中的所有消费"
        ),
        AccountBook(
            id = 3L, name = "工作", bookType = "WORK", isHidden = true,
            color = "#FF8C42", icon = AppIcon.Work, description = ""
        ),
        AccountBook(
            id = 4L, name = "示例账本", bookType = "CUSTOM", isDemo = true,
            color = "#CE93D8", icon = AppIcon.Star, description = "演示数据"
        )
    )

    private fun billViewModel(): BillViewModel = mockk(relaxed = true) {
        every { state } returns MutableStateFlow(BillState(allAccountBooks = books()))
    }

    private fun categoryViewModel(customIconImage: String = ""): CategoryViewModel = mockk(relaxed = true) {
        every { state } returns MutableStateFlow(
            CategoryState(
                selectedTypeIndex = 0,
                presetEntries = listOf(
                    CategoryEntry("数码", "数码", AppIcon.Devices.imageVector, com.palmnote.ui.theme.DopamineSky, true, true),
                    CategoryEntry("服饰", "服饰", AppIcon.Checkroom.imageVector, com.palmnote.ui.theme.DopamineCoral, true, true),
                    CategoryEntry("家居", "家居", AppIcon.Chair.imageVector, com.palmnote.ui.theme.DopamineAmber, true, false),
                    CategoryEntry("美妆", "美妆", AppIcon.Brush.imageVector, com.palmnote.ui.theme.DopamineViolet, true, true),
                    CategoryEntry("运动", "运动", AppIcon.SportsSoccer.imageVector, com.palmnote.ui.theme.StatusActive, true, true),
                    CategoryEntry("乐器", "乐器", AppIcon.MusicNote.imageVector, com.palmnote.ui.theme.InfoBlue, true, true)
                ),
                customEntries = listOf(
                    CategoryEntry(
                        "custom_1", "咖啡器具与手冲耗材", AppIcon.Coffee.imageVector,
                        com.palmnote.ui.theme.AccentOrange, false, true, configId = 1L,
                        configIcon = AppIcon.Coffee, iconImage = customIconImage
                    ),
                    CategoryEntry(
                        "custom_2", "摄影器材", AppIcon.CameraAlt.imageVector,
                        com.palmnote.ui.theme.DopamineSky, false, false, configId = 2L,
                        configIcon = AppIcon.CameraAlt
                    )
                )
            )
        )
        every { feedbackRes } returns MutableStateFlow(null)
    }

    private fun recycleViewModel(): RecycleBinViewModel = mockk(relaxed = true) {
        every { state } returns MutableStateFlow(
            RecycleBinState(
                deletedAssets = listOf(
                    AssetRecycleBin(
                        id = 1L, originalId = 10L, name = "索尼 WH-1000XM5 头戴式降噪耳机（黑色）",
                        category = "数码", brand = "Sony", deletedAt = 1_766_000_000_000L
                    )
                ),
                deletedBills = listOf(
                    BillRecycleBin(
                        id = 2L, originalId = 20L, amount = 12_800L, type = BillType.EXPENSE,
                        category = "餐饮", note = "和同事的午餐", currency = "CNY",
                        date = 1_766_000_000_000L, yearMonth = "2025-12",
                        deletedAt = 1_766_000_000_000L
                    )
                ),
                deletedLifeItems = listOf(
                    LifeRecycleBin(
                        id = 3L, originalId = 30L, templateId = 1L, templateName = "习惯打卡",
                        title = "晨跑 5 公里", fieldsData = "{}", status = "ACTIVE", note = "",
                        sortOrder = 0, isFavorite = false, createdAt = 1L, updatedAt = 1L,
                        deletedAt = 1_766_000_000_000L
                    )
                )
            )
        )
    }

    private fun dump(name: String, fromDialog: Boolean = false) {
        compose.waitForIdle()
        val view = if (fromDialog) {
            org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView
                ?: compose.activity.window.decorView
        } else {
            compose.activity.window.decorView
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/manage-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    @Test
    fun `账本管理列表`() {
        compose.setContent {
            PalmNoteTheme { AccountBookManageScreen(onNavigateBack = {}, viewModel = billViewModel()) }
        }
        dump("books")
    }

    @Test
    fun `账本详情与编辑表单`() {
        compose.setContent {
            PalmNoteTheme { AccountBookManageScreen(onNavigateBack = {}, viewModel = billViewModel()) }
        }
        compose.onNodeWithText("工作").performClick()
        dump("book-detail", fromDialog = true)
        compose.onNodeWithText("编辑账本").performClick()
        dump("book-edit", fromDialog = true)
    }

    @Test
    fun `账本编辑选中图标态`() {
        compose.setContent {
            PalmNoteTheme { AccountBookManageScreen(onNavigateBack = {}, viewModel = billViewModel()) }
        }
        compose.onNodeWithText("工作").performClick()
        compose.onNodeWithText("编辑账本").performClick()
        // 点首行可见的星标，验证选中态（10% 主色底 + 1.5dp 描边 + 右下对勾角标）
        compose.onNodeWithContentDescription("Star").performClick()
        dump("book-edit-icon-selected", fromDialog = true)
    }

    @Test
    fun `自定义上传图标状态核对`() {
        val sample = sampleIconFile()
        val customBooks = books().map { if (it.id == 3L) it.copy(iconImage = sample.absolutePath) else it }
        val vm: BillViewModel = mockk(relaxed = true) {
            every { state } returns MutableStateFlow(BillState(allAccountBooks = customBooks))
        }
        compose.setContent {
            PalmNoteTheme { AccountBookManageScreen(onNavigateBack = {}, viewModel = vm) }
        }
        Thread.sleep(600)
        dump("books-custom-icon")
        compose.onNodeWithText("工作").performClick()
        Thread.sleep(400)
        dump("book-detail-custom-icon", fromDialog = true)
        compose.onNodeWithText("编辑账本").performClick()
        Thread.sleep(600)
        dump("book-edit-custom-icon", fromDialog = true)
    }

    @Test
    fun `自定义上传图标分类状态核对`() {
        val sample = sampleIconFile()
        compose.setContent {
            PalmNoteTheme { CategoryScreen(onNavigateBack = {}, viewModel = categoryViewModel(sample.absolutePath)) }
        }
        Thread.sleep(600)
        dump("categories-custom-icon")
        compose.onNodeWithText("咖啡器具与手冲耗材").performClick()
        Thread.sleep(400)
        dump("category-detail-custom-icon", fromDialog = true)
        compose.onNodeWithText("编辑").performClick()
        Thread.sleep(600)
        dump("category-edit-custom-icon", fromDialog = true)
    }

    @Test
    fun `新建账本模板选择`() {
        compose.setContent {
            PalmNoteTheme { AccountBookManageScreen(onNavigateBack = {}, viewModel = billViewModel()) }
        }
        compose.onNodeWithText("新建账本").performClick()
        dump("book-template-picker", fromDialog = true)
        // 进自定义表单空态：核对未命名占位、填充字段与色板
        compose.onNodeWithText("自定义账本").performClick()
        dump("book-new-custom", fromDialog = true)
    }

    @Test
    fun `添加分类表单空态`() {
        compose.setContent {
            PalmNoteTheme { CategoryScreen(onNavigateBack = {}, viewModel = categoryViewModel()) }
        }
        compose.onNodeWithContentDescription("添加分类").performClick()
        dump("category-add", fromDialog = true)
    }

    @Test
    fun `分类管理列表`() {
        compose.setContent {
            PalmNoteTheme { CategoryScreen(onNavigateBack = {}, viewModel = categoryViewModel()) }
        }
        dump("categories")
    }

    @Test
    fun `分类详情与编辑表单`() {
        compose.setContent {
            PalmNoteTheme { CategoryScreen(onNavigateBack = {}, viewModel = categoryViewModel()) }
        }
        compose.onNodeWithText("咖啡器具与手冲耗材").performClick()
        dump("category-detail", fromDialog = true)
        compose.onNodeWithText("编辑").performClick()
        dump("category-edit", fromDialog = true)
    }

    @Test
    fun `预设分类详情与编辑`() {
        compose.setContent {
            PalmNoteTheme { CategoryScreen(onNavigateBack = {}, viewModel = categoryViewModel()) }
        }
        compose.onNodeWithText("数码").performClick()
        dump("category-preset-detail", fromDialog = true)
        compose.onNodeWithText("编辑").performClick()
        dump("category-preset-edit", fromDialog = true)
    }

    @Test
    fun `回收站`() {
        compose.setContent {
            PalmNoteTheme { RecycleBinScreen(onNavigateBack = {}, viewModel = recycleViewModel()) }
        }
        dump("recycle")
    }

    @Test
    fun `回收站账单页签`() {
        compose.setContent {
            PalmNoteTheme { RecycleBinScreen(onNavigateBack = {}, viewModel = recycleViewModel()) }
        }
        compose.onNode(hasText("账单", substring = true)).performClick()
        dump("recycle-bills")
    }
}

