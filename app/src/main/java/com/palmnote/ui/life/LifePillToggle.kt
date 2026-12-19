package com.palmnote.ui.life

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.palmnote.ui.theme.TypeScale

/**
 * 房内风格的**分段切换**：胶囊轨道 + 选中侧**主色实心圆片**。
 *
 * ## 为什么抽出来（这一处就是"不精致"的来源）
 *
 * 这个形态原本只活在月历头部（旧月历组件已移除），
 * 于是别处遇到"两个选项二选一"时各写各的：月度回顾用了 Material 的 `SegmentedButton`
 * （**带对勾 + 描边**），我新加的金额弹层也跟着用了它 —— **同一 App 里两种分段控件**，
 * 并排看就露怯。现在统一到这一处：
 *
 * | 位置 | 选项 | 强调色的呈现 |
 * |---|---|---|
 * | 月历头部 | 周 / 月 | [PillTint] 品牌橙（实心橙片 + 白字） |
 * | 金额弹层 | 增加 / 减少 | [PillTint] 主题主色 |
 * | 月度回顾 | 上月 / 去年 | [PillTint] 主题主色 |
 *
 * 尺寸对齐全仓其他紧凑分段控件（不套 Material 的 48dp 最小触控尺寸）：
 * 隧道贴合按钮 —— 轨道高 26dp = 选中片 22dp + 上下各 2dp 内衬，不是把一片 22dp
 * 的按钮悬在 40dp 的灰垫子中间（旧实现 `padding(vertical = 9.dp)` 就是这个问题，
 * 用户 2026-12-13 指出「轨道形状要贴合按钮」）。
 */
@Composable
internal fun PillToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentDescriptions: List<String> = emptyList(),
    /** 选中片高度：默认 22dp（月历头部与标题同行的紧凑档）；整页级开关传更大值。 */
    optionHeight: Dp = PILL_OPTION_HEIGHT,
    /** 单个选项的左右内边距。 */
    optionHorizontalPadding: Dp = PILL_OPTION_H_PADDING,
    /** 选项字号。 */
    labelFontSize: TextUnit = TypeScale.labelM,
    /**
     * 强调色：选中片实心铺底、文字取 `onPrimary`。默认主题主色（生活页各处）；
     * 账单日历的「周 | 月」传品牌橙，与日历里选中的橙色圆同色阶。
     */
    tint: PillTint = PillTint(MaterialTheme.colorScheme.primary)
) {
    val metrics = PillOptionMetrics(
        optionHeight = optionHeight,
        optionHorizontalPadding = optionHorizontalPadding,
        labelFontSize = labelFontSize,
        tint = tint
    )
    val textMeasurer = rememberTextMeasurer()
    val measureStyle = LocalTextStyle.current.copy(
        fontSize = labelFontSize,
        fontWeight = FontWeight.Bold
    )
    val maxTextWidthPx = options.maxOfOrNull { label ->
        textMeasurer.measure(text = label, style = measureStyle).size.width
    } ?: 0
    val tabWidth = with(LocalDensity.current) { maxTextWidthPx.toDp() } + optionHorizontalPadding * 2
    val activeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val pillOffset by animateDpAsState(
        targetValue = (tabWidth + PILL_OPTION_GAP) * activeIndex,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "pill_toggle_pill"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            // 轨道只比按钮大一圈：上下各 2dp（旧值 9dp → 轨道 40dp，按钮 22dp，
            // 中间那 18dp 灰边让分段控件看着像「灰垫子 + 一颗小药片」）。
            .padding(vertical = 2.dp, horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .size(width = tabWidth, height = optionHeight)
                .clip(CircleShape)
                .background(metrics.selectedFill())
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(PILL_OPTION_GAP),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                PillToggleOption(
                    label = label,
                    selected = index == activeIndex,
                    contentDescription = contentDescriptions.getOrNull(index) ?: label,
                    onClick = { onSelect(index) },
                    metrics = metrics,
                    width = tabWidth
                )
            }
        }
    }
}

/**
 * 分段控件的强调色：中性浅灰轨道 + 选中侧实心片 + 反白文字。
 *
 * 2026-12-14 用户要求账单「周 | 月」改成橙色，此前那套「淡橙片 + 深橙字」的 Soft 皮
 * 随之删除——淡橙 #FFE5D5 压在灰轨道上看着发米，橙味不够。现在只有这一种呈现。
 */
internal data class PillTint(
    val color: Color,
    /**
     * 选中片上的文字色；null = 跟随主题 `onPrimary`。
     *
     * 固定色片（如品牌橙）两套主题下都该压白字：暗色主题的 `onPrimary` 是黑，压深橙会发闷。
     */
    val labelColor: Color? = null
)

/** 一个选项的尺寸与配色。打包传给子组件，避免 `PillToggleOption` 的参数列表继续膨胀。 */
private data class PillOptionMetrics(
    val optionHeight: Dp,
    val optionHorizontalPadding: Dp,
    val labelFontSize: TextUnit,
    val tint: PillTint
)

@Composable
private fun PillToggleOption(
    label: String,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    metrics: PillOptionMetrics,
    width: Dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "pill_toggle_press"
    )
    Box(
        modifier = Modifier
            .size(width = width, height = metrics.optionHeight)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = metrics.labelFontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = metrics.labelColor(selected),
            maxLines = 1
        )
    }
}

/** 选中片底色（未选中由调用处传 Transparent，不在此分支）。 */
private fun PillOptionMetrics.selectedFill(): Color = tint.color

/** 选项文字色：未选中取中性灰；选中压在强调色实心片上，取调用方指定色或 `onPrimary`。 */
@Composable
private fun PillOptionMetrics.labelColor(selected: Boolean): Color {
    if (!selected) return MaterialTheme.colorScheme.onSurfaceVariant
    return tint.labelColor ?: MaterialTheme.colorScheme.onPrimary
}

/** 选中片高度：与标题 / 年月同属一行，贴近设计稿 26px 胶囊的观感。 */
private val PILL_OPTION_HEIGHT = 22.dp

/** 单个选项的左右内边距：控制胶囊总宽，避免同一行里压过相邻文字。 */
private val PILL_OPTION_H_PADDING = 10.dp

/** 相邻选项 / 选中片与轨道内壁的间距：与账户管理视图切换同款。 */
private val PILL_OPTION_GAP = 2.dp
