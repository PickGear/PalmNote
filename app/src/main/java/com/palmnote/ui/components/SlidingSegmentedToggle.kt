package com.palmnote.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 文本分段按钮的单项配置；颜色为空时回落到主题 surface / onSurface。 */
internal data class SlidingSegmentedOption(
    val label: String,
    val indicatorColor: Color? = null,
    val selectedTextColor: Color? = null,
    /** 可选前置图标；给了就在文字左侧渲染，图标色仍由 [iconTint] 独立控制。 */
    val icon: ImageVector? = null,
    val iconTint: Color? = null
)

/** 分段轨道的内衬、项间距与单项垂直内边距。 */
internal data class SlidingSegmentedLayout(
    val trackPadding: Dp = 4.dp,
    val itemSpacing: Dp = 4.dp,
    val itemPaddingVertical: Dp = 10.dp
)

/** 分段按钮的文字样式与选中/未选色。 */
internal data class SlidingSegmentedTypography(
    val textStyle: TextStyle,
    val unselectedTextColor: Color,
    val selectedFontWeight: FontWeight = FontWeight.Bold,
    val unselectedFontWeight: FontWeight = FontWeight.Normal
)

/**
 * 文本分段滑动按钮：与账户管理「视图切换」同款动画——
 * 指示片滑动与宽度/颜色变化用 `tween(220, FastOutSlowInEasing)`，按下缩放用
 * `spring(0.95, dampingRatio = 0.72, stiffness = 560)`。
 */
