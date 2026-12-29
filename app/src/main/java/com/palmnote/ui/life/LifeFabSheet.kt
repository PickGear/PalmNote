package com.palmnote.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.data.db.entity.getDisplayName
import com.palmnote.domain.util.BuiltinTemplates
import com.palmnote.ui.theme.LifePlan
import com.palmnote.ui.theme.LifeRecord
import com.palmnote.ui.theme.LifeTime
import com.palmnote.ui.theme.LifeTrack
import com.palmnote.ui.theme.LocalIsDarkTheme
import com.palmnote.ui.theme.ModuleLife
import com.palmnote.ui.theme.Spacing
import com.palmnote.ui.theme.TypeScale
import com.palmnote.ui.theme.lifePlanTint
import com.palmnote.ui.theme.lifeRecordTint
import com.palmnote.ui.theme.lifeTimeTint
import com.palmnote.ui.theme.lifeTrackTint

private const val CAT_PLAN = BuiltinTemplates.PLAN_CATEGORY
private const val CAT_TIME = BuiltinTemplates.TIME_CATEGORY
private const val CAT_RECORD = BuiltinTemplates.RECORD_CATEGORY
private const val CAT_TRACK = BuiltinTemplates.TRACK_CATEGORY

/**
 * 生活页 FAB 的「新建记录」面板（v2 重设计）：两层结构——
 * **标题行（搜索收进图标钮）+ 三张类别 bento 大卡**（类别 tint 底、模板白芯片内嵌，
 * 一屏收完零滚动）。「最近使用」整层移除（快捷直达由长按 FAB 承接）；
 * 目录/搜索**两态同高零跳变**（高度 = 目录内容实测自适应，全展示零滚动）。
 * 取数与 [lastLogByTemplate] 仍由调用方传入（长按 FAB 直达共用同一份数据），
 * 面板 UI 层不再渲染「最近」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("UnusedParameter") // lastLogByTemplate：调用方签名保持稳定（长按 FAB 直达共用同一份数据），面板 UI 层不再渲染「最近」
@Composable
internal fun FabSheet(
    templates: List<LifeTemplate>,
    lastLogByTemplate: Map<Long, Long>,
    onDismiss: () -> Unit,
    onTemplateClick: (LifeTemplate) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // §5.0：系统型模板（专注等）不进创建选择器，只在此处过滤，不动 ViewModel 源头
    val creatable = remember(templates) { templates.filterNot { it.isSpecial } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        // 内容抽成独立组件：视觉 dump 需绕开 ModalBottomSheet 的独立 Dialog 窗口
        // （activity.decorView 画不到 sheet 窗口，整壳直渲会全白）
        FabSheetContent(
            creatable = creatable,
            onTemplateClick = onTemplateClick,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 面板内容（标题行/类别卡/搜索态），供弹窗壳与视觉 dump 共用。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FabSheetContent(
    creatable: List<LifeTemplate>,
    onTemplateClick: (LifeTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchMode by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    val shown = remember(creatable, search) { filterCreatable(creatable, null, search) }
    // 两态恒定高度 = **目录态实测高度**：目录全展示零滚动（2026-11-18 真机反馈
    // 「弹窗高度不够、里面不要滑动」——定高 560dp 在大字体/真机密度下装不下），
    // 搜索态容器按此实测高度撑满，切换零跳变。面板先开目录，测量值先于搜索态存在。
    var directoryHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val density = LocalDensity.current

    Column(
        modifier = modifier
            .padding(20.dp)
            .navigationBarsPadding()
            .padding(bottom = Spacing.sm)
    ) {
        if (searchMode) {
            // 搜索容器总高 = 目录态实测高：搜索行占头、结果区吃满余量——两态同高零跳变
            val resultsHeight = if (directoryHeightPx > 0) {
                with(density) { directoryHeightPx.toDp() }
            } else {
                460.dp
            }
            Column(modifier = Modifier.height(resultsHeight)) {
                FabSearchRow(
                    search = search,
                    onSearchChange = { search = it },
                    onCancel = {
                        search = ""
                        searchMode = false
                    }
                )
                Spacer(Modifier.height(Spacing.xxs))
                FabSearchResults(
                    shown = shown,
                    onTemplateClick = onTemplateClick,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier.onSizeChanged { directoryHeightPx = it.height }
            ) {
                FabTitleRow(onOpenSearch = { searchMode = true })
                FabCategoryCards(
                    creatable = creatable,
                    onTemplateClick = onTemplateClick
                )
            }
        }
    }
}

/** 创建面板的筛选：按模板名子串（搜索态跨分类平铺）。 */
private fun filterCreatable(
    creatable: List<LifeTemplate>,
    category: String?,
    search: String
): List<LifeTemplate> {
    val byCat = if (category == null) creatable else creatable.filter { it.category == category }
    val query = search.trim()
    return if (query.isEmpty()) byCat else byCat.filter { it.name.contains(query, ignoreCase = true) }
}

/** 标题行：标题 + 搜索圆钮（38dp，涟漪关闭按 clip 圆裁切；非标准尺寸触达）。 */
@Composable
private fun FabTitleRow(onOpenSearch: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.life_select_type_to_create),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenSearch
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = stringResource(R.string.life_tpl_search_hint),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
    Spacer(Modifier.height(Spacing.md))
}

