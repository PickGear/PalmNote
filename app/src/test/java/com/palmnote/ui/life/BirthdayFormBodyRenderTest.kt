package com.palmnote.ui.life

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.palmnote.domain.model.FieldConfig
import com.palmnote.domain.model.FieldType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 生日编辑页（[BirthdayFormBody]）的离屏渲染 + 交互核对（每轮 UI 改动须离屏渲染，惯例同
 * LifeStatsFieldStatsCardRenderTest）。宿主用**记录型**实现：写入落 map，可直接断言落值。
 * 注意：宿主写 map 不会回灌 state（state 是不可变快照），跨交互的断言各自以**原始 state** 为基线。
 *
 * 钉住的契约：
 * - 骨架：hero / 关系卡 / 提醒卡（提前量 + 全局时刻）/ 更多信息四宫格**常驻不折叠**；
 * - 关系：主页面**不铺预设 chips**（chips 只在选择框里），选择框含**自定义输入**；
 * - 礼物：全局 CHECKLIST 载荷渲染 + 每条带删除按钮，勾选/删除都走 updateValue；
 * - 头像：已有头像时「移除头像」可见，点击落空值（清键口径）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "zh")
class BirthdayFormBodyRenderTest {

    @get:Rule
    val compose = createComposeRule()

    // SnapshotStateMap：updateValue 写入会触发重组——落行/勾选后的 UI 反馈也能断言
    private val saved = androidx.compose.runtime.mutableStateMapOf<String, String>()
    private val host = object : FieldFormHost {
        override fun updateValue(key: String, value: String) { saved[key] = value }
        override fun importTrack(context: Context, uri: Uri, fieldKey: String) = Unit
    }

    private fun birthdayFields() = listOf(
        FieldConfig("date", "日期", FieldType.DATE, required = true, showInCard = true, showInDetail = false, sortOrder = 1),
        FieldConfig("reminder", "提醒", FieldType.BOOLEAN, defaultValue = "true", showInCard = true, showInDetail = false, sortOrder = 2),
        FieldConfig(
            "relation", "关系", FieldType.SELECT,
            options = listOf("家人", "亲戚", "朋友", "同学", "同事", "其他"), showInCard = true, sortOrder = 3
        ),
        FieldConfig("advanceDays", "提前提醒", FieldType.NUMBER, unit = "天", min = 0.0, max = 30.0, showInDetail = false, sortOrder = 4),
        FieldConfig("gifts", "礼物", FieldType.CHECKLIST, sortOrder = 5),
        FieldConfig("person", "人物", FieldType.PERSON, showInDetail = false, sortOrder = 6),
        FieldConfig("avatar", "头像", FieldType.IMAGE, showInDetail = false, sortOrder = 7),
        FieldConfig("lunar", "按农历重复", FieldType.BOOLEAN, showInDetail = false, sortOrder = 8),
        FieldConfig("note", "备注", FieldType.TEXT, sortOrder = 9)
    )

    private fun state(values: Map<String, String>) = CreateRecordUiState(
        templateName = "生日",
        templateIcon = "cake",
        templateColor = "#EC407A",
        fields = birthdayFields(),
        values = values
    )

    private fun setContent(values: Map<String, String> = emptyMap()) {
        saved.clear()
        saved.putAll(values)
        compose.setContent {
            MaterialTheme {
                BirthdayFormBody(
                    state = state(saved),
                    host = host,
                    accent = Color(0xFFEC407A),
                    onSetReminderTime = { _, _ -> }
                )
            }
        }
    }

    @Test
    fun `空表单骨架全渲染且主页面不铺预设chips`() {
        setContent()
        listOf(
            "添加联系人", "选择日期", "关系", "提醒我", "当天提醒", "09:00", "更多信息",
            "礼物", "生日照片", "农历重复", "备注"
        ).forEach { label -> compose.onNodeWithText(label).assertExists() }
        // 预设 chips 只存在于选择框，主页面不出现（对稿 2026-11-13 定案）
        compose.onNodeWithText("家人").assertDoesNotExist()
    }

    @Test
    fun `有值状态渲染巨字日期 人名 关系胶囊与提前量`() {
        setContent(
            mapOf(
                "date" to "2026-05-20",
                "person" to "妈妈",
                "relation" to "家人",
                "advanceDays" to "3"
            )
        )
        compose.onNodeWithText("5月20日").assertExists()
        compose.onNodeWithText("妈妈").assertExists()
        compose.onNodeWithText("家人").assertExists()
        compose.onNodeWithText("提前 3 天").assertExists()
    }

    @Test
    fun `关系选择框含预设chips_点选即落键`() {
        setContent(mapOf("relation" to "家人"))
        compose.onNodeWithText("关系").performClick()
        compose.onNodeWithText("自定义关系…").assertExists()
        compose.onNodeWithText("同事").performClick()
        assertEquals("同事", saved["relation"])
    }

    @Test
    fun `关系自定义输入落键`() {
        setContent(mapOf("relation" to "家人"))
        compose.onNodeWithText("关系").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("邻居")
        compose.onNodeWithText("保存").performClick()
        assertEquals("邻居", saved["relation"])
    }

