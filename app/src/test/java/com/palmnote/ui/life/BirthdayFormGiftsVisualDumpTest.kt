package com.palmnote.ui.life

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.palmnote.domain.model.FieldConfig
import com.palmnote.domain.model.FieldType
import com.palmnote.domain.model.parseChecklist
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 礼物区**视觉核对 dump**（打磨期参考，非行为断言；产物进 build/reports/ 不入库）。
 *
 * - captureToImage 在 Robolectric 下超时，走 decorView.draw(Canvas)；NATIVE 让文字真画。
 * - **必须包 PinkPageTheme + LifePinkSystemBarsEffect**：否则画出来是白底灰卡，
 *   不是真机上的粉稿（深色压浅色的定案也靠 night 变体核对）。
 * - 表单体无自带滚动容器，scroll 步骤必炸——字段精简后直接画。
 * - night 变体应与 light **像素级同观感**（粉稿定案：深色主题压浅色 scheme）。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "zh-rCN-w393dp-h1232dp-xxhdpi")
class BirthdayFormGiftsVisualDumpTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val saved = androidx.compose.runtime.mutableStateMapOf<String, String>()
    private val host = object : FieldFormHost {
        override fun updateValue(key: String, value: String) { saved[key] = value }
        override fun importTrack(context: Context, uri: Uri, fieldKey: String) = Unit
    }

    private val accent = Color(0xFFEC407A)

    private fun dump(name: String, values: Map<String, String>, activateGifts: Boolean) {
        saved.clear()
        saved.putAll(values)
        compose.setContent {
            val ambientDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            PinkPageTheme(pink = true, accent = accent) {
                LifePinkSystemBarsEffect(enabled = true, ambientDark = ambientDark)
                BirthdayFormBody(
                    state = CreateRecordUiState(
                        templateName = "生日",
                        templateIcon = "cake",
                        templateColor = "#EC407A",
                        fields = listOf(
                            FieldConfig(
                                "date", "日期", FieldType.DATE,
                                required = true, showInCard = true, showInDetail = false, sortOrder = 1
                            ),
                            FieldConfig("gifts", "礼物", FieldType.CHECKLIST, sortOrder = 5)
                        ),
                        values = saved
                    ),
                    host = host,
                    accent = accent,
                    onSetReminderTime = { _, _ -> }
                )
            }
        }
        if (activateGifts) {
            compose.onNodeWithText("礼物").performSemanticsAction(SemanticsActions.OnClick)
            compose.waitForIdle()
        }
        val view: View = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/gifts-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    private val giftRows = mapOf(
        "gifts" to """{"v":1,"items":[
            {"text":"丝巾","done":false,"photos":["/data/a.jpg","/data/b.jpg"]},
            {"text":"按摩仪","done":true}]}"""
    )

    @Test
    fun `编辑页空状态_浅色`() = dump("edit-pink-empty", emptyMap(), activateGifts = true)

    @Test
    fun `编辑页多行_浅色`() = dump("edit-pink-rows", giftRows, activateGifts = true)

    @Test
    @Config(qualifiers = "zh-rCN-w393dp-h1232dp-night-xxhdpi")
    fun `编辑页多行_深色`() = dump("edit-pink-rows-night", giftRows, activateGifts = true)

    /** 详情清单行（×N 徽标/勾圈/缩略图/删除钮）粉稿观感核对。 */
    private fun dumpDetail(name: String) {
        compose.setContent {
            val ambientDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            PinkPageTheme(pink = true, accent = accent) {
                LifePinkSystemBarsEffect(enabled = true, ambientDark = ambientDark)
                StructureGroupBlock(
                    group = com.palmnote.ui.life.DetailGroup(
                        rows = listOf(
                            DetailRowModel.CheckList("礼物", parseChecklist(giftRows["gifts"]))
                        ),
                        title = "礼物",
                        fieldKey = "gifts"
                    ),
                    accent = accent,
                    showTitle = false,
                    actions = DetailRowActions(
                        onToggleChecklist = { _, _ -> },
                        onAddChecklistItem = { _, _ -> },
                        onRemoveChecklistItem = { _, _ -> }
                    )
                )
            }
        }
        compose.waitForIdle()
        val view: View = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/gifts-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    @Test
    fun `详情清单行_浅色`() = dumpDetail("detail-pink-rows")

    @Test
    @Config(qualifiers = "zh-rCN-w393dp-h1232dp-night-xxhdpi")
    fun `详情清单行_深色`() = dumpDetail("detail-pink-rows-night")

    /** 列表页生日卡（倒计时徽标）观感核对：列表卡与分享卡共用 LifeRecordCard，取数走同款 helper。 */
    private fun dumpListCard(name: String) {
        compose.setContent {
            MaterialTheme {
                val context = androidx.compose.ui.platform.LocalContext.current
                val fieldsConfig = """
                    [{"key":"date","label":"日期","type":"DATE","showInCard":true,"sortOrder":1},
                     {"key":"person","label":"人物","type":"PERSON","showInCard":true,"sortOrder":6},
                     {"key":"gifts","label":"礼物","type":"CHECKLIST","showInCard":false,"sortOrder":5}]
                """.trimIndent()
                val fieldsData =
                    """{"date":"2026-05-20","person":"妈妈","gifts":""" +
                        """"{\"v\":1,\"items\":[{\"text\":\"丝巾\",\"done\":false,\"photos\":[\"/data/a.jpg\"]}]}"}"""
                LifeRecordCard(
                    iconKey = "cake",
                    colorHex = "#EC407A",
                    title = "妈妈",
                    subtitle = "生日",
                    fields = localizedCardFieldValues(context, fieldsConfig, fieldsData, repeatYearly = true),
                    extras = RecordCardExtras(
                        badge = yearlyCountdownDays(fieldsConfig, fieldsData, java.time.LocalDate.now())
                            ?.let { yearlyCountdownLabel(it) }
                    )
                )
            }
        }
        compose.waitForIdle()
        val view: View = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/gifts-$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("DIAG wrote ${out.absolutePath} (${view.width}x${view.height})")
    }

    @Test
    fun `列表生日卡_浅色`() = dumpListCard("list-pink-card")

    @Test
    @Config(qualifiers = "zh-rCN-w393dp-h1232dp-night-xxhdpi")
    fun `列表生日卡_深色`() = dumpListCard("list-pink-card-night")
}
