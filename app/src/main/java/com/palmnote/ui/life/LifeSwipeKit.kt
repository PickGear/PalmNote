package com.palmnote.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.palmnote.app.R
import com.palmnote.ui.components.AppDialog

/**
 * 看板滑动操作的共享件：待确认动作 + 二次确认弹窗 + 滑动露出底色。
 *
 * 2026-11-20 v10 首屏改为「点圆点完成、点行进详情」，首页不再用这套；
 * 但**完整清单页（[LifeFullListScreen]）仍在用**，故独立成文件保留，不再挂回 LifeScreen。
 */

/** 滑动误操作防护：删除 / 完成均需二次确认。 */
@Composable
internal fun SwipeConfirmDialog(
    pending: PendingSwipe,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    when (pending) {
        is PendingSwipe.Delete -> SwipeDeleteConfirmDialog(onConfirm, onDismiss)
        is PendingSwipe.Complete -> SwipeCompleteConfirmDialog(pending.toCompleted, onConfirm, onDismiss)
    }
}

@Composable
private fun SwipeDeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.life_detail_delete_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = { Text(stringResource(R.string.life_detail_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.life_detail_delete_confirm),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel))
            }
        }
    )
}

@Composable
private fun SwipeCompleteConfirmDialog(toCompleted: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (toCompleted) {
                        R.string.life_board_swipe_complete_title
                    } else {
                        R.string.life_board_swipe_uncomplete_title
                    }
                ),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                stringResource(
                    if (toCompleted) {
                        R.string.life_board_swipe_complete_message
                    } else {
                        R.string.life_board_swipe_uncomplete_message
                    }
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(
                        if (toCompleted) {
                            R.string.life_board_swipe_complete_confirm
                        } else {
                            R.string.life_board_swipe_uncomplete_confirm
                        }
                    ),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel))
            }
        }
    )
}

/** 滑动时露出的底色（左滑红删 / 右滑绿完成）。未滑动时不画，避免从行间缝隙漏色。 */
@Composable
internal fun SwipeTaskBackground(direction: SwipeToDismissBoxValue) {
    if (direction == SwipeToDismissBoxValue.Settled) return
    val deleting = direction == SwipeToDismissBoxValue.EndToStart
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (deleting) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
            )
            .padding(horizontal = 16.dp),
        contentAlignment = if (deleting) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Icon(
            if (deleting) Icons.Outlined.Delete else Icons.Outlined.CheckCircle,
            stringResource(
                if (deleting) {
                    R.string.life_detail_delete_confirm
                } else {
                    R.string.life_item_toggle_complete
                }
            ),
            tint = if (deleting) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            }
        )
    }
}
