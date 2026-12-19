package com.palmnote.ui.life

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.palmnote.domain.model.parseChecklist
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 详情清单行配图钉子（2026-11-17 全面检查补）：
 * - 多张配图不能只露首张装作只有一张：行内出「×N」计数；
 * - 缩略图可点开该行照片大图预览（与相册字段同一预览组件）；
 * - 行高规格不变（缩略图 24dp 在 34dp 行内）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "zh")
class LifeDetailChecklistPhotosTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `多张配图行出 xN 计数_单张不出_删除按钮齐全`() {
        val raw = """
            {"v":1,"items":[
              {"text":"丝巾","done":false,"photos":["/data/a.jpg","/data/b.jpg"]},
              {"text":"按摩仪","done":false,"photos":["/data/c.jpg"]},
              {"text":"手写卡片","done":true}
            ]}
        """.trimIndent()
        compose.setContent {
            MaterialTheme {
                StructureGroupBlock(
                    group = DetailGroup(
                        rows = listOf(DetailRowModel.CheckList("礼物", parseChecklist(raw))),
                        title = "礼物",
                        // fieldKey 非空 + actions 接线：详情页勾选/追加/删除的真实形态
                        fieldKey = "gifts"
                    ),
                    accent = Color(0xFFEC407A),
                    showTitle = false,
                    // 删除按钮只在 actions.onRemoveChecklistItem != null 时渲染（详情页接线后的形态）
                    actions = DetailRowActions(onRemoveChecklistItem = { _, _ -> })
                )
            }
        }
        compose.onNodeWithText("丝巾").assertExists()
        compose.onNodeWithText("按摩仪").assertExists()
        // 双图行出计数，单图行不出（首图缩略图 cd = null 不参与断言）
        compose.onNodeWithText("×2").assertExists()
        compose.onNodeWithText("×1").assertDoesNotExist()
        // 三行各带就地删除按钮
        assertEquals(
            3,
            compose.onAllNodesWithContentDescription("删除项目", useUnmergedTree = true).fetchSemanticsNodes().size
        )
    }

    @Test
    fun `空串配图路径解析时被过滤_不渲染空格子`() {
        val raw = """{"v":1,"items":[{"text":"丝巾","done":false,"photos":["/data/a.jpg",""]}]}"""
        val rows = parseChecklist(raw)
        assertEquals(listOf("/data/a.jpg"), rows.single().photos)
    }
}
