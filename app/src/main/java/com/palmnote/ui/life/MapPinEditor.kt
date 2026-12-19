package com.palmnote.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.palmnote.app.R
import com.palmnote.domain.model.MapModel
import com.palmnote.domain.model.MapPin
import com.palmnote.ui.theme.Spacing
import kotlin.math.roundToInt

/**
 * MAP 底图钉点（P6）：底图是**用户自带图片**（`underlay` = content:// URI），钉点是
 * **图面相对坐标**（0..1，左上原点）——不涉任何地图数据、界线绘制或网络（§14.5 红线）。
 *
 * - [MapPinEditor] 创建/编辑侧：点图加钉、拖动挪位、点钉改标（载荷全量回写，路线/轨迹不受影响）；
 * - [MapPinBoard] 详情侧只读展示；底图加载失败回落为**钉点清单**（诚实降级，不画替代地图）。
 */
private val PIN_CHIP_SHAPE = RoundedCornerShape(50)

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

/** 编辑器：底图 + 可拖拽钉点。[onModelChange] 回传**全量** MapModel（本编辑器只动 pins）。 */
@Composable
fun MapPinEditor(
    model: MapModel,
    accent: Color,
    onModelChange: (MapModel) -> Unit
) {
    var containerPx by remember { mutableStateOf(IntSize.Zero) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingLabel by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .onSizeChanged { containerPx = it }
            .pointerInput(model.underlay, model.pins.size) {
                // 空白处点按 = 在该处加一枚无标注钉点，并立即打开标注对话框
                detectTapGestures { pos ->
                    if (containerPx == IntSize.Zero) return@detectTapGestures
                    val pin = MapPin(
                        x = clamp01(pos.x / containerPx.width),
                        y = clamp01(pos.y / containerPx.height)
                    )
                    editingIndex = model.pins.size
                    editingLabel = ""
                    onModelChange(model.copy(pins = model.pins + pin))
                }
            }
    ) {
        AsyncImage(
            model = model.underlay.orEmpty(),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth()
        )
        PinLayer(model, accent, containerPx, onModelChange, onPinTap = { i, label ->
            editingIndex = i
            editingLabel = label
        })
    }

    val idx = editingIndex
    if (idx != null && idx < model.pins.size) {
        PinLabelDialog(
            initial = editingLabel,
            onConfirm = { label ->
                val updated = model.pins.toMutableList()
                updated[idx] = updated[idx].copy(label = label)
                onModelChange(model.copy(pins = updated))
                editingIndex = null
            },
            onDelete = {
                onModelChange(model.copy(pins = model.pins.filterIndexed { i, _ -> i != idx }))
                editingIndex = null
            },
            onDismiss = { editingIndex = null }
        )
    }
}

