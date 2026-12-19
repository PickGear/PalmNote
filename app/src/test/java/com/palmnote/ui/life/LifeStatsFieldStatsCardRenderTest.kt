package com.palmnote.ui.life

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 「字段统计」卡的离屏渲染核对（每轮 UI 改动须离屏渲染，惯例同 HeroMoney3HeightTest）：
 * - 标题与多模板时的「模板名 · 字段名」消歧前缀；
 * - 金额走 money 口径（¥ + 千分位）、数值走 num（千分位）；
 * - 副行「均值 · 次数」。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "zh")
class LifeStatsFieldStatsCardRenderTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `标题 多模板前缀 金额与数值口径全渲染`() {
        val blocks = listOf(
            LifeFieldStatUi(
                templateName = "身体记录", fieldLabel = "体重",
                sumPrimary = true, currency = false,
                primary = 273.4, avg = 68.35, count = 4
            ),
            LifeFieldStatUi(
                templateName = "存钱计划", fieldLabel = "已存金额",
                sumPrimary = true, currency = true,
                primary = 5000.0, avg = 500.0, count = 10
            )
        )
        compose.setContent {
            MaterialTheme { FieldStatsCard(blocks) }
        }
        compose.onNodeWithText("字段统计").assertExists()
        compose.onNodeWithText("身体记录 · 体重").assertExists()
        compose.onNodeWithText("存钱计划 · 已存金额").assertExists()
        compose.onNodeWithText("273.4").assertExists()
        compose.onNodeWithText("¥5,000").assertExists()
    }

    @Test
    fun `单模板时行标签不带模板名前缀`() {
        compose.setContent {
            MaterialTheme {
                FieldStatsCard(
                    listOf(
                        LifeFieldStatUi(
                            templateName = "身体记录", fieldLabel = "体重",
                            sumPrimary = true, currency = false,
                            primary = 273.4, avg = 68.35, count = 4
                        )
                    )
                )
            }
        }
        compose.onNodeWithText("体重").assertExists()
        compose.onNodeWithText("身体记录 · 体重").assertDoesNotExist()
    }
}
