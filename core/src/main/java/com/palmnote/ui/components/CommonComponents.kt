package com.palmnote.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.palmnote.R
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

val CATEGORY_COLOR_OPTIONS = listOf(
    "#4285F4", "#34A853", "#FBBC04", "#EA4335", "#FF6D00",
    "#9C27B0", "#E91E63", "#795548", "#607D8B", "#00BCD4",
    "#FF9800", "#4CAF50", "#9E9E9E"
)

@Composable
fun ModuleCard(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.surface,
    /**
     * 卡片内容内边距，默认 12dp。
     *
     * **单行卡**（卡里只挂一行，如「示例数据」下的演示开关）可传
     * `PaddingValues(horizontal = 12.dp)` 把**上下**内边距去掉：12dp×2 只包着那一行时，
     * 整卡会比多行卡里的单行（12dp 落在整卡两端、每行看不到）明显高一截。
     */
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = tint),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun StatItem(
    label: String,
    value: String,
    icon: ImageVector? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = AccentOrange,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 8.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "progress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .clip(RoundedCornerShape(height / 2))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(color.copy(alpha = 0.8f), color)
                    )
                )
        )
    }
}

@Composable
fun MiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun StatusChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = color
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = tint.copy(alpha = 0.4f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        if (actionText != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            GradientButton(text = actionText, onClick = onActionClick)
        }
    }
}

@Composable
fun AnimatedCard(
    modifier: Modifier = Modifier,
    index: Int = 0,
    instant: Boolean = false,
    /** 变化时重播整段入场动画。默认 null：只在首次出现时播一次，不因重组重放。 */
    restartKey: Any? = null,
    /**
     * 上滑距离。矮小的元素（日期头这类小字行）用更短的行程：同样 20dp 对大卡是
     * 轻微起落，对小字是自身高度的大半，观感上会显得又重又慢。
     */
    slideDistance: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    // 单个进度值同时驱动位移与透明度（0f = 下沉 20dp + 全透明，1f = 就位），两条曲线天然同步。
    // 用 remember 的 key 带上 restartKey 整体重建进度：animateDpAsState/animateFloatAsState
    // 内部按 label 记住 Animatable，状态翻转时它停留在旧值上不会归零，所以只能看到一次入场，
    // 切列表/网格这类"同一批卡片换个排法"的场景就静悄悄过去了。
    // 初始值带 instant：避免「首帧 alpha=0、下一帧才 snapTo(1)」的一帧闪现。
    val progressAnim = remember(restartKey) { Animatable(if (instant) 1f else 0f) }

    LaunchedEffect(restartKey) {
        if (!instant) delay(index * 50L)
        if (instant) {
            progressAnim.snapTo(1f)
        } // 340ms：比标准 300ms 放缓约 12%，卡片间重叠更多、入场波更绵（2026-10-27 真机调优）
        else {
            progressAnim.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = modifier
            // lambda 版位移/透明度：动画帧只更新图层属性、不触发内容重组——
            // 非 lambda 版会在入场期间让重内容卡（整页月历、看板）每帧整体重组
            .offset {
                IntOffset(0, (slideDistance.toPx() * (1f - progressAnim.value)).roundToInt())
            }
            .graphicsLayer { alpha = progressAnim.value }
    ) {
        content()
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = AccentOrange,
            contentColor = Color.White
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun MonthSelector(
    currentMonth: String,
    onMonthChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val parts = currentMonth.split("-")
    var year by remember(currentMonth) { mutableIntStateOf(parts[0].toIntOrNull() ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) }
    var month by remember(currentMonth) { mutableIntStateOf(parts[1].toIntOrNull() ?: java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1) }

    val pattern = stringResource(R.string.date_format_display_month)
    val formatter = remember(pattern) { java.time.format.DateTimeFormatter.ofPattern(pattern) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = {
            month--
            if (month < 1) {
                month = 12
                year--
            }
            onMonthChange("$year-${month.toString().padStart(2, '0')}")
        }) {
            Icon(Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.common_previous_month))
        }

        Text(
            text = java.time.YearMonth.of(year, month).format(formatter),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        IconButton(onClick = {
            month++
            if (month > 12) {
                month = 1
                year++
            }
            onMonthChange("$year-${month.toString().padStart(2, '0')}")
        }) {
            Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.common_next_month))
        }
    }
}

