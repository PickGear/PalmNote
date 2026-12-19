package com.palmnote.ui.dashboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡片管理开关的翻转口径：预算卡从「配置 × 提醒偏好」起翻，其余卡片只看配置。 */
class NextCardVisibilityTest {

    @Test
    fun `预算卡在配置开着但提醒关着时一次点击即打开`() {
        // 老用户在设置页关过「预算提醒」：面板开关显示为关，点一下必须变开
        assertTrue(nextCardVisibility(visible = true, reminderEnabled = false))
    }

    @Test
    fun `预算卡在两个来源都开着时点一下关闭`() {
        assertFalse(nextCardVisibility(visible = true, reminderEnabled = true))
    }

    @Test
    fun `预算卡两个来源都关着时点一下打开`() {
        assertTrue(nextCardVisibility(visible = false, reminderEnabled = false))
    }

    @Test
    fun `其余卡片只翻转配置`() {
        assertFalse(nextCardVisibility(visible = true))
        assertTrue(nextCardVisibility(visible = false))
    }
}