/**
 * 三张类别 bento 大卡：类别 tint 底（自定义分类退回 ModuleLife）、
 * 类别头（图标/名/计数）+ 模板芯片 FlowRow。卡本体不可点——芯片才是目标。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FabCategoryCards(
    creatable: List<LifeTemplate>,
    onTemplateClick: (LifeTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = remember(creatable) { creatable.map { it.category }.distinct() }
    Column(modifier) {
        categories.forEachIndexed { index, category ->
            val items = remember(creatable, category) { creatable.filter { it.category == category } }
            val (accent, tint) = fabCategoryVisual(category)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(tint)
                    .padding(vertical = 14.dp, horizontal = Spacing.md)
            ) {
                FabCategoryHead(category, accent, items.size)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    items.forEach { tpl -> FabTemplateChip(tpl) { onTemplateClick(tpl) } }
                }
            }
            if (index < categories.lastIndex) Spacer(Modifier.height(14.dp))
        }
    }
}

/** 类别头：类别图标（与页面顶部摘要胶囊同源映射）+ 名（类别色）+ 右侧模板数。 */
@Composable
private fun FabCategoryHead(category: String, accent: Color, count: Int) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(fabCategoryIcon(category), null, tint = accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            categoryChipLabel(category),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Spacer(Modifier.weight(1f))
        Text(
            "$count",
            fontSize = TypeScale.bodyS,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        )
    }
}

/** 模板芯片：白底胶囊（深色 = onSurface 8%）+ 18dp 身份色图标 + 14sp 名，点击直达表单。 */
@Composable
private fun FabTemplateChip(tpl: LifeTemplate, onClick: () -> Unit) {
    val accent = identityColor(tpl.color)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(fabChipBackground())
            .clickable(onClick = onClick)
            .height(38.dp)
            .padding(start = 9.dp, end = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(iconFor(tpl.icon), null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            tpl.getDisplayName(LocalContext.current),
            fontSize = TypeScale.bodyM,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 芯片底：浅色 = surface 白；深色 = onSurface 8%（卡底是暗 tint，白面会刺眼）。 */
@Composable
private fun fabChipBackground(): Color =
    if (LocalIsDarkTheme.current) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surface
    }

/** 搜索态标题行：输入框 + 取消（清词回目录态）。 */
@Composable
private fun FabSearchRow(
    search: String,
    onSearchChange: (String) -> Unit,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            FabSearchField(search = search, onSearchChange = onSearchChange)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.settings_cancel),
            fontSize = TypeScale.bodyM,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onCancel)
                .padding(6.dp)
        )
    }
    Spacer(Modifier.height(Spacing.xs))
}

/** 创建面板的模板搜索框：不自动弹键盘；输入即过滤。 */
@Composable
private fun FabSearchField(search: String, onSearchChange: (String) -> Unit) {
    BasicTextField(
        value = search,
        onValueChange = onSearchChange,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(horizontal = Spacing.sm, vertical = 10.dp),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Search,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(Spacing.xs))
                Box {
                    if (search.isEmpty()) {
                        Text(
                            stringResource(R.string.life_tpl_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    }
                    inner()
                }
            }
        }
    )
}

/** 搜索结果：匹配行顶对齐（跨分类平铺），结果区占满剩余高度；无结果空态居中。 */
@Composable
private fun FabSearchResults(
    shown: List<LifeTemplate>,
    onTemplateClick: (LifeTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    if (shown.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            LifeEmptyState(
                icon = Icons.Outlined.Search,
                title = stringResource(R.string.life_search_no_result),
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        shown.forEach { tpl -> FabSearchResultRow(tpl) { onTemplateClick(tpl) } }
    }
}

/** 搜索结果行：44dp 身份色圆 + 16sp 名 + chevron（进创建表单这一层）。 */
@Composable
private fun FabSearchResultRow(tpl: LifeTemplate, onClick: () -> Unit) {
    val accent = identityColor(tpl.color)
    val iconTintBg = if (LocalIsDarkTheme.current) accent.copy(alpha = 0.16f) else accent.copy(alpha = 0.12f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(iconTintBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(iconFor(tpl.icon), null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            tpl.getDisplayName(LocalContext.current),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/** 分类 → (身份色, tint 底)：已知四分类走主题真源色与暗色适配 tint，自定义分类退回模块色。 */
@Composable
private fun fabCategoryVisual(category: String): Pair<Color, Color> = when (category) {
    CAT_PLAN -> LifePlan to lifePlanTint()
    CAT_TIME -> LifeTime to lifeTimeTint()
    CAT_RECORD -> LifeRecord to lifeRecordTint()
    CAT_TRACK -> LifeTrack to lifeTrackTint()
    else -> ModuleLife to ModuleLife.copy(alpha = 0.12f)
}

private fun fabCategoryIcon(category: String) = when (category) {
    CAT_PLAN -> Icons.Filled.Star
    CAT_TIME -> Icons.Filled.CalendarMonth
    CAT_RECORD -> Icons.Filled.AutoStories
    CAT_TRACK -> Icons.Filled.History
    else -> Icons.AutoMirrored.Filled.Label
}
