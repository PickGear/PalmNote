package com.palmnote.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.theme.TypeScale
import java.time.LocalDate

/**
 * 表单视觉件统一口径（账本 / 分类 / 预设分类 / 物品表单共用）：
 *
 * - 字段标签：11sp，放在**输入框上方**，不再用 M3 描边悬浮标签（那套在弹层里显得又旧又散）；
 * - 输入框：12dp 圆角、44dp 高、surfaceVariant 50% 浅底，聚焦描边用主题主色（140ms 渐变）；
 * - 色板：8 列 × 3 行，选中 = 主色外圈 + 白/深色对勾，缩放回弹；下方一行十六进制自定义色值；
 * - 预览卡：取当前强调色的 8% 淡底 + 16% 细边，颜色切换时底色/描边/徽标同步渐变（220ms）；
 * - 主按钮：48dp 高、12dp 圆角、主题主色实底 + 主题 onPrimary 图标与加粗文字；
 * - 按压反馈：统一用按压缩放（spring），不使用灰色波纹。
 */

/** 表单字段上方的小标签：11sp onSurfaceVariant，可带 12dp 前置小图标。 */
@Composable
fun FormFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = TypeScale.note,
                lineHeight = 15.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 浅底填充式输入框：12dp 圆角、44dp 高、surfaceVariant 50% 底，聚焦时描边渐变为主题主色。
 *
 * @param leading 贴在输入框左侧的内容（如货币符号）；自带头部间距
 * @param trailing 贴在右侧的内容（如清除按钮、日历图标）
 * @param minHeight 单行高度；多行时作为最小高度
 */
@Composable
fun FormInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minHeight: Dp = 44.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    horizontalPadding: Dp = 12.dp
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val borderColor by animateColorAsState(
        targetValue = when {
            error != null -> MaterialTheme.colorScheme.error
            focused -> MaterialTheme.colorScheme.primary
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "form_field_border"
    )
    Column(modifier = modifier) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (singleLine) Modifier.height(minHeight)
                        else Modifier.heightIn(min = minHeight)
                    )
                    .padding(
                        horizontal = horizontalPadding,
                        vertical = if (singleLine) 0.dp else 9.dp
                    ),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
            ) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(8.dp))
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = textStyle.copy(
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                            ),
                            maxLines = if (singleLine) 1 else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                                else Modifier
                            )
                            .onFocusChanged { focused = it.isFocused },
                        enabled = enabled,
                        singleLine = singleLine,
                        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        interactionSource = interactionSource
                    )
                }
                if (trailing != null) {
                    Spacer(Modifier.width(6.dp))
                    trailing()
                }
            }
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
        }
    }
}

/**
 * 填充式日期选择框：外观与 [FormInputField] 完全一致（44dp 高、12dp 圆角、浅底），
 * 点击整块弹出日期选择器；未选时显示 placeholder（比普通输入框占位更浅）。
 */
@Composable
fun FormDateField(
    selectedDate: Long?,
    onDateSelected: (Long) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    trailingIcon: ImageVector = Icons.Outlined.CalendarMonth,
    minHeight: Dp = 44.dp,
    trailingIconSize: Dp = 16.dp,
    horizontalPadding: Dp = 12.dp
) {
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = { showPicker = true },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        interactionSource = source,
        modifier = modifier.fillMaxWidth().height(minHeight)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedDate?.let { DateUtils.formatDisplayYearDate(context, it) } ?: placeholder,
                style = textStyle.copy(
                    fontWeight = if (selectedDate != null) textStyle.fontWeight else FontWeight.Normal
                ),
                color = if (selectedDate != null) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier.size(trailingIconSize)
            )
        }
    }
    if (showPicker) {
        val initialDate = selectedDate
            ?: LocalDate.now().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        DatePickerFieldDialog(
            initialDate = initialDate,
            onDateSelected = onDateSelected,
            onDismiss = { showPicker = false }
        )
    }
}

/**
 * 调色板 + 自定义色值：8 列 × N 行色块，选中态为「主色外圈 + 对勾 + 轻缩放」；
 * 下方一行十六进制输入与颜色预览格（输入满 6 位立即生效，点预览格也生效）。
 */
