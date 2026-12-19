package com.palmnote.ui.life

/** 滑动待确认动作（左滑删除 / 右滑完成或取消完成）。 */
internal sealed interface PendingSwipe {
    data class Delete(val itemId: Long) : PendingSwipe
    data class Complete(val itemId: Long, val toCompleted: Boolean) : PendingSwipe
}