@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit = {},
    dismissButton: @Composable () -> Unit = {},
    /**
     * 按钮行最左侧的独立动作（目前只有「删除」这类危险操作在用）。
     *
     * 危险操作不能和「保存」挨着，但 Material 的按钮行只有左（取消）/ 右（确定）两个位置，
     * 硬塞第三个会挤成一排。给了这一槽后，删除被推到最左、与右侧两个按钮之间留出整段空白。
     * 传 null（默认）时布局与原来完全一致：不给 weight，两个按钮照旧靠右。
     */
    leadingButton: (@Composable () -> Unit)? = null,
    shape: Shape = DialogShape,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }

    Dialog(
        onDismissRequest = {
            visible = false
            onDismissRequest()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // 必须在 Dialog 内容内调用，LocalView 才会解析到弹窗自身的 decor view
        NoDialogWindowAnimation()
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(spring(dampingRatio = 0.8f, stiffness = 300f)) + fadeIn(tween(150)),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(tween(100))
        ) {
            Surface(
                shape = shape,
                color = containerColor,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 24.dp)
                    .imePadding()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    if (title != null) {
                        Box(modifier = Modifier.padding(bottom = 8.dp)) { title() }
                    }
                    if (text != null) {
                        Box(modifier = Modifier.padding(bottom = 16.dp)) { text() }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (leadingButton != null) {
                            // weight(1f) 而不是 SpaceBetween：不给左侧元素时 Row 只有一个子项，
                            // SpaceBetween 会把它推到最左，所有既有弹窗都会错位。
                            Box(modifier = Modifier.weight(1f)) { leadingButton() }
                        }
                        dismissButton()
                        confirmButton()
                    }
                }
            }
        }
    }
}

@Composable
fun AppSaveButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    text: String = stringResource(R.string.save),
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)
    ) {
        Text(text, fontWeight = FontWeight.Bold, color = Color.White, style = MaterialTheme.typography.bodyMedium)
    }
}

@Stable
data class CategoryItem(
    val name: String,
    val icon: ImageVector,
    val color: Color,
    /** 自定义上传图标（本地文件路径）；非空且文件存在时优先于 [icon] 显示。 */
    val iconImage: String = ""
)