@Composable
fun ColorPalettePicker(
    selectedColor: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    presets: List<String> = PRESET_COLOR_HEXES
) {
    val normalizedSelected = selectedColor.uppercase().let { if (it.startsWith("#")) it else "#$it" }
    val columns = 8
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            presets.chunked(columns).forEach { rowHexes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowHexes.forEach { hex ->
                        ColorSwatch(
                            hex = hex,
                            selected = normalizedSelected == hex.uppercase(),
                            onClick = { onColorSelected(hex) }
                        )
                    }
                    // 未满一行时用等宽占位补齐，与满行保持同样的分布
                    repeat(columns - rowHexes.size) {
                        Spacer(Modifier.size(30.dp))
                    }
                }
            }
        }

        val selectedHexBody = normalizedSelected.removePrefix("#")
        var hexInput by remember(normalizedSelected) { mutableStateOf(selectedHexBody) }
        val previewValid = hexInput.length == 6
        val previewColor = if (previewValid) "#$hexInput".toComposeColor(Color.Gray)
        else MaterialTheme.colorScheme.surfaceVariant

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FormInputField(
                value = hexInput,
                onValueChange = { raw ->
                    val filtered = raw
                        .filter { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }
                        .take(6)
                        .uppercase()
                    hexInput = filtered
                    if (filtered.length == 6) onColorSelected("#$filtered")
                },
                placeholder = "自定义色值",
                modifier = Modifier.weight(1f),
                leading = {
                    Text(
                        text = "#",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            val isApplied = previewValid && normalizedSelected == "#$hexInput"
            Surface(
                onClick = { if (previewValid) onColorSelected("#$hexInput") },
                enabled = previewValid,
                shape = RoundedCornerShape(12.dp),
                color = previewColor,
                border = BorderStroke(
                    width = if (isApplied) 2.dp else 1.dp,
                    color = if (isApplied) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isApplied) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = if (previewColor.luminance() > 0.55f) Color(0xFF1C1B1F) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    hex: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val color = hex.toComposeColor(Color.Gray)
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 620f),
        label = "color_swatch_scale"
    )
    Box(
        modifier = Modifier
            .size(30.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(if (selected) 10.dp else 9.dp))
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .padding(if (selected) 2.5.dp else 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(if (selected) 7.5.dp else 9.dp))
                    .background(color)
                    .border(
                        width = 1.dp,
                        color = Color.Black.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(if (selected) 7.5.dp else 9.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = if (color.luminance() > 0.55f) Color(0xFF1C1B1F) else Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * 实时预览卡：取强调色 8% 淡底 + 16% 细边，颜色变化时底色 / 描边 / 徽标同步渐变，
 * 让「选颜色」这件事当场可见。左侧徽标与右侧尾注都拿到当前（已渐变的）强调色。
 *
 * @param titlePlaceholder true 时标题用占位灰，表示还没填名称
 */
@Composable
fun IdentityPreviewCard(
    accent: Color,
    title: String,
    modifier: Modifier = Modifier,
    titlePlaceholder: Boolean = false,
    subtitle: String? = null,
    badge: @Composable (Color) -> Unit,
    trailing: (@Composable (Color) -> Unit)? = null
) {
    val animatedAccent by animateColorAsState(
        targetValue = accent,
        animationSpec = tween(220),
        label = "identity_preview_accent"
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = animatedAccent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.16f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            badge(animatedAccent)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (titlePlaceholder) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing(animatedAccent)
            }
        }
    }
}

/** 预览卡右侧的小胶囊（强调色 14% 淡底 + 同色字）。 */
@Composable
fun PreviewChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = TypeScale.chip),
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1
        )
    }
}

/**
 * 表单主按钮：48dp 高、12dp 圆角、主题主色实底 + onPrimary 图标/文字（加粗）。
 * 支持加载态（转圈）与禁用态（沿用 M3 禁用配色）。
 */
@Composable
fun FormSaveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    showCheck: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = contentColor,
                strokeWidth = 2.dp
            )
        } else {
            if (showCheck) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 表单次按钮：与主按钮同高同圆角的浅底实心按钮（用于「重置默认」等并排动作）。 */
@Composable
fun FormTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 按压缩放反馈（spring 回弹），替代灰色波纹：
 * 搭配 `indication = null` 的 clickable 使用，按下时整体轻缩到 [pressedScale]。
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
