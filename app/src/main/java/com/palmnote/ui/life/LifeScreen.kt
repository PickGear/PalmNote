@file:Suppress("TooManyFunctions")

package com.palmnote.ui.life

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.palmnote.app.R
import com.palmnote.data.db.dao.LifeItemDao
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.model.parseChecklist
import com.palmnote.domain.util.BuiltinTemplates
import com.palmnote.domain.util.LifeTemplateKind
import com.palmnote.domain.util.getKind
import com.palmnote.ui.components.CompactTopAppBar
import com.palmnote.ui.components.ModuleSearchBar
import com.palmnote.ui.theme.LifePlan
import com.palmnote.ui.theme.LifeRecord
import com.palmnote.ui.theme.LifeTime
import com.palmnote.ui.theme.LifeTrack
import com.palmnote.ui.theme.ModuleLife
import com.palmnote.ui.theme.Spacing
import com.palmnote.ui.theme.TypeScale
import com.palmnote.ui.theme.lifePlanTint
import com.palmnote.ui.theme.lifeRecordTint
import com.palmnote.ui.theme.lifeTimeTint
import com.palmnote.ui.theme.lifeTrackTint
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.DayOfWeek
import java.time.LocalDate

// ───────────────────────── 生活页首页（v10 首屏壳层） ─────────────────────────
//
// 2026-11-20 用户定稿：首屏视觉见 LifeHomeBoard.kt（日期行 / 周历条 / 今日安排 /
// 生活管理 2×2 / 最近记录）。本文件只留**壳层**：顶栏（生活 + 搜索/宫格）、
// 页内搜索、创建面板、月历浮层，以及跨文件复用的分类工具函数。
// **架构不变**：数据全部来自 LifeCalendarViewModel（演示感知互斥），点条目进详情页，
// 新建走记录填写页（LifeCreateRecord）。

/** 模板分类的 DB 常量值（中文，与 locale 无关；生活管理四格的 key，展示文案走 strings）。 */
private const val CAT_PLAN = BuiltinTemplates.PLAN_CATEGORY
private const val CAT_TIME = BuiltinTemplates.TIME_CATEGORY
private const val CAT_RECORD = BuiltinTemplates.RECORD_CATEGORY
private const val CAT_TRACK = BuiltinTemplates.TRACK_CATEGORY

// 颜色解析统一走 `LifeDetailModel.identityColor`（曾被复制成第二份 lifeIdentityColor，
// 兜底色还不一样：Gray vs ModuleLife）。同一个决定只该有一处实现。