@Composable
fun CategoryPicker(
    selected: String,
    onSelected: (String) -> Unit,
    categories: List<CategoryItem>,
    rows: Int = 2,
    columns: Int = 5,
    onManageCategories: (() -> Unit)? = null,
    getDisplayName: ((String) -> String)? = null,
    modifier: Modifier = Modifier
) {
    var showPopup by remember { mutableStateOf(false) }
    val visibleCount = rows * columns - 1
    val visibleCategories = categories.take(visibleCount.coerceAtMost(categories.size))
    val hasMore = categories.size > visibleCount

    Column(modifier = modifier) {
        if (categories.isEmpty()) {
            EmptyCategoryHint(onManageCategories)
            return@Column
        }
        val chunked = visibleCategories.chunked(columns)
        val displayChunked = if (hasMore && chunked.isNotEmpty()) chunked.dropLast(1) else chunked
        displayChunked.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                rowItems.forEach { cat ->
                    CategoryGridItem(
                        name = getDisplayName?.invoke(cat.name) ?: cat.name,
                        icon = cat.icon,
                        color = cat.color,
                        isSelected = selected == cat.name,
                        onClick = { onSelected(cat.name) },
                        iconImage = cat.iconImage,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size < columns) {
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        if (hasMore) {
            val lastRowItems = chunked.last()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                lastRowItems.forEach { cat ->
                    CategoryGridItem(
                        name = getDisplayName?.invoke(cat.name) ?: cat.name,
                        icon = cat.icon,
                        color = cat.color,
                        isSelected = selected == cat.name,
                        onClick = { onSelected(cat.name) },
                        iconImage = cat.iconImage,
                        modifier = Modifier.weight(1f)
                    )
                }
                CategoryGridItem(
                    name = stringResource(R.string.common_more),
                    icon = Icons.Outlined.MoreHoriz,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    isSelected = false,
                    onClick = { showPopup = true },
                    modifier = Modifier.weight(1f)
                )
                val remaining = columns - lastRowItems.size - 1
                if (remaining > 0) {
                    repeat(remaining) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    // More popup
    if (showPopup) {
        AppDialog(
            onDismissRequest = { showPopup = false },
            title = {
                Text(
                    text = stringResource(R.string.common_select_category),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 400.dp)
                ) {
                    items(categories.size, key = { "${categories[it].name}_$it" }) { index ->
                        val cat = categories[index]
                        val displayName = getDisplayName?.invoke(cat.name) ?: cat.name
                        val isSelected = selected == cat.name
                        CategoryGridItem(
                            name = displayName,
                            icon = cat.icon,
                            color = cat.color,
                            isSelected = isSelected,
                            iconImage = cat.iconImage,
                            onClick = {
                                onSelected(cat.name)
                                showPopup = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onManageCategories != null) {
                        TextButton(onClick = {
                            showPopup = false
                            onManageCategories()
                        }) {
                            Text(stringResource(R.string.common_manage_categories), color = AccentOrange)
                        }
                    }
                    TextButton(onClick = { showPopup = false }) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        )
    }
}

@Composable
private fun EmptyCategoryHint(onManageCategories: (() -> Unit)?) {
    // 空态：分类全部停用且无自定义时网格零节点。至少说明「为什么是空的」，
    // 有入口回调时当场给指路（否则只能去设置页碰运气，与预算页的 Snackbar 指路同意图）。
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.category_picker_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onManageCategories != null) {
            TextButton(onClick = onManageCategories) {
                Text(stringResource(R.string.common_manage_categories), color = AccentOrange)
            }
        }
    }
}

@Composable
fun CategoryGridItem(
    name: String,
    icon: ImageVector,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconImage: String = ""
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    if (isSelected) color.copy(alpha = 0.2f) else color.copy(alpha = 0.08f),
                    MaterialTheme.shapes.medium
                )
                .then(
                    if (isSelected) Modifier.border(2.dp, color, MaterialTheme.shapes.medium) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (hasCustomIconImage(iconImage)) {
                CustomIconImage(
                    path = iconImage,
                    contentDescription = name,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.medium)
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(2.dp, color, MaterialTheme.shapes.medium)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = name,
                    tint = color,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) color else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().basicMarquee()
        )
    }
}

// Tag presets per status
val HELD_TAGS = listOf("own", "gifted", "borrowed", "rented", "homemade", "found", "temporary")
val AWAY_TAGS = listOf("lent", "rented_out", "under_repair", "inspection", "modified", "maintenance", "returned", "shipping", "exhibited")
val REMOVED_TAGS = listOf("sold", "transferred", "given", "donated", "refunded", "discarded", "scrapped", "lost", "stolen", "expired")

fun getTagsForStatus(status: String): List<String> = when (status) {
    "HELD" -> HELD_TAGS
    "AWAY" -> AWAY_TAGS
    "REMOVED" -> REMOVED_TAGS
    else -> emptyList()
}

@StringRes
fun getLocalizedTagName(tag: String): Int = when (tag) {
    "自有", "own" -> R.string.tag_own
    "赠予", "gifted" -> R.string.tag_gifted
    "借入", "borrowed" -> R.string.tag_borrowed
    "租用", "rented" -> R.string.tag_rented
    "自制", "homemade" -> R.string.tag_homemade
    "拣拾", "found" -> R.string.tag_found
    "暂存", "temporary" -> R.string.tag_temporary
    "借出", "lent" -> R.string.tag_lent
    "租出", "rented_out" -> R.string.tag_rented_out
    "维修", "under_repair" -> R.string.tag_under_repair
    "送检", "inspection" -> R.string.tag_inspection
    "改装", "modified" -> R.string.tag_modified
    "保养", "maintenance" -> R.string.tag_maintenance
    "退换", "returned" -> R.string.tag_returned
    "运输", "shipping" -> R.string.tag_shipping
    "展出", "exhibited" -> R.string.tag_exhibited
    "出售", "sold" -> R.string.tag_sold
    "转让", "transferred" -> R.string.tag_transferred
    "赠送", "given" -> R.string.tag_given
    "捐赠", "donated" -> R.string.tag_donated
    "退还", "refunded" -> R.string.tag_refunded
    "丢弃", "discarded" -> R.string.tag_discarded
    "报废", "scrapped" -> R.string.tag_scrapped
    "遗失", "lost" -> R.string.tag_lost
    "失窃", "stolen" -> R.string.tag_stolen
    "过期", "expired" -> R.string.tag_expired
    else -> R.string.tag_other
}

fun parseTags(json: String): List<String> {
    if (json.isBlank()) return emptyList()
    return try {
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
fun TagPicker(
    selectedTags: List<String>,
    status: String,
    onTagsChanged: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = remember(status) { getTagsForStatus(status) }
    var showPopup by remember { mutableStateOf(false) }
    var customTagInput by remember { mutableStateOf("") }

    val visibleCount = 9
    val visiblePresets = presets.take(visibleCount.coerceAtMost(presets.size))
    val hasMore = presets.size > visibleCount

    Column(modifier = modifier) {
        // Visible row(s)
        if (visiblePresets.isNotEmpty()) {
            // Simple flow: show in one or two rows
            val firstRow = visiblePresets.take(5)
            val secondRow = visiblePresets.drop(5).take(4)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                firstRow.forEach { tag ->
                    TagChip(
                        tag = tag,
                        isSelected = tag in selectedTags,
                        onClick = {
                            onTagsChanged(
                                if (tag in selectedTags) {
                                    selectedTags - tag
                                } else {
                                    selectedTags + tag
                                }
                            )
                        }
                    )
                }
                if (hasMore) {
                    FilterChip(
                        selected = false,
                        onClick = { showPopup = true },
                        label = { Text(stringResource(R.string.common_more)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            if (secondRow.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    secondRow.forEach { tag ->
                        TagChip(
                            tag = tag,
                            isSelected = tag in selectedTags,
                            onClick = {
                                onTagsChanged(
                                    if (tag in selectedTags) {
                                        selectedTags - tag
                                    } else {
                                        selectedTags + tag
                                    }
                                )
                            }
                        )
                    }
                }
            }

            // Show selected custom tags
            val customSelected = selectedTags.filter { it !in presets }
            if (customSelected.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    customSelected.forEach { tag ->
                        TagChip(
                            tag = tag,
                            isSelected = true,
                            onClick = { onTagsChanged(selectedTags - tag) }
                        )
                    }
                }
            }
        }

        // Manual input for custom tags
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = customTagInput,
                onValueChange = { customTagInput = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.common_custom_tag)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )
            FilledTonalButton(
                onClick = {
                    val trimmed = customTagInput.trim()
                    if (trimmed.isNotEmpty() && trimmed !in selectedTags) {
                        onTagsChanged(selectedTags + trimmed)
                    }
                    customTagInput = ""
                },
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }

    // More popup
    if (showPopup) {
        AppDialog(
            onDismissRequest = { showPopup = false },
            title = {
                Text(stringResource(R.string.common_select_tag), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.chunked(5).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { tag ->
                                    TagChip(
                                        tag = tag,
                                        isSelected = tag in selectedTags,
                                        onClick = {
                                            onTagsChanged(
                                                if (tag in selectedTags) {
                                                    selectedTags - tag
                                                } else {
                                                    selectedTags + tag
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPopup = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

@Composable
fun TagChip(
    tag: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = when {
        tag in HELD_TAGS -> StatusHeld
        tag in AWAY_TAGS -> StatusAway
        tag in REMOVED_TAGS -> StatusRemoved
        else -> MaterialTheme.colorScheme.primary
    }
    val tagText = if (tag in HELD_TAGS || tag in AWAY_TAGS || tag in REMOVED_TAGS) stringResource(getLocalizedTagName(tag)) else tag
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(tagText, style = MaterialTheme.typography.labelSmall) },
        modifier = modifier,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color.copy(alpha = 0.15f),
            selectedLabelColor = color
        )
    )
}

fun String.toComposeColor(fallback: Color = AccentOrange): Color = try {
    Color(android.graphics.Color.parseColor(this))
} catch (_: Exception) {
    fallback
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomFormSheet(
    title: String,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: () -> Unit,
    saveEnabled: Boolean = true,
    saveText: String = stringResource(R.string.save),
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    AppBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        content()
        if (onDelete != null) {
            OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        }
        AppSaveButton(onClick = onSave, enabled = saveEnabled, text = saveText)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    selectedDate: Long?,
    onDateSelected: (Long) -> Unit,
    placeholder: String = stringResource(R.string.field_select_date),
    /** 给了就把标签放进框内（浮动标签），省掉框上方那行标签；不给则沿用旧排版。 */
    label: String? = null,
    labelFontSize: androidx.compose.ui.unit.TextUnit? = null
) {
    val context = LocalContext.current
    var showDatePicker by remember { mutableStateOf(false) }

    Box {
        OutlinedTextField(
            value = if (selectedDate != null) DateUtils.formatDisplayYearDate(context, selectedDate) else "",
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp),
            label = label?.let { text ->
                {
                    Text(
                        text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = labelFontSize ?: androidx.compose.ui.unit.TextUnit.Unspecified
                    )
                }
            },
            placeholder = {
                Text(
                    text = placeholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            trailingIcon = {
                IconButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                }
            },
            shape = MaterialTheme.shapes.medium,
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.outline,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                cursorColor = Color.Transparent
            )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showDatePicker = true }
        )
    }

    if (showDatePicker) {
        val initialDate = selectedDate ?: java.time.LocalDate.now().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        DatePickerFieldDialog(
            initialDate = initialDate,
            onDateSelected = onDateSelected,
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerFieldDialog(
    initialDate: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDate)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        tonalElevation = 0.dp,
        colors = DatePickerDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let { onDateSelected(it) }
                onDismiss()
            }) { Text(stringResource(R.string.confirm), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold) } }
    ) {
        NoDialogWindowAnimation()
        DatePicker(
            state = datePickerState,
            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    }
}

@Composable
fun InlineFormContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall)
                )
            }
            content()
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    // 值列占满剩余宽度并右对齐：长值（如「招商银行 ****6214」）折行时每行都贴右，
    // 也不会反过来把标签挤窄（原先值列取固有宽度，SpaceBetween 下长值会压标签）。
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun CapsuleSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    enabled: Boolean = true,
    checkedTrackColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(200)
    )
    val isDark = LocalIsDarkTheme.current

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (checked) {
                    checkedTrackColor
                } else if (enabled) if (isDark) Color(0xFF3A3A3C) else Color(0xFFD9D9D9)
                else {
                    Color(0xFFE8E8E8)
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = { onCheckedChange?.invoke(!checked) }
            )
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = (20.dp * thumbOffset))
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

fun getCategoryName(key: String, context: android.content.Context): String = when (key) {
    "DIGITAL" -> context.getString(R.string.asset_category_digital)
    "APPLIANCE", "APPLIANCES" -> context.getString(R.string.asset_category_appliance)
    "FURNITURE" -> context.getString(R.string.asset_category_furniture)
    "CLOTHING" -> context.getString(R.string.asset_category_clothing)
    "SPORTS" -> context.getString(R.string.asset_category_sports)
    "BOOKS" -> context.getString(R.string.asset_category_books)
    "COSMETICS" -> context.getString(R.string.asset_category_cosmetics)
    "FOOD", "DIET" -> context.getString(R.string.asset_category_food)
    "TOOLS" -> context.getString(R.string.asset_category_tools)
    "BABY" -> context.getString(R.string.asset_category_baby)
    "PET" -> context.getString(R.string.asset_category_pet)
    "TRANSPORT" -> context.getString(R.string.asset_category_transport)
    "MEDICAL" -> context.getString(R.string.asset_category_medical)
    "STATIONERY" -> context.getString(R.string.asset_category_stationery)
    "MUSICAL", "MUSIC" -> context.getString(R.string.asset_category_musical)
    "PHOTOGRAPHY" -> context.getString(R.string.asset_category_photography)
    "COLLECTION" -> context.getString(R.string.asset_category_collection)
    "JEWELRY" -> context.getString(R.string.asset_category_jewelry)
    "PLANTS" -> context.getString(R.string.asset_category_plants)
    else -> context.getString(R.string.asset_category_other)
}

fun getLocalizedWalletDisplayName(wallet: com.palmnote.data.db.entity.Wallet, context: android.content.Context): String {
    val typeNames = mapOf(
        "CASH" to context.getString(R.string.wallet_type_cash),
        "E_WALLET" to context.getString(R.string.wallet_type_e_wallet),
        "BANK_CARD" to context.getString(R.string.wallet_type_bank_card),
        "CREDIT_CARD" to context.getString(R.string.wallet_type_credit_card),
        "DEBIT_CARD" to context.getString(R.string.wallet_type_debit_card),
        "INVESTMENT" to context.getString(R.string.wallet_type_investment),
        "TOP_UP" to context.getString(R.string.wallet_type_top_up),
        "OTHER" to context.getString(R.string.wallet_type_other)
    )
    val localizedName = typeNames[wallet.type] ?: wallet.name
    // If the wallet name matches a known Chinese type name, use the localized version
    val allChineseNames = listOf(
        "现金", "微信", "支付宝", "储蓄卡", "信用卡", "投资账户", "充值账户", "其他", "电子钱包", "银行卡"
    )
    val allLocalizedNames = typeNames.values.toList()
    val isDefaultName = allChineseNames.any { wallet.name == it } || allLocalizedNames.any { wallet.name == it }
    return if (isDefaultName) {
        when (wallet.name) {
            "微信", "WeChat" -> context.getString(R.string.wallet_type_wechat)
            "支付宝", "Alipay" -> context.getString(R.string.wallet_type_alipay)
            "现金", "Cash" -> context.getString(R.string.wallet_type_cash)
            "储蓄卡", "Debit Card" -> context.getString(R.string.wallet_type_debit_card)
            "信用卡", "Credit Card" -> context.getString(R.string.wallet_type_credit_card)
            "投资账户", "Investment" -> context.getString(R.string.wallet_type_investment)
            "充值账户", "Top-up" -> context.getString(R.string.wallet_type_top_up)
            "电子钱包", "E-Wallet" -> context.getString(R.string.wallet_type_e_wallet)
            "银行卡", "Bank Card" -> context.getString(R.string.wallet_type_bank_card)
            "其他", "Other" -> context.getString(R.string.wallet_type_other)
            else -> localizedName
        }
    } else {
        // 直接显示账户名称（wallet.name）。曾用 wallet.displayName（= 银行名 + ****尾号），
        // 2026-10-11 用户定稿：标题不带尾号，尾号只在钱包管理列表的类型行显示
        // （银行卡 ****6214），其余处（记账方块 / 明细 / 导入摘要）一律干净名称。
        wallet.name
    }
}

@Composable
fun ModuleSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit = {},
    onClear: () -> Unit,
    placeholder: String,
    autoFocus: Boolean = false,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (autoFocus) {
            focusRequester.requestFocus()
        }
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close))
                }
            }
        },
        singleLine = true,
        // IME「搜索」键：回调上层（收键盘 / 出结果），别调了没反应
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        shape = MaterialTheme.shapes.extraLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester)
    )
}

val PRESET_COLOR_HEXES = listOf(
    "#E57373", "#EF5350", "#FF7043", "#FF8C42", "#FFAB91",
    "#FFCA28", "#FFD54F", "#FBBC04", "#C0CA33", "#66BB6A",
    "#4DB6AC", "#4DD0E1", "#29B6F6", "#64B5F6", "#42A5F5",
    "#7986CB", "#BA68C8", "#CE93D8", "#F06292", "#F48FB1",
    "#FF80AB", "#34A853", "#00ACC1", "#4285F4"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPicker(
    selectedColor: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var customHex by remember(selectedColor) {
        val clean = selectedColor.removePrefix("#")
        mutableStateOf(if (clean.length == 6) clean else "4285F4")
    }
    Column(modifier = modifier) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PRESET_COLOR_HEXES.forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(hex.toComposeColor())
                        .clickable { onColorSelected(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedColor == hex) {
                        Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = customHex,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }.take(6)
                    customHex = filtered
                    if (filtered.length == 6) onColorSelected("#$filtered")
                },
                modifier = Modifier.width(140.dp),
                label = { Text("#") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(("#$customHex").toComposeColor())
            )
        }
    }
}

