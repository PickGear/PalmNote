package com.palmnote.ui.life

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.util.BuiltinTemplates
import com.palmnote.ui.theme.PalmNoteTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * FAB 新建面板 v2 的**视觉核对 dump**（打磨期参考，非行为断言；产物进 build/reports/ 不入库）。
 * bento 类别卡 + 芯片在浅/深两主题下的观感核对。模板数据用真种子图标与身份色，
 * 否则全粉全 cake 看不出芯片差异。配方同 BirthdayFormGiftsVisualDumpTest。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "zh-w393dp-h852dp-xxhdpi")
class FabSheetVisualDumpTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun tpl(id: Long, name: String, category: String, icon: String, color: String) = LifeTemplate(
        id = id,
        name = name,
        category = category,
        icon = icon,
        color = color,
        fieldsConfig = "[]",
        layoutType = "card",
        availableLayouts = "[]",
        statusFlowConfig = "[]",
        linkConfig = "[]"
    )

    private val templates = listOf(
        tpl(1, "存钱计划", BuiltinTemplates.PLAN_CATEGORY, "savings", "#EC407A"),
        tpl(2, "购物计划", BuiltinTemplates.PLAN_CATEGORY, "shopping_cart", "#FF7043"),
        tpl(3, "待办", BuiltinTemplates.PLAN_CATEGORY, "checklist", "#5C6BC0"),
        tpl(4, "旅行计划", BuiltinTemplates.PLAN_CATEGORY, "flight", "#66BB6A"),
        tpl(5, "学习计划", BuiltinTemplates.PLAN_CATEGORY, "school", "#29B6F6"),
        tpl(6, "阅读", BuiltinTemplates.PLAN_CATEGORY, "menu_book", "#26A69A"),
        tpl(7, "物品维护", BuiltinTemplates.PLAN_CATEGORY, "build", "#8D6E63"),
        tpl(8, "目标", BuiltinTemplates.PLAN_CATEGORY, "flag", "#E44444"),
        tpl(9, "生日", BuiltinTemplates.TIME_CATEGORY, "cake", "#F06292"),
        tpl(10, "纪念日", BuiltinTemplates.TIME_CATEGORY, "celebration", "#EF5350"),
        tpl(11, "倒计时", BuiltinTemplates.TIME_CATEGORY, "timer_off", "#FFCA28"),
        tpl(12, "正数日", BuiltinTemplates.TIME_CATEGORY, "trending_up", "#AB47BC"),
        tpl(13, "打卡", BuiltinTemplates.RECORD_CATEGORY, "calendar_month", "#3F51B5"),
        tpl(14, "心情", BuiltinTemplates.RECORD_CATEGORY, "mood", "#FFA726"),
        tpl(15, "日记", BuiltinTemplates.RECORD_CATEGORY, "book", "#7E57C2"),
        tpl(16, "订阅记录", BuiltinTemplates.RECORD_CATEGORY, "subscriptions", "#FFB300"),
        tpl(17, "身体记录", BuiltinTemplates.RECORD_CATEGORY, "fitness_center", "#00897B")
    )

    private fun dump(name: String, openSearch: Boolean) {
        compose.setContent {
            // PalmNoteTheme 跟随 night 配置：深色 dump 靠方法级 night qualifiers 生效
            PalmNoteTheme {
                // 直渲内容层：ModalBottomSheet 壳在独立 Dialog 窗口，activity.decorView 画不到；
                // 补 sheet 的 surface 容器底（真机弹窗自带），否则深色标题文字没有衬底
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    FabSheetContent(
                        creatable = templates,
                        onTemplateClick = {},
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        compose.waitForIdle()
        if (openSearch) {
            compose.onNodeWithContentDescription("搜索模板").performClick()
            compose.waitForIdle()
        }
        val view: View = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/fabsheet-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    @Test
    fun `目录_浅色`() = dump("light-list", openSearch = false)

    @Test
    @Config(qualifiers = "zh-w393dp-h852dp-night-xxhdpi")
    fun `目录_深色`() = dump("dark-list", openSearch = false)
}