@Suppress("LongParameterList", "LongMethod")
@Composable
fun LifeScreen(
    /** 打开某条记录的详情页（按 itemId，详情页自己查库）。 */
    onOpenDetail: (itemId: Long) -> Unit,
    onOpenStats: () -> Unit,
    onOpenManageTemplates: () -> Unit,
    /** 「生活管理」四格前三个：进对应分类详情页（计划 / 时间 / 记录）。 */
    onOpenCategory: (category: String) -> Unit,
    /** 打开某张清单的完整列表（逾期 / 选中日安排）。 */
    onOpenFullList: (LifeFullListMode, Long) -> Unit,
    /** 新建记录：传入模板 **id**（记录填写页按 id 取模板；图标会撞，见 LifeRoute 的说明）。 */
    onCreateRecord: (templateId: Long) -> Unit,
    /** 追踪类创建入口：进追踪分类页并自动弹开事项库面板（新建或选已有追加）。 */
    onOpenTrackCreate: () -> Unit = {},
    /** 上次从创建面板选择的模板 id（null = 还没选过，长按退化为单击）。 */
    lastTemplateId: Long? = null,
    /** 在创建面板选中模板时记录，供下次长按 FAB 直达。 */
    onRememberTemplate: (Long) -> Unit = {},
    /** 所有模板都被关闭：显示轻量空态 + 「去模板管理」。 */
    allTemplatesClosed: Boolean = false,
    /** 首条看板数据未到（冷启动 / 演示异步播种）：显示转圈而不是空看板。 */
    boardLoading: Boolean = false,
    /** 页内搜索可搜文本（itemId → snippet），VM 侧后台解析。 */
    searchSnippets: Map<Long, String> = emptyMap(),
    /** 全量条目行（条目 + 模板元数据；演示感知已下沉到查询端）。 */
    boardRows: List<LifeItemDao.LifeBoardItemRow> = emptyList(),
    /** 选中日的安排（今日看板时段桶；看板行投影，含 dueTime）。 */
    scheduledItems: List<LifeItemDao.LifeBoardItemRow> = emptyList(),
    /** 日历格子信息：每日事件数 + 分类集合（驱动周历条与月历浮层的圆点）。 */
    calendarDayMap: Map<LocalDate, LifeCalendarViewModel.DayCalInfo> = emptyMap(),
    /** 逾期未完成条目（非空时在今日安排卡头下方显示一行提示）。 */
    overdueItems: List<LifeItemDao.LifeBoardItemRow> = emptyList(),
    /** 可见模板（FAB 创建面板）。 */
    templates: List<LifeTemplate> = emptyList(),
    /** 首页「追踪」汇总卡：每个有记录的事项一行（累计 + 上次）。 */
    trackTopics: List<LifeItemDao.TrackTopicSummaryRow> = emptyList(),
    /** 选中日期（首屏日期行 / 周历条 / 今日安排 / 月历浮层共用，持久化）。 */
    selectedDate: LocalDate = LocalDate.now(),
    onSelectDate: (LocalDate) -> Unit = {},
    /** 条目完成状态就地切换。 */
    onSetItemStatus: (itemId: Long, completed: Boolean?) -> Unit = { _, _ -> },
) {
    var fabSheetOpen by rememberSaveable { mutableStateOf(false) }
    // 「上次记录：N 天前」的模板维度读数：从**已在用的** boardRows 聚合，不新增查询。
    // 「上次发生：N 天前」——它回答的是"我该不该再记一笔"。
    val lastLogByTemplate = remember(boardRows) {
        boardRows.groupBy { it.templateId }.mapValues { (_, rows) -> rows.maxOf { it.updatedAt } }
    }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    // 首屏日历钮 / 日期行 → 月历浮层（v10 起替代卡内周月切换）。
    var monthSheetOpen by rememberSaveable { mutableStateOf(false) }
    // 进搜索态时收起月历，两个浮层不叠加。
    LaunchedEffect(showSearch) {
        if (showSearch) monthSheetOpen = false
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = showSearch) {
        showSearch = false
        searchQuery = ""
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets.exclude(WindowInsets.navigationBars),
            topBar = {
                LifeTopBar(
                    showSearch = showSearch,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onClear = { searchQuery = "" },
                    onCancelSearch = {
                        showSearch = false
                        searchQuery = ""
                    },
                    onOpenSearch = { showSearch = true },
                    onOpenManage = onOpenManageTemplates,
                    onOpenStats = onOpenStats
                )
            },
            floatingActionButton = {
                // 搜索态 / 全模板关闭态不显示：创建动作在这两种场景没有意义，
                // 留着只会打开一个空面板或挡住搜索结果，不如不给这个入口。
                if (!showSearch && !allTemplatesClosed) {
                    // 「+ 新建」FAB：单击展开创建面板；长按直达上次使用的模板表单。
                    // 2026-12-15 用户：改回**圆角矩形 +「新建」文字**，与物品页/账单页的
                    // ExtendedFloatingActionButton 同款（shape = shapes.large、56dp 高、
                    // 横 16dp 内边距、24dp 加号 + 12dp 间距 + labelLarge Medium）。
                    // 不用 ExtendedFAB 本体是因为它不支持长按，这里用同款 Box + combinedClickable。
                    // 修饰符顺序有讲究：`clip → background → combinedClickable`，否则 ripple 被背景盖住。
                    // 追踪类模板的「创建」＝选/建事项，不走通用表单（同单击面板的改道规则）。
                    val haptics = LocalHapticFeedback.current
                    @OptIn(ExperimentalFoundationApi::class)
                    Box(
                        modifier = Modifier
                            .height(56.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(ModuleLife)
                            .combinedClickable(
                                onClick = { fabSheetOpen = true },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val last = lastTemplateId ?: return@combinedClickable
                                    val tpl = templates.firstOrNull { it.id == last }
                                    if (tpl != null && tpl.getKind() == LifeTemplateKind.TRACK) {
                                        onOpenTrackCreate()
                                    } else {
                                        onCreateRecord(last)
                                    }
                                }
                            )
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.life_new_create),
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            when {
                showSearch -> LifeSearchContent(
                    query = searchQuery,
                    rows = boardRows,
                    snippets = searchSnippets,
                    onOpenDetail = onOpenDetail,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
                allTemplatesClosed -> Box(Modifier.fillMaxSize().padding(innerPadding)) {
                    AllTemplatesClosedState(onOpenManage = onOpenManageTemplates)
                }
                // 首条看板数据未到（冷启动 / 演示异步播种）：转圈而不是闪一帧空看板
                boardLoading -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                else -> LifeHomeContent(
                    innerPadding = innerPadding,
                    selectedDate = selectedDate,
                    onSelectDate = onSelectDate,
                    dayMap = calendarDayMap,
                    scheduledItems = scheduledItems,
                    boardRows = boardRows,
                    overdueItems = overdueItems,
                    trackTopics = trackTopics,
                    onOpenTrackCreate = onOpenTrackCreate,
                    onOpenCalendar = { monthSheetOpen = true },
                    onOpenDetail = onOpenDetail,
                    onSetItemStatus = onSetItemStatus,
                    onOpenFullList = onOpenFullList,
                    onOpenCategory = onOpenCategory
                )
            }
        }

        // 创建面板（窗口级 ModalBottomSheet，盖住底部导航栏）
        if (fabSheetOpen) {
            FabSheet(
                templates = templates,
                lastLogByTemplate = lastLogByTemplate,
                onDismiss = { fabSheetOpen = false },
                onTemplateClick = { tpl ->
                    onRememberTemplate(tpl.id)
                    fabSheetOpen = false
                    // 追踪类模板：创建＝选/建事项（事项库面板，重名拦截）——
                    // 通用表单只认标题不查重，直接放行会绕过唯一性校验（真机实测踩过）。
                    if (tpl.getKind() == LifeTemplateKind.TRACK) {
                        onOpenTrackCreate()
                    } else {
                        onCreateRecord(tpl.id)
                    }
                }
            )
        }

        // 选择日期弹层（窗口级 ModalBottomSheet，V27b：temp 选中、确定才生效）
        if (monthSheetOpen) {
            DatePickerSheet(
                selectedDate = selectedDate,
                dayMap = calendarDayMap,
                onDismiss = { monthSheetOpen = false },
                onConfirm = { date ->
                    onSelectDate(date)
                    monthSheetOpen = false
                }
            )
        }
    }
}

/** 日期选择弹层壳：ModalBottomSheet 承载 [LifeMonthPopup] 内容。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerSheet(
    selectedDate: LocalDate,
    dayMap: Map<LocalDate, LifeCalendarViewModel.DayCalInfo>,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        // 抓手由 LifeMonthPopup 内容自画（36×4dp，与设计稿一致）；关掉系统默认 handle 避免双抓手。
        dragHandle = null
    ) {
        LifeMonthPopup(
            selectedDate = selectedDate,
            dayMap = dayMap,
            onDismiss = onDismiss,
            onConfirm = onConfirm
        )
    }
}

// ───────────────────────── 顶栏（标题 + 两图标 / 搜索态） ─────────────────────────

@Composable
private fun LifeTopBar(
    showSearch: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onCancelSearch: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenManage: () -> Unit,
    onOpenStats: () -> Unit
) {
    CompactTopAppBar(
        title = {
            if (showSearch) {
                ModuleSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    onClear = onClear,
                    placeholder = stringResource(R.string.search),
                    autoFocus = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    stringResource(R.string.nav_life),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = ModuleLife
                )
            }
        },
        actions = {
            if (showSearch) {
                TextButton(onClick = onCancelSearch, modifier = Modifier.padding(end = 4.dp)) {
                    Text(stringResource(R.string.cancel), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                IconButton(onClick = onOpenStats) {
                    Icon(
                        Icons.Outlined.BarChart,
                        stringResource(R.string.life_home_stats),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        Icons.Outlined.Search,
                        stringResource(R.string.search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenManage) {
                    Icon(
                        Icons.Outlined.GridView,
                        stringResource(R.string.life_template_manage),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    )
}

// ───────────────────────── 页内搜索（真实数据过滤） ─────────────────────────

@Composable
private fun LifeSearchContent(
    query: String,
    rows: List<LifeItemDao.LifeBoardItemRow>,
    /** 可搜文本（itemId → snippet），由 ViewModel 在 Default 线程按 boardRows 预解析。 */
    snippets: Map<Long, String>,
    onOpenDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    // 不再拿原始 JSON 匹配 —— 否则会命中 "duration"/"weather" 这类键名噪音（审计 #29）；
    // snippet 解析在 VM 侧后台做，组合期只剩轻量的字符串过滤。
    // rows 必须进 remember 键：改标题/模板名/状态不会改变 snippets 内容（Map 相等不重发），
    // 漏了它搜索结果会停留在旧数据上。
    val filtered = remember(rows, snippets, query) {
        if (query.isBlank()) {
            emptyList()
        } else {
            rows.filter { r ->
                r.status != "ARCHIVED" &&
                    (
                        r.title.contains(query, true) ||
                            r.templateName.contains(query, true) ||
                            (snippets[r.itemId]?.contains(query, true) == true)
                        )
            }
        }
    }
    if (query.isBlank() || filtered.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LifeEmptyState(
                icon = Icons.Outlined.Search,
                title = stringResource(
                    if (query.isBlank()) R.string.life_all_search_hint else R.string.life_search_no_result
                ),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            items(filtered, key = { it.itemId }) { row ->
                FlowCard(row, showDoneState = true) { onOpenDetail(row.itemId) }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun FlowCard(row: LifeItemDao.LifeBoardItemRow, showDoneState: Boolean = false, onClick: () -> Unit) {
    val context = LocalContext.current
    val done = showDoneState && row.status == "COMPLETED"
    // 「卡片字段」（showInCard）此前在这里没有任何渲染方，是死配置；现在与模板预览共用同一份卡片。
    val cardFields = remember(row.fieldsConfig, row.fieldsData, row.repeatYearly, context) {
        localizedCardFieldValues(context, row.fieldsConfig, row.fieldsData, repeatYearly = row.repeatYearly)
    }
    val progress = remember(row.fieldsConfig, row.fieldsData) {
        cardProgressFraction(row.fieldsConfig, row.fieldsData)
    }
    // 「每年重复」模板（生日/纪念日）右上角倒计时徽标；其余模板不画
    val countdownDays = if (row.repeatYearly) {
        // today 必须进键：挂机跨零点后「N 天后」要扣减（VM 的 todayFlow 同一动机）。
        remember(row.fieldsConfig, row.fieldsData, LocalDate.now()) {
            yearlyCountdownDays(row.fieldsConfig, row.fieldsData, LocalDate.now())
        }
    } else {
        null
    }
    // 文案在组合期拼，走 resources（徽标语义与首页卡、分享卡同源）。
    val badge = countdownDays?.let { yearlyCountdownLabel(it) }
    LifeRecordCard(
        iconKey = row.icon,
        colorHex = row.color,
        title = row.title,
        subtitle = row.templateName,
        fields = cardFields,
        extras = RecordCardExtras(progress = progress, badge = badge, done = done),
        onClick = onClick
    )
}

/** 行的可搜文本：标题/模板名之外，把 fieldsData 里的字符串值与清单行文提取出来（键名与数值不参与）。 */
internal fun searchSnippetOf(row: LifeItemDao.LifeBoardItemRow): String {
    val obj = runCatching { Json.decodeFromString<JsonObject>(row.fieldsData) }.getOrNull()
        ?: return ""
    val parts = buildList {
        obj.values.forEach { el ->
            val p = el as? JsonPrimitive ?: return@forEach
            if (p.isString) add(p.content)
        }
        obj.values.forEach { el ->
            val payload = (el as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (payload != null) parseChecklist(payload).forEach { add(it.text) }
        }
    }
    return parts.joinToString(" ").take(2_000)
}

/**
 * 模板 iconKey → 图标。纯映射表（无逻辑分支），分支数随模板种类增长，故抑制复杂度检查——
 * 与 [com.palmnote.feature.vault.VaultEntry] 等映射表的处理一致。
 */
@Suppress("CyclomaticComplexMethod")
internal fun iconFor(key: String): ImageVector = when (key) {
    "checklist", "note_add" -> Icons.Filled.CheckBox
    "savings" -> Icons.Filled.Savings
    "calendar_month" -> Icons.Filled.CalendarMonth
    "timer_off", "timer" -> Icons.Filled.Timer
    "cake" -> Icons.Filled.Cake
    "book", "mood" -> Icons.Filled.Book
    "shopping_cart" -> Icons.Filled.ShoppingCart
    "fitness_center" -> Icons.Filled.FitnessCenter
    "menu_book" -> Icons.AutoMirrored.Filled.MenuBook
    "flight" -> Icons.Filled.Flight
    "BarChart" -> Icons.Filled.BarChart
    "school" -> Icons.Outlined.School
    // material-icons-extended 缺 Filled 版的 School / Celebration / Subscriptions / Build：
    // 这 4 个用 Outlined 变体（AppIcon.kt 已验证可用），其余保持 Filled，尽量贴近旧版观感。
    // trending_up 的 Filled 版已废弃，改用 AutoMirrored 版（观感仍是实心）。
    "celebration" -> Icons.Outlined.Celebration
    "subscriptions" -> Icons.Outlined.CardMembership
    "build" -> Icons.Outlined.Build
    "flag" -> Icons.Outlined.Flag
    "trending_up" -> Icons.AutoMirrored.Filled.TrendingUp
    "track" -> Icons.Filled.History
    else -> Icons.Filled.Circle
}

/** 分类 DB 值 → chip 展示文案（复用四格的分类名，不新造词）。 */
@Composable
internal fun categoryChipLabel(category: String): String = when (category) {
    CAT_PLAN -> stringResource(R.string.life_category_plan)
    CAT_TIME -> stringResource(R.string.life_category_time)
    CAT_RECORD -> stringResource(R.string.life_category_record)
    CAT_TRACK -> stringResource(R.string.life_category_track)
    else -> category
}

internal fun weekdayShortRes(day: DayOfWeek): Int = when (day) {
    DayOfWeek.MONDAY -> R.string.date_weekday_short_mon
    DayOfWeek.TUESDAY -> R.string.date_weekday_short_tue
    DayOfWeek.WEDNESDAY -> R.string.date_weekday_short_wed
    DayOfWeek.THURSDAY -> R.string.date_weekday_short_thu
    DayOfWeek.FRIDAY -> R.string.date_weekday_short_fri
    DayOfWeek.SATURDAY -> R.string.date_weekday_short_sat
    DayOfWeek.SUNDAY -> R.string.date_weekday_short_sun
}

/** 生活页统一空态：柔色圆托底的图标 + 主文案 + 可选副文案 / 动作。多处空态复用，保证视觉语言一致。 */
@Composable
internal fun LifeEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    action: (@Composable () -> Unit)? = null,
    accent: Color = ModuleLife
) {
    Column(
        modifier = modifier.padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 柔色圆托底：空态也要有被创作的感觉（粉彩用 lerp 混表面色，暗色主题同样干净）
        val surface = MaterialTheme.colorScheme.surface
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(lifeTint(accent)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            title,
            fontSize = TypeScale.bodyM,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (hint != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                hint,
                fontSize = TypeScale.bodyS,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (action != null) {
            Spacer(modifier = Modifier.height(8.dp))
            action()
        }
    }
}

/** 分类 chip：分类浅色底 + 分类色文字（中性行底上的轻量标签）。 */
@Composable
internal fun CategoryChip(category: String) {
    val chipBg: Color = when (category) {
        CAT_PLAN -> lifePlanTint()
        CAT_TIME -> lifeTimeTint()
        CAT_RECORD -> lifeRecordTint()
        CAT_TRACK -> lifeTrackTint()
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val chipFg: Color = when (category) {
        CAT_PLAN -> LifePlan
        CAT_TIME -> LifeTime
        CAT_RECORD -> LifeRecord
        CAT_TRACK -> LifeTrack
        else -> ModuleLife
    }
    Box(
        modifier = Modifier
            .background(chipBg, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            categoryChipLabel(category),
            fontSize = TypeScale.labelS,
            fontWeight = FontWeight.Medium,
            color = chipFg
        )
    }
}

// ───────────────────────── 空状态 ─────────────────────────

/**
 * 「所有模板都已关闭」轻量空态：用户主动关掉了全部模板，
 * 只给一句说明 + 「去模板管理」入口。
 */
@Composable
private fun AllTemplatesClosedState(onOpenManage: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.xl),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeEmptyState(
                icon = Icons.Outlined.GridView,
                title = stringResource(R.string.life_template_all_closed),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = 4.dp),
                action = {
                    TextButton(onClick = onOpenManage) {
                        Text(
                            stringResource(R.string.life_template_go_manage),
                            color = ModuleLife,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
        }
    }
}