    @Test
    fun `礼物清单渲染载荷且勾选走updateValue`() {
        setContent(
            mapOf(
                "gifts" to """{"items":[{"text":"丝巾","done":false},{"text":"按摩仪","done":true}]}"""
            )
        )
        // 宫格卡在首屏外：performClick 按坐标注入会打在窗口外，语义直发不依赖坐标
        compose.onNodeWithText("礼物").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("丝巾").assertExists()
        compose.onNodeWithText("按摩仪").assertExists()
        // 每条礼物的配图由内嵌 ImageGridPicker 管理（槽位删除 cd = 关闭）
        assertEquals(2, compose.onAllNodesWithContentDescription("删除项目", useUnmergedTree = true).fetchSemanticsNodes().size)
        // 勾选丝巾 → 全量载荷更新（全局 CHECKLIST 编解码，带 v 版本字段）；行在首屏外，语义直发不依赖坐标
        compose.onNodeWithText("丝巾").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            """{"items":[{"text":"丝巾","done":true},{"text":"按摩仪","done":true}],"v":1}""",
            saved["gifts"]
        )
    }

    @Test
    fun `礼物删除以原始state为基线`() {
        setContent(
            mapOf(
                "gifts" to """{"items":[{"text":"丝巾","done":false},{"text":"按摩仪","done":true}]}"""
            )
        )
        compose.onNodeWithText("礼物").performSemanticsAction(SemanticsActions.OnClick)
        // 删第二条（按摩仪）→ 剩丝巾原勾选态；unmerged 树定位真实 IconButton 节点
        compose.onAllNodesWithContentDescription("删除项目", useUnmergedTree = true)[1]
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("""{"items":[{"text":"丝巾","done":false}],"v":1}""", saved["gifts"])
    }

    @Test
    fun `礼物勾选与删除保留配图`() {
        setContent(
            mapOf(
                "gifts" to """{"items":[{"text":"丝巾","done":false,"photos":["/data/x.jpg"]}],"v":1}"""
            )
        )
        compose.onNodeWithText("礼物").performSemanticsAction(SemanticsActions.OnClick)
        // 勾选带图行 → photos 数组保留（copy 语义）
        compose.onNodeWithText("丝巾").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            """{"items":[{"text":"丝巾","done":true,"photos":["/data/x.jpg"]}],"v":1}""",
            saved["gifts"]
        )
        // 行首出配图缩略图（cd = 礼物名）
        compose.onNodeWithContentDescription("丝巾").assertExists()
    }

    @Test
    fun `礼物空状态也有配图入口_暂存照片随名字落行`() {
        // 回归钉子（2026-11-17 真机）：空状态只有「添加项目」输入框、配图零入口——
        // 暂存网格必须常驻在添加行上方，与每条礼物的网格同一组件
        setContent()
        compose.onNodeWithText("礼物").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("新礼物的配图，可与名字一起添加").assertExists()
        // 暂存网格标身份：与每条礼物的网格同款，不标会和最后一行的网格混淆
        compose.onNodeWithText("新礼物").assertExists()
        compose.onNodeWithContentDescription("拍照").assertExists()
        assertEquals(3, compose.onAllNodesWithText("上传").fetchSemanticsNodes().size)
        // 名字落行（暂存照片在 Robolectric 无法经系统选择器注入，以空配图钉落行路径）
        compose.onNode(hasSetTextAction()).performTextInput("丝巾")
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals("""{"items":[{"text":"丝巾","done":false}],"v":1}""", saved["gifts"])
        // 成行后暂存网格清空复位：新行的网格 + 暂存网格 = 6 个空槽
        assertEquals(6, compose.onAllNodesWithText("上传").fetchSemanticsNodes().size)
    }

    @Test
    fun `已有头像时徽标弹更换与移除_移除落空值`() {
        setContent(mapOf("avatar" to serializePhotos(listOf(LifePhoto("content://media/x")))))
        compose.onNodeWithContentDescription("头像").performClick()
        compose.onNodeWithText("更换头像").assertExists()
        compose.onNodeWithText("移除头像").performClick()
        assertEquals("", saved["avatar"])
    }

    @Test
    fun `生日照片编辑器渲染与删除_独立于头像字段`() {
        setContent(
            mapOf(
                "photos" to serializePhotos(listOf(LifePhoto("content://a"), LifePhoto("content://b")))
            )
        )
        compose.onNodeWithText("生日照片").performSemanticsAction(SemanticsActions.OnClick)
        // ImageGridPicker 的槽位删除按钮 cd = R.string.close（merged 树上 OnClick 与 cd 同节点）
        assertEquals(2, compose.onAllNodesWithContentDescription("关闭").fetchSemanticsNodes().size)
        // 删第二张 → 剩第一张；photos 与 avatar 是两个字段
        compose.onAllNodesWithContentDescription("关闭")[1].performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(serializePhotos(listOf(LifePhoto("content://a"))), saved["photos"])
    }
}