/** 钉点层：逐枚渲染可拖拽钉点（坐标/回写都经 [MapPinEditor] 的全量模型）。 */
@Composable
private fun PinLayer(
    model: MapModel,
    accent: Color,
    containerPx: IntSize,
    onModelChange: (MapModel) -> Unit,
    onPinTap: (Int, String) -> Unit
) {
    model.pins.forEachIndexed { index, pin ->
        PinHandle(
            pin = pin,
            index = index,
            accent = accent,
            containerPx = containerPx,
            onMove = { x, y ->
                val moved = model.pins.toMutableList()
                moved[index] = pin.copy(x = x, y = y)
                onModelChange(model.copy(pins = moved))
            },
            onTap = { onPinTap(index, pin.label) }
        )
    }
}
/** 单枚钉点：chip 锚在图面 (x,y)（自身尺寸对半回退居中）；拖动挪位、点按编辑。 */
@Composable
private fun PinHandle(
    pin: MapPin,
    index: Int,
    accent: Color,
    containerPx: IntSize,
    onMove: (Float, Float) -> Unit,
    onTap: () -> Unit
) {
    // 拖拽回调里读「最新一帧」的钉点坐标：pointerInput 只 key 在 index 上，
    // 拖动引发的重组不会重启手势（key 放坐标会在拖动中途打断手势——经典坑）。
    val current by rememberUpdatedState(pin)
    val w = containerPx.width.coerceAtLeast(1).toFloat()
    val h = containerPx.height.coerceAtLeast(1).toFloat()

    Box(
        modifier = Modifier
            .offset { IntOffset((pin.x * w).roundToInt(), (pin.y * h).roundToInt()) }
            .graphicsLayer {
                // chip 中心对准锚点：按自身实测尺寸回退一半
                translationX = -size.width / 2f
                translationY = -size.height / 2f
            }
            .pointerInput(index) {
                detectDragGestures { change, amount ->
                    change.consume()
                    onMove(clamp01(current.x + amount.x / w), clamp01(current.y + amount.y / h))
                }
            }
            .pointerInput(index) {
                detectTapGestures { onTap() }
            }
            // 48dp 最小触控区：此前钉点可点区域仅 ~18dp，且误点空白即加钉（不可撤销）。
            // minimumInteractiveComponentSize 保证手势热区，视觉圆点尺寸不变。
            .minimumInteractiveComponentSize()
            .padding(2.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(accent, CircleShape)
            )
            if (pin.label.isNotBlank()) {
                Text(
                    text = pin.label,
                    fontSize = 11.sp,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .background(accent.copy(alpha = 0.85f), PIN_CHIP_SHAPE)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * 详情侧钉点板：底图 + 只读钉点。底图不可加载时回落为**钉点清单**（文字列点），
 * 不画任何替代地图（§14.5 红线：不存在自绘行政界线/路网/水系）。
 */
@Composable
fun MapPinBoard(model: MapModel, accent: Color) {
    if (model.underlay.isNullOrBlank()) return
    var imageFailed by remember { mutableStateOf(false) }
    var containerPx by remember { mutableStateOf(IntSize.Zero) }
    val w = containerPx.width.coerceAtLeast(1).toFloat()
    val h = containerPx.height.coerceAtLeast(1).toFloat()

    if (imageFailed) {
        PinListFallback(model.pins)
        return
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .onSizeChanged { containerPx = it }
    ) {
        AsyncImage(
            model = model.underlay.orEmpty(),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            onError = { imageFailed = true },
            modifier = Modifier.fillMaxWidth()
        )
        model.pins.forEach { pin ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((pin.x * w).roundToInt(), (pin.y * h).roundToInt()) }
                    .graphicsLayer {
                        translationX = -size.width / 2f
                        translationY = -size.height / 2f
                    }
            ) {
                Box(
                    modifier = Modifier
                        .background(accent.copy(alpha = 0.9f), PIN_CHIP_SHAPE)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = pin.label.ifBlank { "●" },
                        fontSize = 11.sp,
                        color = Color.White
                    )
                }
            }
        }
        if (model.pins.isEmpty()) {
            PinsEmptyHint(Modifier.align(Alignment.BottomStart))
        }
    }
}

/** 详情板空态：图上无钉点时给操作提示（半透明浮层，不挡内容主体）。 */
@Composable
private fun PinsEmptyHint(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.life_map_pins_hint),
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(Spacing.xs)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** 底图加载失败时的诚实降级：钉点清单（可数的真实信息），绝不画替代地图。 */
@Composable
private fun PinListFallback(pins: List<MapPin>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(Spacing.md)
    ) {
        pins.forEach { pin ->
            Text(
                text = "• " + pin.label.ifBlank { stringResource(R.string.life_map_pin_unlabeled) },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    }
}

/** 钉点标注对话框：确认改标 / 删除钉点。 */
@Composable
private fun PinLabelDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.life_map_pin_label)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }) {
                Text(stringResource(R.string.life_map_pin_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) { Text(stringResource(R.string.life_map_pin_delete)) }
        }
    )
}