@Composable
internal fun SlidingSegmentedToggle(
    options: List<SlidingSegmentedOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    trackShape: Shape = MaterialTheme.shapes.medium,
    itemShape: Shape = MaterialTheme.shapes.small,
    layout: SlidingSegmentedLayout = SlidingSegmentedLayout(),
    typography: SlidingSegmentedTypography = SlidingSegmentedTypography(
        textStyle = MaterialTheme.typography.bodyMedium,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
) {
    val activeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val indicatorColor by animateColorAsState(
        targetValue = options.getOrNull(activeIndex)?.indicatorColor ?: MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = SEGMENT_DURATION, easing = FastOutSlowInEasing),
        label = "segmentedIndicatorColor"
    )
    BoxWithConstraints(
        modifier = modifier
            .clip(trackShape)
            .background(trackColor)
    ) {
        val gaps = layout.itemSpacing * (options.size - 1).coerceAtLeast(0)
        val innerWidth = maxWidth - layout.trackPadding * 2 - gaps
        val itemWidth = if (options.isEmpty()) 0.dp else innerWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = (itemWidth + layout.itemSpacing) * activeIndex,
            animationSpec = tween(durationMillis = SEGMENT_DURATION, easing = FastOutSlowInEasing),
            label = "segmentedIndicatorOffset"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(layout.trackPadding)
        ) {
            Box(Modifier.matchParentSize()) {
                SlidingTrackIndicator(
                    indicatorOffset = indicatorOffset,
                    itemWidth = itemWidth,
                    indicatorColor = indicatorColor,
                    itemShape = itemShape
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { index, option ->
                    val selected = index == activeIndex
                    SlidingSegmentItem(
                        label = option.label,
                        icon = option.icon,
                        iconTint = option.iconTint,
                        textColor = if (selected) {
                            option.selectedTextColor ?: MaterialTheme.colorScheme.onSurface
                        } else {
                            typography.unselectedTextColor
                        },
                        fontWeight = if (selected) typography.selectedFontWeight else typography.unselectedFontWeight,
                        typography = typography,
                        itemShape = itemShape,
                        paddingVertical = layout.itemPaddingVertical,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** 多行分段轨道的版式：每行可含不同数量的等宽项，共用同一块滑动指示片。 */
internal data class SlidingSegmentedGridLayout(
    val trackPadding: Dp = 4.dp,
    val itemSpacing: Dp = 4.dp,
    val rowSpacing: Dp = 4.dp,
    val itemHeight: Dp = 46.dp
)

/**
 * 多行滑轨分段选择器：用同一块胶囊指示片在三列/四列等不同分组间滑动，
 * 指示片的位置、宽度与颜色沿用 `tween(220, FastOutSlowInEasing)`；未选中任何项时指示片淡出。
 */
@Composable
internal fun SlidingSegmentedGrid(
    rows: List<List<SlidingSegmentedOption>>,
    selectedRow: Int,
    selectedCol: Int,
    onSelect: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    trackShape: Shape = MaterialTheme.shapes.medium,
    itemShape: Shape = MaterialTheme.shapes.small,
    layout: SlidingSegmentedGridLayout = SlidingSegmentedGridLayout(),
    typography: SlidingSegmentedTypography = SlidingSegmentedTypography(
        textStyle = MaterialTheme.typography.bodyMedium,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
) {
    val hasSelection = selectedRow in rows.indices &&
        selectedCol in rows.getOrNull(selectedRow).orEmpty().indices
    val targetRow = if (hasSelection) selectedRow else 0
    val targetCol = if (hasSelection) selectedCol else 0
    val activeOption = if (hasSelection) rows[targetRow][targetCol] else null
    val indicatorColor by animateColorAsState(
        targetValue = activeOption?.indicatorColor ?: MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = SEGMENT_DURATION, easing = FastOutSlowInEasing),
        label = "segmentedGridIndicatorColor"
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (hasSelection) 1f else 0f,
        animationSpec = tween(durationMillis = SEGMENT_DURATION, easing = FastOutSlowInEasing),
        label = "segmentedGridIndicatorAlpha"
    )
    BoxWithConstraints(
        modifier = modifier
            .clip(trackShape)
            .background(trackColor)
    ) {
        val innerWidth = (maxWidth - layout.trackPadding * 2).coerceAtLeast(0.dp)
        fun itemWidthFor(row: Int): Dp {
            val count = (rows.getOrNull(row)?.size ?: 1).coerceAtLeast(1)
            return ((innerWidth - layout.itemSpacing * (count - 1)) / count).coerceAtLeast(0.dp)
        }
        val indicatorWidth by animateDpAsState(
            targetValue = if (rows.isEmpty()) 0.dp else itemWidthFor(targetRow),
            animationSpec = tween(durationMillis = SEGMENT_DURATION, easing = FastOutSlowInEasing),
            label = "segmentedGridIndicatorWidth"
        )
        val indicatorOffsetX by animateDpAsState(
            targetValue = if (rows.isEmpty()) 0.dp else (itemWidthFor(targetRow) + layout.itemSpacing) * targetCol,
            animationSpec = tween(durationMillis = SEGMENT_DURATION, easing = FastOutSlowInEasing),
            label = "segmentedGridIndicatorX"
        )
        val indicatorOffsetY by animateDpAsState(
            targetValue = if (rows.isEmpty()) 0.dp else (layout.itemHeight + layout.rowSpacing) * targetRow,
            animationSpec = tween(durationMillis = SEGMENT_DURATION, easing = FastOutSlowInEasing),
            label = "segmentedGridIndicatorY"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(layout.trackPadding)
        ) {
            Box(Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .graphicsLayer { alpha = indicatorAlpha }
                        .offset(x = indicatorOffsetX, y = indicatorOffsetY)
                        .width(indicatorWidth)
                        .height(layout.itemHeight)
                        .shadow(2.dp, itemShape, clip = false)
                        .clip(itemShape)
                        .background(indicatorColor)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(layout.rowSpacing)) {
                rows.forEachIndexed { rowIndex, rowOptions ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(layout.itemHeight),
                        horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowOptions.forEachIndexed { colIndex, option ->
                            val selected = hasSelection && rowIndex == selectedRow && colIndex == selectedCol
                            SlidingSegmentItem(
                                label = option.label,
                                icon = option.icon,
                                iconTint = option.iconTint,
                                textColor = if (selected) {
                                    option.selectedTextColor ?: MaterialTheme.colorScheme.onSurface
                                } else {
                                    typography.unselectedTextColor
                                },
                                fontWeight = if (selected) typography.selectedFontWeight else typography.unselectedFontWeight,
                                typography = typography,
                                itemShape = itemShape,
                                paddingVertical = 0.dp,
                                onClick = { onSelect(rowIndex, colIndex) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.SlidingTrackIndicator(
    indicatorOffset: Dp,
    itemWidth: Dp,
    indicatorColor: Color,
    itemShape: Shape
) {
    Box(
        modifier = Modifier
            .align(Alignment.CenterStart)
            .offset(x = indicatorOffset)
            .width(itemWidth)
            .fillMaxHeight()
            .shadow(2.dp, itemShape, clip = false)
            .clip(itemShape)
            .background(indicatorColor)
    )
}

@Composable
private fun SlidingSegmentItem(
    label: String,
    icon: ImageVector?,
    iconTint: Color?,
    textColor: Color,
    fontWeight: FontWeight,
    typography: SlidingSegmentedTypography,
    itemShape: Shape,
    paddingVertical: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "segmentedPress"
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(itemShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = paddingVertical),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint ?: textColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (icon != null) {
                Spacer(Modifier.width(2.dp))
            }
            Text(
                text = label,
                style = typography.textStyle,
                fontWeight = fontWeight,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private const val SEGMENT_DURATION = 220
