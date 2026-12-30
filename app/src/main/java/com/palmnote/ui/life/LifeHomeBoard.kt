@file:Suppress("TooManyFunctions")

package com.palmnote.ui.life

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palmnote.app.R
import com.palmnote.data.db.dao.LifeItemDao
import com.palmnote.domain.util.BuiltinTemplates
import com.palmnote.ui.components.AnimatedCard
import com.palmnote.ui.components.SlidingSegmentedLayout
import com.palmnote.ui.components.SlidingSegmentedOption
import com.palmnote.ui.components.SlidingSegmentedToggle
import com.palmnote.ui.components.SlidingSegmentedTypography
import com.palmnote.ui.theme.CalendarType
import com.palmnote.ui.theme.LifePlan
import com.palmnote.ui.theme.LifeRecord
import com.palmnote.ui.theme.LifeTime
import com.palmnote.ui.theme.LifeTrack
import com.palmnote.ui.theme.ModuleLife
import com.palmnote.ui.theme.TypeScale
import com.palmnote.ui.utils.formatTimeAgo
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/**
 * 生活首屏 V27b（2026-12-11 按参考稿重排）：
 *
 * 日期卡 = 日期行（大日期 · 星期 · 今天/回到今天徽章 · 圆形日历钮）+ 周历条 + **三分类入口**
 * （计划/时间/记录三块淡底：图标在前 → 竖排分类名 → 当天条数）→
 * **今日概览卡**（今天有 N 项安排 + 三态胶囊 + 进度条 + 下一项）→
 * [逾期独立卡] → 今日安排卡（查看全部 / 时间轴）→ 生活事件卡 → 最近记录卡。
 *
 * 原 v10 的「生活管理 2×2 四格」被三分类入口取代、完成度从安排卡头移到今日概览卡、
 * 逾期由卡头徽章改为独立卡。设计稿逐帧见 plan/design/life/home-v27b-20261211.html。
 *
 * 口径：分类色只给日历点与三入口/图例；时间轴「计划/记录」绿、「时间」紫（[AgendaChip]）。
 */

/** 分类键（真源是 [BuiltinTemplates]，值为中文「计划/时间/记录/追踪」）。 */
private const val CAT_PLAN = BuiltinTemplates.PLAN_CATEGORY
private const val CAT_TIME = BuiltinTemplates.TIME_CATEGORY
private const val CAT_RECORD = BuiltinTemplates.RECORD_CATEGORY
private const val CAT_TRACK = BuiltinTemplates.TRACK_CATEGORY

// ───────────────────────── 日期行 ─────────────────────────

/**
 * 日期行（V27b，在日期卡内）：`12月11日 星期五 [今天/回到今天]` + 右侧灰色 `>`。
 * 点日期文字或右箭头打开日期弹层；选中非今天时徽章变「回到今天」，点了回今天。
 * 两态都是**整块淡粉底 + 粉字**（2026-12-13 用户按参考图纠正：此前非今天态只有 1dp 粉描边、
 * 内部透明白，视觉上是个空心圈，参考图是同一个填充胶囊，只换文案）。
 */
@Suppress("LongMethod")
@Composable
internal fun LifeHomeDateRow(
    selectedDate: LocalDate,
    onOpenCalendar: () -> Unit,
    onBackToday: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onOpenCalendar)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.life_board_agenda_date_full, selectedDate.monthValue, selectedDate.dayOfMonth),
                fontSize = TypeScale.headlineM,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(Modifier.width(8.dp))
            Text(
                selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                fontSize = TypeScale.bodyM,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.width(8.dp))
            val isToday = selectedDate == today
            Text(
                stringResource(
                    if (isToday) R.string.life_home_today_badge else R.string.life_home_back_today
                ),
                fontSize = TypeScale.note,
                fontWeight = FontWeight.Medium,
                color = ModuleLife,
                modifier = Modifier.clip(RoundedCornerShape(999.dp))
                    .background(lifeTint(ModuleLife))
                    .then(
                        if (isToday) {
                            Modifier
                        } else {
                            Modifier.clickable(role = Role.Button, onClick = onBackToday)
                        }
                    )
                    .padding(horizontal = 9.dp, vertical = 2.dp)
            )
        }
        // 2026-12-13 设计稿：右端是灰色 `>`，不再用浅粉圆底日历图标。
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = stringResource(R.string.life_home_calendar_open),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(24.dp)
                .clickable(role = Role.Button, onClick = onOpenCalendar)
        )
    }
}

// ───────────────────────── 周历条 ─────────────────────────

/**
 * 周历条（V27b 两段式，卡内）：第一行星期表头（一~日），第二行 7 个 40dp 圆角日号格
 * （与月视图选中圆同直径）。
 * 选中格 = 品牌粉实心 + 白字 + 白点；今天未选中 = 品红字；有事件 = 分类色小点。
 *
 * **左右滑动切上 / 下周**（2026-12-14 用户要求恢复）：走 [HorizontalPager]，一周一页、带吸附与惯性。
 * 翻周保留「同一个星期几」——周三滑到下一周仍是周三被选中。早先的裸手势版本因与页面纵向滚动
 * 抢方向、斜滑误触被移除；Pager 自身做方向仲裁（水平位移超过 touch slop 才接管），纵向滚动与
 * 点格选中都不受影响。跨多周跳转仍走日期弹层（月历翻页）。
 *
 * 分类色点取当天事件的主分类（与月历/三入口同源 [categoryDotColor]）。
 */
@Suppress("LongMethod")
@Composable
internal fun LifeWeekStrip(
    selectedDate: LocalDate,
    dayMap: Map<LocalDate, LifeCalendarViewModel.DayCalInfo>,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val selectedWeek = startOfWeekMonday(selectedDate)
    // 页号锚点只在首次进入时定一次：页号 = 锚点周 ± N。若跟着 selectedDate 重算，
    // 翻到哪页哪页就变成「中间页」，松手会被弹回原位。
    val anchorWeek = remember { selectedWeek }
    val pagerState = rememberPagerState(initialPage = LIFE_WEEK_CENTER_PAGE) { LIFE_WEEK_PAGE_COUNT }
    // 滑动回调里要读「最新」的选中日（决定翻到新一周后选星期几），不能用首次组合时捕获的值。
    val latestDate = rememberUpdatedState(selectedDate)

    // 外部改日期（月历浮层确定、回到今天、点格选中）→ 周历条滚到那一周。
    LaunchedEffect(selectedWeek) {
        val target = weekPageOf(anchorWeek, selectedWeek).coerceIn(0, LIFE_WEEK_PAGE_COUNT - 1)
        if (pagerState.currentPage == target) return@LaunchedEffect
        if (abs(target - pagerState.currentPage) <= 1) {
            pagerState.animateScrollToPage(target)
        } else {
            pagerState.scrollToPage(target)
        }
    }

    // 滑动停稳 → 选中新那一周的同一天。当前页就是选中日所在周时目标 == 选中日，不会回环。
    LaunchedEffect(pagerState, anchorWeek) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val week = anchorWeek.plusWeeks((page - LIFE_WEEK_CENTER_PAGE).toLong())
            val target = week.plusDays((latestDate.value.dayOfWeek.value - 1).toLong())
            if (target != latestDate.value) onSelectDate(target)
        }
    }

    // 超大系统字号下日号只放到 1.3x（见 CalendarType.maxFontScale）。
    CalendarType.CalendarFontScale {
        Column(modifier = modifier.fillMaxWidth()) {
            // 第一段：星期表头（与账单页同款：11sp / Medium / onSurfaceVariant）
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                WEEKDAY_ORDER.forEach { dayOfWeek ->
                    Text(
                        stringResource(weekdayShortRes(dayOfWeek)),
                        fontSize = CalendarType.headerSize,
                        fontWeight = CalendarType.headerWeight,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(CalendarType.headerGap))
            // 第二段：40dp 圆角日号格（与月视图选中圆同直径），一周一页
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().height(CalendarType.weekCell + CalendarType.dotBlock)
            ) { page ->
                WeekStripRow(
                    weekStart = anchorWeek.plusWeeks((page - LIFE_WEEK_CENTER_PAGE).toLong()),
                    selectedDate = selectedDate,
                    today = today,
                    dayMap = dayMap,
                    onSelectDate = onSelectDate
                )
            }
        }
    }
}

/** 一周 7 格（周一起）：由 pager 的每一页渲染，选中 / 今天 / 事件点与旧版一致。 */
@Composable
private fun WeekStripRow(
    weekStart: LocalDate,
    selectedDate: LocalDate,
    today: LocalDate,
    dayMap: Map<LocalDate, LifeCalendarViewModel.DayCalInfo>,
    onSelectDate: (LocalDate) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (col in 0 until LIFE_CAL_COLS) {
            val date = weekStart.plusDays(col.toLong())
            val isSelected = date == selectedDate
            val isToday = date == today
            val hasEvent = (dayMap[date]?.count ?: 0) > 0
            val dotColor = categoryDotColor(dayMap[date]?.categories.orEmpty())
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(CalendarType.weekCell + CalendarType.dotBlock),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // 选中底只包日号；点固定落在圆下方的点行里，有 / 无点圆大小一致。
                // 点击与波纹也只覆盖这个圆，不延伸到下方点行。
                Box(
                    modifier = Modifier
                        .size(CalendarType.weekCell)
                        .clip(RoundedCornerShape(14.dp))
                        .then(weekCellDecor(isSelected, isToday))
                        .clickable(role = Role.Button) { onSelectDate(date) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        date.dayOfMonth.toString(),
                        // 与账单页周视图同一套字（CalendarType）：周 / 月统一 16sp，选中 Bold。
                        fontSize = CalendarType.daySize,
                        fontWeight = if (isSelected) CalendarType.selectedWeight else CalendarType.weekDayWeight,
                        color = when {
                            isSelected -> Color.White
                            isToday -> ModuleLife
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
                Spacer(Modifier.height(CalendarType.dotGap))
                // 点始终用分类色，选中不再换白（品牌粉回退色在白底上也看得见）。
                DayDot(if (hasEvent) dotColor else Color.Transparent)
            }
        }
    }
}

/** 星期表头的固定顺序：周一起（与月历格、[startOfWeekMonday] 同口径）。 */
private val WEEKDAY_ORDER = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY
)

/** 当天事件的主分类 → 日历点颜色（计划蓝/时间紫/记录绿/追踪青；无分类时回退品牌粉）。 */
@Composable
private fun categoryDotColor(categories: Set<String>): Color = when {
    categories.contains(CAT_PLAN) -> LifePlan
    categories.contains(CAT_TIME) -> LifeTime
    categories.contains(CAT_RECORD) -> LifeRecord
    categories.contains(CAT_TRACK) -> LifeTrack
    else -> ModuleLife
}

/** 周历格装饰：选中填品牌实心；今天未选中给 1dp 品牌淡描边；其余留空（设计稿 `.wn` / `.wn.today`）。 */
private fun weekCellDecor(isSelected: Boolean, isToday: Boolean): Modifier = when {
    isSelected -> Modifier.background(ModuleLife)
    isToday -> Modifier.border(1.dp, ModuleLife.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
    else -> Modifier
}

/** 周一为首：把任意日期折到本周周一。 */
internal fun startOfWeekMonday(date: LocalDate): LocalDate =
    date.minusDays(((date.dayOfWeek.value + 6) % 7).toLong())

/** 日历点（周历条 / 月历格共用）：5dp 圆点（CalendarType.dotSize）；无色时透明占位，行高不塌。 */
@Composable
private fun DayDot(color: Color) {
    Box(
        modifier = Modifier
            .size(CalendarType.dotSize)
            .clip(CircleShape)
            .background(color)
    )
}

// ───────────────────────── 卡片外壳 ─────────────────────────

/** 首屏白卡：圆角 shapes.large（16dp，与首页/账单同源）、页边距 16dp、内边距 14/16dp。 */
@Composable
private fun HomeCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        // 跟全局 Shapes.large（16dp）：与首页 / 账单同源，改主题时自动同步。
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        // 与首页/物品同口径：1dp outlineVariant 原值（首页 8 处、物品 6 处都不带 alpha）。
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            content()
        }
    }
}

/** 卡标题行：14sp Bold 主黑标题 + 左侧粉竖条 + 右侧可选动作（2026-12-15 用户要求收小一档）。 */
@Composable
private fun CardHead(
    title: String,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 2026-12-13 设计稿：标题左侧一条 3dp 品牌粉短竖条 + 主黑文字。
        // （此前为对齐通用 SectionHeader 改成纯灰标题，本轮按新稿推翻：竖条本身就是识别锚点，
        //  标题用主黑才能在有竖条时保持清楚，不再需要靠灰色弱化。）
        Box(
            Modifier
                // 参考图竖条实测 5×20px ÷1.269 ≈ 4×16dp（此前 3×14dp 偏短）。
                .size(width = 4.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(ModuleLife)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            title,
            // 2026-12-15 用户：除页面标题和日历卡外，其他黑色加粗字适当小一点 → 16sp 收到 14sp。
            fontSize = TypeScale.titleS,
            // 行高必须写死：不传 lineHeight 时 Text 会继承 LocalTextStyle 的 24sp，
            // 卡头因此被撑到 32dp、整块 40dp，而参考图卡头正文行只有 20dp（整块 28dp）。
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (action != null) {
            Spacer(Modifier.weight(1f))
            action()
        }
    }
}

// ───────────────────────── 今日安排 ─────────────────────────

/** 今日安排卡最多露几条：设计稿首屏示 3 条，其余进卡头「查看全部」。 */
private const val LIFE_AGENDA_PREVIEW = 3

/**
 * 今日安排卡（V27b）：卡头只写标题 + 查看全部（完成度条随「今日概览」一起删除，逾期移到独立卡）。
 * 行 = 左 24dp 勾选圈（44×42dp 热区，点按切换完成）→ 标题 14/700 + 副行「分类 · 下午 3:00」
 * → 右侧 32dp 粉底「…」进详情。行间**不画**分隔线，靠行距分开（2026-12-15 收紧凑：42dp 行高）。
 */
@Suppress("LongMethod")
@Composable
internal fun LifeAgendaCard(
    items: List<LifeItemDao.LifeBoardItemRow>,
    selectedDate: LocalDate,
    onOpenDetail: (Long) -> Unit,
    onToggleComplete: (Long) -> Unit,
    onOpenFullList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isToday = selectedDate == LocalDate.now()
    HomeCard(modifier = modifier) {
        CardHead(if (isToday) stringResource(R.string.life_board_agenda_today) else stringResource(R.string.life_home_agenda_on)) {
            TextAction(stringResource(R.string.life_home_view_all), onClick = onOpenFullList)
        }
        if (items.isEmpty()) {
            Text(
                stringResource(R.string.life_board_empty),
                fontSize = TypeScale.bodyM,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp, bottom = 10.dp)
            )
        } else {
            // 纯时间序（没填时刻的排最前）：已完成与未完成留在原位，时间轴才连贯。
            val sorted = remember(items) {
                items.sortedWith(compareBy(nullsFirst(naturalOrder())) { it.dueTime })
            }
            sorted.take(LIFE_AGENDA_PREVIEW).forEach { item ->
                AgendaTimelineRow(
                    item = item,
                    onOpenDetail = { onOpenDetail(item.itemId) },
                    onToggleComplete = { onToggleComplete(item.itemId) }
                )
            }
        }
    }
}

/** 卡头右侧文字动作（「查看全部 / 查看详情 / 全部查看」同一套：小字 + 细箭头）。 */
@Composable
private fun TextAction(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            // 只在左侧留热区 padding：右侧留白会让「查看全部」比下方条目（…胶囊 / 倒计时徽章 / 箭头）
            // 内缩 8dp，视觉上右边界对不齐（用户 2026-12-13 指出）。
            // 上下各 2dp：卡头行高由标题的 20dp 决定，这处不能反超（原 4dp + 默认 24sp 行高
            // 曾把卡头抬到 32dp，比参考图高 12dp）。
            .padding(start = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = TypeScale.bodyS, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * 今日安排条目（2026-12-13 设计稿）：
 * 左侧勾选圈（点按切换完成）→ 标题 +「分类 · 下午 3:00」副行 → 右侧粉底「…」按钮（进详情）。
 *
 * 推翻旧版：此前左侧是 36dp 分类图标、右侧是勾选圈，时间还单占 56dp 列。
 * 新稿把时间并入副行、勾选移到左侧，右侧让位给更多入口；分类色仍由日历点与三分类卡承载，
 * 行内不再重复一遍彩色图标。
 */
@Suppress("LongMethod")
@Composable
private fun AgendaTimelineRow(
    item: LifeItemDao.LifeBoardItemRow,
    onOpenDetail: () -> Unit,
    onToggleComplete: () -> Unit
) {
    val done = item.status == "COMPLETED"
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val subtitle = buildString {
        append(categoryChipLabel(item.category))
        item.dueTime?.let { append(" · ").append(agendaTimeLabel(it)) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onOpenDetail),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧完成圈：视觉 24dp、触控热区 44×42dp。2026-12-15 用户要求与逾期卡圆圈一致，
        // 原来是 28dp（比逾期卡 24dp 大一圈），随标题字号收到 14sp 后统一成 24dp。
        //
        // 这里**不能**再用 minimumInteractiveComponentSize()：它把**布局**撑到 48dp，
        // 行高因此变成 48 + 8×2 = 64dp —— 今日安排卡显高就出在这一处。
        // 热区高度 44→42dp + 去掉行上下 1dp padding：行高 46→42dp（用户「行间距紧凑一点点」）。
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(42.dp)
                .clip(CircleShape)
                .clickable(role = Role.Checkbox) {
                    haptics.performHapticFeedback(
                        if (done) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                    )
                    onToggleComplete()
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .then(
                        if (done) {
                            Modifier.background(ModuleLife)
                        } else {
                            Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = stringResource(R.string.life_item_toggle_complete),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            // 两行行高都写死：不传时两行各自继承 24sp，文字块 48dp、副行被推得离标题很远。
            // 2026-12-13 二次实测（渲染图 3px/dp，同串「老周生日」对参考图）：24+18 时
            // 标题墨迹底→副行墨迹顶 11.7dp、顶到顶 26.7dp，参考图 8.0dp / 23.2dp —— 偏松 3.5dp。
            // 每个 line box 多出来的 leading 上下各分一半，故 24+18 → 20+14 正好收 4dp。
            Text(
                item.title,
                fontSize = TypeScale.bodyM,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                fontSize = TypeScale.bodyS,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        // 右侧「…」：参考图圆底实测 39px÷1.269≈31dp（此前 44dp 大了一圈，在白卡上像个色块），
        // 三个 3dp 圆点、间距 3dp。
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(lifeTint(ModuleLife))
                .clickable(role = Role.Button, onClick = onOpenDetail)
                .clearAndSetSemantics { contentDescription = context.getString(R.string.more) },
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) {
                    Box(Modifier.size(3.dp).clip(CircleShape).background(ModuleLife))
                }
            }
        }
    }
}

/** 分类 → 图形（计划=旗、时间=钟、记录=书、追踪=史）。 */
private fun categoryIcon(category: String): ImageVector = when (category) {
    CAT_TIME -> Icons.Filled.Schedule
    CAT_RECORD -> Icons.Filled.MenuBook
    CAT_TRACK -> Icons.Filled.History
    else -> Icons.Filled.Flag
}

/**
 * 安排副行用的时刻：`dueTime`（分钟）→ 12 小时制「下午 3:00」/「上午 9:30」。
 * 与 [agendaTimeOf] 的 24 小时制并存：逾期卡副行仍用紧凑的 HH:mm，这里跟随设计稿。
 */
private fun agendaTimeLabel(dueTime: Int): String {
    val time = java.time.LocalTime.of(dueTime / 60, dueTime % 60)
    return java.time.format.DateTimeFormatter
        .ofPattern("a h:mm", Locale.getDefault()).format(time)
}

/** `dueTime`（分钟）→ `HH:mm`。 */
private fun agendaTimeOf(dueTime: Int): String {
    val h = (dueTime / 60).toString().padStart(2, '0')
    val m = (dueTime % 60).toString().padStart(2, '0')
    return "$h:$m"
}

// ───────────────────────── 分类入口（V27b 三分类 → V3 四分类） ─────────────────────────

/**
 * 分类入口（在日期卡内）：计划/时间/记录/追踪四块同档淡底格，块内 =
 * 24dp 分类图形 → **横排**分类名 → 该分类条数（靠右，12sp/700 —— 3 位数也不挤名称）。
 *
 * **块高 44dp**（2026-12-14 用户「胶囊高度是否可以适当调整」）：内容只有 24dp 图形与 12sp 文字，
 * 上下 8dp 内边距下实高 40dp，原先写死 56dp 等于每块多出 16dp 空白，看着像厚板而不是入口标签。
 * 44dp = 40dp 内容 + 上下各 2dp 余量，同时是触控下限（44~48dp）里的最小值；日期卡因此矮 12dp。
 * 设计稿 CSS 由 `24 + 9×2` 推出的自然高是 42dp，44dp 与它同一档。
 *
 * **口径（2026-12-14 用户定）**：数字 = 该分类下**全部未归档条目数**，不是「当天条数」。
 * 原先是 `scheduledOn(selectedDate)` 的当日计数（设计稿 v27b 的 "that category has that day"），
 * 实测下来一旦今天没排计划，入口全是 0 —— 用户看到「计划 0 / 时间 0 / 记录 0」而最近记录
 * 明明有几条，判定「不符合实际」。入口的语义是**进这个分类**，数字就该与该分类页列出的
 * 条数一致（同为 `status != ARCHIVED`），与「今日安排」卡的当日口径分开。
 *
 * 2026-12-13 设计稿：分类名由竖排改回横排（推翻 12-12 的竖排定案，以最新稿为准）；
 * 「数字靠右」沿用不变。块底色统一走 [lifeTint]（0.90 同档）。
 * 「三分类不动」指当时的竖排改版不跟随；V3 追加第四格「追踪」（等宽四分），结构不变。
 */
@Composable
internal fun LifeCategoryEntryRow(
    rows: List<LifeItemDao.LifeBoardItemRow>,
    onOpenCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val counts = remember(rows) {
        mapOf(
            CAT_PLAN to rows.count { it.category == CAT_PLAN },
            CAT_TIME to rows.count { it.category == CAT_TIME },
            CAT_RECORD to rows.count { it.category == CAT_RECORD },
            CAT_TRACK to rows.count { it.category == CAT_TRACK }
        )
    }
    val entries = listOf(
        Triple(CAT_PLAN, stringResource(R.string.life_category_plan), LifePlan),
        Triple(CAT_TIME, stringResource(R.string.life_category_time), LifeTime),
        Triple(CAT_RECORD, stringResource(R.string.life_category_record), LifeRecord),
        Triple(CAT_TRACK, stringResource(R.string.life_category_track), LifeTrack)
    )
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEach { (cat, label, color) ->
            CategoryEntryCell(
                category = cat,
                label = label,
                color = color,
                count = counts[cat] ?: 0,
                modifier = Modifier.weight(1f),
                onClick = { onOpenCategory(cat) }
            )
        }
    }
}

/** 单块分类入口格：图标 → 自适应分类名 → 条数（从 [LifeCategoryEntryRow] 抽出，压行数）。 */
@Composable
private fun CategoryEntryCell(
    category: String,
    label: String,
    color: Color,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(lifeTint(color))
            .clickable(role = Role.Button) { onClick() }
            // 横向内边距 8→6dp（V5 英文四格收紧）：四格后英文 "Records" 在 8sp 自适应下仍临界，
            // 每一滴宽度都要省；中文两字毫无压力。
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标 20dp（V4 真机反馈收紧）：24dp 是三格时代的尺寸——V3 扩为四格后每格
        // 宽度缩了约 1/4，24dp 图标把分类名与计数挤得太紧（真机截图圈出反馈）。
        // 收回 20dp：Material 图标画在 24dp 网格上自带约 2dp 内缩，20dp 实际墨迹约
        // 16dp，仍高于 12sp 文字的墨迹，层级未失；四格的横向空间先让给文字。
        Icon(categoryIcon(category), contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(4.dp))
        // 2026-12-13 设计稿：分类名横排（推翻 12-12 的竖排定案——以最新设计稿为准）。
        // 2026-12-15 英文 "Records" 在窄格子里被省略成 "Rec..."：改用 BasicText +
        // TextAutoSize，放不下时自动缩小字号（12sp → 最低 9sp），不折行；
        // 中文两字 12sp 照常不缩。min 取 9sp 是为 393dp 屏宽下 "Records" 仍能完整显示。
        // V5 四格后每格再窄 ~20dp：min 降至 8sp、内边距 6dp、图标间隙收 4dp、溢出改
        // Ellipsis（裁不到时至少留省略号）；本 PR 同时把 en「追踪」缩短为 "Track"。存量
        // "Records" 属上游文案，四格下的空间问题已在 PR 评论提请维护者决策。
        BasicText(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = TypeScale.labelM,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 8.sp,
                maxFontSize = TypeScale.labelM,
                stepSize = 0.5.sp
            )
        )
        Spacer(Modifier.width(4.dp))
        Text(
            count.toString(),
            // 12sp：块内留给数字的宽度只有约 24dp，14sp 的 3 位数（120）仍会把
            // 中文名挤成「计…」（渲染实测）；12sp Bold 三位约 23dp，刚好放得下，
            // 层级由 Bold 对 Medium（名称 12sp）承担。
            fontSize = TypeScale.countCompact,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

// ───────────────────────── 逾期独立卡（V27b） ─────────────────────────

/**
 * 逾期独立卡：淡粉底 + 与其他白卡同款描边。卡头 = 警告三角 +「逾期 N 条」+
 * 右侧「立即处理」实心胶囊；行 =「· 昨天 HH:mm  名称」+ 完成圈（照参考无副行、无图标）。
 *
 * 2026-12-13：调用方在 items 为空时**整卡不渲染**，本组件只处理有逾期的情况；
 * 旧版空态占位「暂无逾期事项」已移除（用户要求：没有逾期事项就不显示）。
 */
@Suppress("LongMethod")
@Composable
internal fun LifeOverdueCard(
    items: List<LifeItemDao.LifeBoardItemRow>,
    /** 用于文案限定：选中过去日期时逾期列表已剔除该日的条目（口径与完整页同源）。 */
    selectedDate: LocalDate,
    onOpenList: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onToggleComplete: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val overdue = MaterialTheme.colorScheme.error
    // 白底卡 + 局部红（图标/标题/数量/处理按钮）：与首页的警示方式同构。
    // 此前整卡 lerp 成浅红，一张卡改变整屏色温，是与账单页「稳重」气质脱节的原因之一。
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = overdue,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    // 选中非今日时数量不含该日已排入的条目，文案必须说明，否则用户对不上账。
                    stringResource(
                        if (selectedDate == LocalDate.now()) {
                            R.string.life_board_overdue_total
                        } else {
                            R.string.life_board_overdue_total_excluding
                        },
                        items.size
                    ),
                    fontSize = TypeScale.bodyS,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = overdue
                )
                Spacer(Modifier.weight(1f))
                // 2026-12-15 用户：实心填充 + 胶囊贴合文字（横 8dp、竖 4dp，去掉描边）；
                // 行高写死 16sp 才有 24dp 的胶囊高，否则继承 24sp 行高会被撑到 32dp、文字发虚不居中。
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(overdue)
                        .clickable(role = Role.Button, onClick = onOpenList)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.life_home_overdue_handle),
                        fontSize = TypeScale.bodyS,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            items.take(LIFE_AGENDA_PREVIEW).forEach { item ->
                // 2026-12-15 用户：卡头与条目之间行间距过大（原 10dp + 继承 24sp 行高）→ 收到 4dp。
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) { onOpenDetail(item.itemId) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val whenText = remember(item.dueDate) {
                        item.dueDate?.let { formatTimeAgo(ctx, it) } ?: ""
                    }
                    val timeText = item.dueTime?.let { " " + agendaTimeOf(it) } ?: ""
                    Text(
                        "·  $whenText$timeText",
                        fontSize = TypeScale.bodyS,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = overdue,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        item.title,
                        fontSize = TypeScale.bodyM,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    // 与今日安排行同法：44dp 外框承载热区 + 24dp 视觉圈。
                    // 这里原先用 minimumInteractiveComponentSize()，它把**布局**抬到 48dp，
                    // 逾期行因此每条约 48dp 高（文字块只有 20dp），卡片被撑得比设计稿松。
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Checkbox) { onToggleComplete(item.itemId) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────── 生活事件卡（V27b） ─────────────────────────

/**
 * 生活事件卡：每年重复的生日/纪念日两条，模板色圆底图标 + 名称 +「N 天后」模板色胶囊。
 * 取 [boardRows] 里 repeatYearly 的前两条；点进详情。
 */
@Suppress("LongMethod")
@Composable
internal fun LifeEventsCard(
    rows: List<LifeItemDao.LifeBoardItemRow>,
    onOpenDetail: (Long) -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val events = remember(rows) { rows.filter { it.repeatYearly }.take(2) }
    if (events.isEmpty()) return
    HomeCard(modifier = modifier) {
        CardHead(stringResource(R.string.life_home_life_events)) {
            TextAction(stringResource(R.string.life_home_view_all), onClick = onOpenAll)
        }
        events.forEachIndexed { index, row ->
            if (index > 0) {
                // 相邻条目之间一条极淡的分隔线，**从文字列起**（不穿过图标列），右侧顶到卡片内容边。
                // 居中口径照账单明细（BillListItem：线随行走、上下留白等量，不单独垫在一侧）：
                // 行高 36dp 由 36dp 图标圆底撑起，日期墨迹底距行底约 4dp、下一条标题墨迹顶约 5dp，
                // 线前 5dp、线后 4dp —— 两侧到墨迹各约 9dp。
                Spacer(Modifier.height(5.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    thickness = 1.dp,
                    color = ModuleLife.copy(alpha = 0.09f)
                )
                Spacer(Modifier.height(4.dp))
            }
            val color = identityColor(row.color)
            val bg = lifeTint(color)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { onOpenDetail(row.itemId) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    // 2026-12-15 用户要求与最近记录图标大小一致：统一 36dp 圆底 + 18dp 图标
                    // （随标题字号收到 14sp 后 44dp 圆底偏重）。
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(bg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(iconFor(row.icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    // 两行行高写死（同今日安排行）：不传时各自继承 24sp，文字块 48dp，
                    // 副行与标题被拉开、卡片整体比参考图高一截。20+14 见今日安排行那段实测。
                    Text(
                        row.title,
                        fontSize = TypeScale.bodyM,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // 2026-12-13 设计稿：日期放在标题**下方**一行（此前完全没有）。
                    // 与徽标同源走 nextYearlyOccurrence，农历开关也一致，不会两处算出不同日子。
                    val nextDate = remember(row, LocalDate.now()) {
                        yearlyNextDate(row.fieldsConfig, row.fieldsData, LocalDate.now())
                    }
                    if (nextDate != null) {
                        // 走 life_board_agenda_date（"%1$d月%2$d日 %3$s" / en "%1$d/%2$d %3$s"）：
                        // 此前手拼「月」「日」两个汉字，英文界面会显示「12月20日 Sun」。
                        Text(
                            stringResource(
                                R.string.life_board_agenda_date,
                                nextDate.monthValue,
                                nextDate.dayOfMonth,
                                stringResource(weekdayShortRes(nextDate.dayOfWeek))
                            ),
                            fontSize = TypeScale.bodyS,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                // today 进键：跨零点后徽标要扣减（LocalDate equals 同日不重算）。
                val countdownDays = remember(row, LocalDate.now()) {
                    yearlyCountdownDays(row.fieldsConfig, row.fieldsData, LocalDate.now())
                }
                if (countdownDays != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(bg)
                            // 参考图胶囊 61×28dp：12sp 文本 + 上下各 5dp + 圆角 → 28dp 高。
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            yearlyCountdownLabel(countdownDays),
                            fontSize = TypeScale.bodyS,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────── 最近记录 ─────────────────────────

/** 最近记录：取 boardRows 里 updatedAt 最新的 3 条，记录绿圆底书图标 + 标题/相对时间 + 箭头。 */
@Suppress("LongMethod")
@Composable
internal fun LifeRecentCard(
    rows: List<LifeItemDao.LifeBoardItemRow>,
    onOpenDetail: (Long) -> Unit,
    onOpenFullList: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val latest = remember(rows) { rows.sortedByDescending { it.updatedAt }.take(3) }
    val ctx = LocalContext.current
    HomeCard(modifier = modifier) {
        CardHead(stringResource(R.string.life_home_recent)) {
            TextAction(stringResource(R.string.life_home_view_all), onClick = onOpenFullList)
        }
        if (latest.isEmpty()) {
            Text(
                stringResource(R.string.life_home_recent_empty),
                fontSize = TypeScale.bodyM,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            val thumbBg = lifeTint(LifeRecord)
            latest.forEachIndexed { index, row ->
                if (index > 0) {
                    // 参考图这三行之间**没有**分隔线（生活事件卡才有），只靠行高留白分开。
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onOpenDetail(row.itemId) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        // 2026-12-15 用户要求与生活事件卡图标大小一致：两卡统一 36dp 圆底 + 18dp 图标。
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(thumbBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = LifeRecord,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        // 最近记录标题与生活事件标题同级（2026-12-15 统一 14sp Bold，与事件卡同档）。
                        // 此前这里用 bodyM(14sp) Medium，比事件卡小一档，两卡并排看就「不一致」。
                        // 两行行高写死（20+14，同另两张卡）：否则默认 24sp 会把文字块撑到 48dp。
                        Text(
                            row.title,
                            fontSize = TypeScale.bodyM,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            formatTimeAgo(ctx, row.updatedAt),
                            fontSize = TypeScale.bodyS,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// ───────────────────────── 追踪汇总（第四分类） ─────────────────────────

/**
 * 首页「追踪」汇总卡（V3 起，V4 真机反馈调形）：每个**有记录**的追踪事项一行——
 * 名称 + 累计次数 + 距上次 N 天（0 起算：当天记过 = 0，昨天记过 = 1）。
 * 只展示统计级信息（事件明细与五格统计留在事项详情页）；**默认展示最近 2 条**
 * （按最近发生排序），卡头「查看全部」进追踪分类页看完整列表；创建入口留在
 * 分类页 FAB 与首页 FAB 面板。空列表由调用方整卡不渲染（同逾期卡定案）。
 */
@Composable
internal fun LifeTrackCard(
    topics: List<LifeItemDao.TrackTopicSummaryRow>,
    onOpenDetail: (Long) -> Unit,
    onOpenViewAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    // DAO 已按最近发生倒序；首页只给「最近在记」的两个事项，其余进分类页看。
    val shown = remember(topics) { topics.take(TRACK_CARD_ROW_LIMIT) }
    HomeCard(modifier = modifier) {
        CardHead(stringResource(R.string.life_category_track)) {
            TextAction(stringResource(R.string.life_home_view_all), onClick = onOpenViewAll)
        }
        shown.forEachIndexed { index, topic ->
            if (index > 0) {
                // 与最近记录卡同口径：行间只靠行高留白，不画分隔线。
                Spacer(Modifier.height(8.dp))
            }
            TrackTopicRow(topic = topic, onOpenDetail = onOpenDetail)
        }
    }
}

/** 汇总卡默认行数：只给「最近在记」的事项，完整列表走卡头「查看全部」。 */
private const val TRACK_CARD_ROW_LIMIT = 2

/** 单个追踪事项行：青色圆底史图标 + 名称 / 统计副行 + 箭头（与最近记录卡同档视觉）。 */
@Composable
private fun TrackTopicRow(
    topic: LifeItemDao.TrackTopicSummaryRow,
    onOpenDetail: (Long) -> Unit
) {
    // 「距上次」口径（V4 真机反馈定）：当天记过 = 0，昨天记过 = 1，统一数字表述；
    // 与详情页「上次 N 天前」同数据源（天数差），只是首页要直白的间隔计数。
    val daysAgo = remember(topic.lastAt) {
        val lastDate = Instant.ofEpochMilli(topic.lastAt).atZone(ZoneId.systemDefault()).toLocalDate()
        ChronoUnit.DAYS.between(lastDate, LocalDate.now()).toInt()
    }
    val lastText = pluralStringResource(R.plurals.life_track_card_last_days, daysAgo, daysAgo)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { onOpenDetail(topic.topicId) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(lifeTint(LifeTrack)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.History,
                contentDescription = null,
                tint = LifeTrack,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                topic.title,
                fontSize = TypeScale.bodyM,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                stringResource(R.string.life_track_card_total, topic.eventCount) + " · " + lastText,
                fontSize = TypeScale.bodyS,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(16.dp)
        )
    }
}

// ───────────────────────── 月历浮层 ─────────────────────────

/** 滑动翻月口径同账单页 `CalendarView`，但页数加倍到 ±100 年：年月快选要能跳得远。 */
private const val LIFE_CAL_PAGE_COUNT = 2400
private const val LIFE_CAL_CENTER_PAGE = LIFE_CAL_PAGE_COUNT / 2

/**
 * 周历条的页数：同样覆盖 ±100 年（约 10440 周 / 2），保证日期弹层能把任意选中日带到对应周。
 * 一周一页，中间页 = 首次进入时的那一周（见 [LifeWeekStrip] 的 anchorWeek）。
 */
private const val LIFE_WEEK_PAGE_COUNT = 10440
private const val LIFE_WEEK_CENTER_PAGE = LIFE_WEEK_PAGE_COUNT / 2

/** 周 → 页号：以 [anchorWeek] 为中间页，相差几周就偏几页。 */
private fun weekPageOf(anchorWeek: LocalDate, week: LocalDate): Int =
    (LIFE_WEEK_CENTER_PAGE + ChronoUnit.WEEKS.between(anchorWeek, week)).toInt()

/** 月历固定 6 行：前后用相邻月的灰字填满，滑动切月时容器高度恒定、不会一页高一页矮。 */
private const val LIFE_CAL_ROWS = 6
private const val LIFE_CAL_COLS = 7

/** 浮层当前展示哪一层：日期网格 / 年月快选 / 年份快选。 */
internal enum class LifeCalStage { CALENDAR, MONTH, YEAR }

/** 「近三月」的可选下界：今天往前推 2 个月的第一天（含本月共 3 个自然月）。 */
internal fun nearThreeStart(today: LocalDate): LocalDate =
    today.minusMonths(2).withDayOfMonth(1)

/**
 * tab 高亮由视图状态派生：两者若各存一份状态，切换时会出现「高亮在自定义、视图却是月历」。
 * 月历视图分「本月 / 近三月」两档，所以还要看范围开关。
 */
internal fun tabIndexOf(stage: LifeCalStage, nearThreeMonths: Boolean): Int = when (stage) {
    LifeCalStage.CALENDAR -> if (nearThreeMonths) 1 else 0
    LifeCalStage.YEAR -> 2
    LifeCalStage.MONTH -> 3
}

/**
 * 日期网格下方的分类图例（计划蓝 / 记录绿 / 时间紫）。
 * 与日历点、三分类入口同一组颜色，方便把点和对上类。
 */
@Composable
private fun LifeCalLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            stringResource(R.string.life_category_plan) to LifePlan,
            stringResource(R.string.life_category_record) to LifeRecord,
            stringResource(R.string.life_category_time) to LifeTime
        ).forEachIndexed { i, (label, color) ->
            if (i > 0) {
                Spacer(Modifier.width(10.dp))
                Text("|", fontSize = TypeScale.bodyS, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.width(10.dp))
            }
            Box(Modifier.size(6.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = TypeScale.bodyS, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 日期选择弹层的四个 tab。
 *
 * 2026-12-13 设计稿：浅灰胶囊容器 + 四等分 tab，选中项粉色实心胶囊
 * （推翻 12-12 的「文字 + 下划线」版——以最新设计稿为准）。四等分天然不会横向溢出，
 * 因此也不需要之前的 horizontalScroll 兜底。
 */
@Composable
private fun LifeCalTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SlidingSegmentedToggle(
        options = labels.map { label ->
            SlidingSegmentedOption(
                label = label,
                indicatorColor = ModuleLife,
                selectedTextColor = Color.White
            )
        },
        selectedIndex = selected,
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        trackShape = RoundedCornerShape(999.dp),
        itemShape = RoundedCornerShape(999.dp),
        layout = SlidingSegmentedLayout(trackPadding = 4.dp, itemSpacing = 0.dp, itemPaddingVertical = 8.dp),
        typography = SlidingSegmentedTypography(
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = TypeScale.bodyS),
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedFontWeight = FontWeight.Bold,
            unselectedFontWeight = FontWeight.Medium
        )
    )
}

/**
 * 选择日期弹层内容（V27b，由窗口级 ModalBottomSheet 承载）：抓手 +「选择日期」+ 关闭 /
 * 四 tab（本月·近三月·今年·自定义）/ ‹ 年月 › / 6×7 日期格 / 返回今天 + 确定。
 * **temp 选中、确定才生效**：点日期只改本地 [tempDate]，点「确定」才回调 [onConfirm]。
 *
 * 翻月仍走 HorizontalPager（±100 年）；点年月标题进「年月/年份快选」三层 stage。
 */
@Suppress("LongMethod")
@Composable
internal fun LifeMonthPopup(
    selectedDate: LocalDate,
    dayMap: Map<LocalDate, LifeCalendarViewModel.DayCalInfo>,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val baseMonth = remember { YearMonth.from(selectedDate) }
    val pagerState = rememberPagerState(initialPage = LIFE_CAL_CENTER_PAGE) { LIFE_CAL_PAGE_COUNT }
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf(LifeCalStage.CALENDAR) }
    // 「近三月」与「本月」都是月历视图，靠它区分；范围限制也只在这个模式下生效。
    var nearThreeMonths by remember { mutableStateOf(false) }
    var pickerYear by remember { mutableIntStateOf(baseMonth.year) }
    var tempDate by remember { mutableStateOf(selectedDate) }
    // 四个 tab 都有真实行为（参考图样式）：
    // 本月 = 跳回当前月并选中今天；**近三月 = 可选范围收窄到今天往前 3 个月**（范围外日期格淡出不可点）；
    // 今年 = 年份快选；自定义 = 年月快选。近三月与本月共用 CALENDAR 视图，靠 [nearThreeMonths] 区分。
    val tabLabels = listOf(
        stringResource(R.string.life_calendar_tab_this_month),
        stringResource(R.string.life_calendar_tab_near_three),
        stringResource(R.string.life_calendar_tab_this_year),
        stringResource(R.string.life_calendar_tab_custom)
    )

    val minPickerYear = baseMonth.year - LIFE_CAL_CENTER_PAGE / 12
    val maxPickerYear = baseMonth.year + LIFE_CAL_CENTER_PAGE / 12

    fun monthAt(page: Int): YearMonth =
        baseMonth.plusMonths((page - LIFE_CAL_CENTER_PAGE).toLong())

    fun jumpTo(target: YearMonth) {
        val page = (LIFE_CAL_CENTER_PAGE + ChronoUnit.MONTHS.between(baseMonth, target)).toInt()
            .coerceIn(0, LIFE_CAL_PAGE_COUNT - 1)
        scope.launch {
            if (abs(page - pagerState.currentPage) <= 2) {
                pagerState.animateScrollToPage(page)
            } else {
                pagerState.scrollToPage(page)
            }
        }
    }

    fun onTabClick(i: Int) {
        when (i) {
            0 -> {
                nearThreeMonths = false
                stage = LifeCalStage.CALENDAR
                tempDate = today
                jumpTo(YearMonth.from(today))
            }
            1 -> {
                nearThreeMonths = true
                stage = LifeCalStage.CALENDAR
                // 已选日期落在范围外时收到今天：否则确认后拿回一个「看不见也改不了」的日期。
                if (tempDate.isBefore(nearThreeStart(today))) tempDate = today
                jumpTo(YearMonth.from(today))
            }
            2 -> stage = LifeCalStage.YEAR
            else -> stage = LifeCalStage.MONTH
        }
    }

    val shownMonth = monthAt(pagerState.settledPage)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .animateContentSize()
    ) {
        // 抓手
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
        )
        Spacer(Modifier.height(12.dp))
        // 标题 + 关闭
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.life_calendar_select_date),
                fontSize = TypeScale.titleL,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.life_calendar_close_picker),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // tab 常驻三个 stage 共用（参考图：文字 + 下划线，比实心胶囊轻）：
        // ① 快选面板里的关闭 × 因此可以去掉——tab 本身就是返回路径，两个 × 并排是重复语义；
        // ② 高亮由 stage 派生而非另存状态，切换 stage 时不会出现「高亮在自定义、视图却是月历」。
        LifeCalTabs(
            labels = tabLabels,
            selected = tabIndexOf(stage, nearThreeMonths),
            onSelect = ::onTabClick
        )
        Spacer(Modifier.height(10.dp))
        when (stage) {
            LifeCalStage.CALENDAR -> {
                // 年月导航：点标题进快选；左右箭头翻月。
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { jumpTo(shownMonth.minusMonths(1)) }) {
                        Icon(
                            Icons.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.life_calendar_prev_year),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) {
                                pickerYear = shownMonth.year
                                stage = LifeCalStage.MONTH
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.life_weekly_calendar_month_header, shownMonth.year, shownMonth.monthValue),
                            fontSize = TypeScale.titleL,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.life_calendar_pick_month),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = { jumpTo(shownMonth.plusMonths(1)) }) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.life_calendar_next_year),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                CalendarType.CalendarFontScale { LifeCalWeekHeader() }
                Spacer(Modifier.height(CalendarType.headerGap))
                // 格圆按实际宽度封顶：分屏 / 窄屏时跟着列宽缩，不压相邻列（见 CalendarType.monthCircle）。
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cellSize = CalendarType.monthCircle(maxWidth / LIFE_CAL_COLS)
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((cellSize + CalendarType.dotBlock) * LIFE_CAL_ROWS),
                        key = { it }
                    ) { page ->
                        LifeCalMonthPage(
                            month = monthAt(page),
                            selectedDate = tempDate,
                            today = today,
                            dayMap = dayMap,
                            onSelectDate = { tempDate = it },
                            minSelectable = if (nearThreeMonths) nearThreeStart(today) else null,
                            cellSize = cellSize
                        )
                    }
                }
                // 图例只跟着月历出现：年份/月份快选里没有日期点，挂图例没有对应内容。
                Spacer(Modifier.height(10.dp))
                LifeCalLegend()
            }
            LifeCalStage.MONTH -> LifeCalMonthPicker(
                year = pickerYear,
                highlightedMonth = shownMonth.monthValue,
                canPrevYear = pickerYear > minPickerYear,
                canNextYear = pickerYear < maxPickerYear,
                onYearStep = { pickerYear = (pickerYear + it).coerceIn(minPickerYear, maxPickerYear) },
                onYearLabelClick = { stage = LifeCalStage.YEAR },
                // 手动选了月份就是要看那个月：必须退出「近三月」范围，否则回来时 tab 仍高亮近三月、
                // 而该月整月在范围外全灰不可点（首版漏了这行，选个半年前的月份会得到一屏灰格）。
                onPickMonth = { month ->
                    nearThreeMonths = false
                    jumpTo(YearMonth.of(pickerYear, month))
                    stage = LifeCalStage.CALENDAR
                }
            )
            LifeCalStage.YEAR -> LifeCalYearPicker(
                anchorYear = pickerYear,
                yearRange = minPickerYear..maxPickerYear,
                onPickYear = { year ->
                    pickerYear = year
                    stage = LifeCalStage.MONTH
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        // 底部：返回今天（浅粉胶囊）+ 确定（实心）。
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(lifeTint(ModuleLife))
                    .clickable(role = Role.Button) { tempDate = today }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 参考图：返回今天带日历图标，与右侧「确定」在视觉重量上区分开
                Icon(
                    Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = ModuleLife,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.life_calendar_back_today),
                    fontSize = TypeScale.bodyM,
                    fontWeight = FontWeight.Medium,
                    color = ModuleLife
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(ModuleLife)
                    .clickable(role = Role.Button) { onConfirm(tempDate) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.life_calendar_confirm),
                    fontSize = TypeScale.bodyM,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

/** 星期头（周一打头，与周历条同口径）。 */
@Composable
private fun LifeCalWeekHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        // 单字表头（参考图样式）：7 列每列只有 1/7 屏宽，"周一"两字会把格子压窄、数字看着更挤。
        // 首页周历条仍用"周一"长版（那里横向更宽松），所以另起一组 key 而不是改旧值。
        listOf(
            R.string.life_cal_weekday_mon,
            R.string.life_cal_weekday_tue,
            R.string.life_cal_weekday_wed,
            R.string.life_cal_weekday_thu,
            R.string.life_cal_weekday_fri,
            R.string.life_cal_weekday_sat,
            R.string.life_cal_weekday_sun
        ).forEach {
            Text(
                stringResource(it),
                fontSize = CalendarType.headerSize,
                fontWeight = CalendarType.headerWeight,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * 一页 = 一个月：固定 6 行，月初前 / 月末后用相邻月的灰字补满。
 *
 * 灰字**也是可选日期**：点它直接选中那天（浮层随即收起、看板切过去）——用户点的是具体
 * 数字，期望就是看那天，不是"把这一页翻一下"。
 */
@Suppress("LongMethod")
@Composable
private fun LifeCalMonthPage(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    dayMap: Map<LocalDate, LifeCalendarViewModel.DayCalInfo>,
    onSelectDate: (LocalDate) -> Unit,
    /** 格圆直径：外层按实际列宽封顶后的值（见 [CalendarType.monthCircle]）。 */
    cellSize: Dp,
    /** 「近三月」模式下的可选下界；null = 不限制（本月/自定义）。 */
    minSelectable: LocalDate? = null
) {
    val first = month.atDay(1)
    // 周一打头：周一 value=1，故前补 (value-1) 天。
    val gridStart = first.minusDays((first.dayOfWeek.value - 1).toLong())
    Column(modifier = Modifier.fillMaxWidth()) {
        for (row in 0 until LIFE_CAL_ROWS) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until LIFE_CAL_COLS) {
                    val date = gridStart.plusDays((row * LIFE_CAL_COLS + col).toLong())
                    val inMonth = YearMonth.from(date) == month
                    val isSelected = inMonth && date == selectedDate
                    val isToday = inMonth && date == today
                    val hasEvent = (dayMap[date]?.count ?: 0) > 0
                    // 圆点色在调用侧一次算好（选中不变色 / 相邻月压淡 / 今天品牌点），
                    // 格子里只管画——少一个参数，也少一条状态分支。
                    val dotColor = calDayDotColor(
                        inMonth = inMonth,
                        hasEvent = hasEvent,
                        isToday = isToday,
                        dotColor = categoryDotColor(dayMap[date]?.categories.orEmpty())
                    )
                    // 日号只钳制到 1.3x（见 CalendarType.maxFontScale）。
                    CalendarType.CalendarFontScale {
                        LifeCalDayCell(
                            day = date.dayOfMonth,
                            inMonth = inMonth,
                            isSelected = isSelected,
                            isToday = isToday,
                            dotColor = dotColor,
                            enabled = minSelectable == null || !date.isBefore(minSelectable),
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f),
                            cellSize = cellSize
                        )
                    }
                }
            }
        }
    }
}

/**
 * 日期圆下方圆点的配色：分类色 / 相邻月压淡 / 今天品牌点。
 *
 * 选中**不再影响点**——点已经移出选中圆，落在卡片底色上，红 / 绿 / 蓝 / 紫
 * 都能保持原本语义（2026-12-14 用户：「选中日期，点就失去原本状态了」）。
 */
private fun calDayDotColor(
    inMonth: Boolean,
    hasEvent: Boolean,
    isToday: Boolean,
    dotColor: Color
): Color = when {
    !inMonth && hasEvent -> dotColor.copy(alpha = 0.3f)
    hasEvent -> dotColor
    isToday -> ModuleLife
    else -> Color.Transparent
}

/**
 * 日期格：选中 = 品红**实心圆包日号 + 白字**（参考图样式，比描边更明确）；今天 = 品红字；
 * 相邻月 = 38% 灰字。事件点固定在圆下方的点行里，选中只换圆底与字色，不碰点。
 *
 * 字号 / 粗细 / 直径全部来自 [CalendarType]（与账单页日历同一套）：日号 16sp（周 / 月同档）、
 * 格圆 40dp（按列宽封顶）；普通日 Normal、今天 Medium、选中 Bold。两页在周历条 / 月历之间切换时，
 * 同样的状态不会一大一小、一粗一细。点行高 [CalendarType.dotBlock] 恒定，有没有点都不影响日号位置。
 */
@Composable
private fun LifeCalDayCell(
    day: Int,
    inMonth: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    /** 已算好的圆点色（见 [calDayDotColor]）；无色时由 [DayDot] 画透明占位。 */
    dotColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 格圆直径：外层按列宽封顶后的值，默认取 [CalendarType.monthCell]。 */
    cellSize: Dp = CalendarType.monthCell,
    /** false = 超出「近三月」范围：整体淡出且不可点（不动颜色分支，避免再抬复杂度）。 */
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .height(cellSize + CalendarType.dotBlock)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 选中底只包日号；点永远在圆下方的卡片底色上。点击与波纹也只覆盖日号圆。
            Box(
                modifier = Modifier
                    .size(cellSize)
                    .clip(CircleShape)
                    .then(if (isSelected) Modifier.background(ModuleLife) else Modifier)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    day.toString(),
                    fontSize = CalendarType.daySize,
                    fontWeight = when {
                        isSelected -> CalendarType.selectedWeight
                        isToday -> CalendarType.todayWeight
                        else -> CalendarType.monthDayWeight
                    },
                    color = when {
                        isSelected -> Color.White
                        isToday -> ModuleLife
                        !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            Spacer(Modifier.height(CalendarType.dotGap))
            // 颜色由调用侧按「相邻月 / 今天 / 分类」算好，选中不改色，这里只画。
            DayDot(dotColor)
        }
    }
}

/** 年月快选：切年（左右箭头 / 点年份进年份快选）+ 12 月网格。箭头到可滑区间边界即置灰。 */
@Suppress("LongMethod")
@Composable
private fun LifeCalMonthPicker(
    year: Int,
    highlightedMonth: Int,
    canPrevYear: Boolean,
    canNextYear: Boolean,
    onYearStep: (Int) -> Unit,
    onYearLabelClick: () -> Unit,
    onPickMonth: (Int) -> Unit
) {
    LifeCalPickerHeader(
        title = stringResource(R.string.life_calendar_year_label, year),
        onCenterClick = onYearLabelClick,
        onPrev = { onYearStep(-1) },
        onNext = { onYearStep(1) },
        canPrev = canPrevYear,
        canNext = canNextYear
    )
    Spacer(Modifier.height(6.dp))
    for (row in 0 until 3) {
        Row(modifier = Modifier.fillMaxWidth()) {
            for (col in 0 until 4) {
                val month = row * 4 + col + 1
                LifeCalPickerChip(
                    label = stringResource(R.string.life_calendar_month_label, month),
                    picked = month == highlightedMonth,
                    onClick = { onPickMonth(month) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** 年份快选：12 年一屏，锚在选中年所在那一屏；点年份回到年月快选。 */
@Composable
private fun LifeCalYearPicker(
    anchorYear: Int,
    yearRange: IntRange,
    onPickYear: (Int) -> Unit
) {
    // 12 年一屏：向下取整到该屏起点；上下界跟可滑动区间一致，翻不到选不了的年份。
    var pageStart by remember(anchorYear) {
        mutableIntStateOf(
            (anchorYear - anchorYear.mod(12)).coerceIn(yearRange.first, yearRange.last - 11)
        )
    }
    LifeCalPickerHeader(
        title = stringResource(R.string.life_calendar_year_range, pageStart, pageStart + 11),
        onCenterClick = null,
        onPrev = { pageStart = (pageStart - 12).coerceAtLeast(yearRange.first) },
        onNext = { pageStart = (pageStart + 12).coerceAtMost(yearRange.last - 11) },
        canPrev = pageStart > yearRange.first,
        canNext = pageStart < yearRange.last - 11
    )
    Spacer(Modifier.height(6.dp))
    for (row in 0 until 4) {
        Row(modifier = Modifier.fillMaxWidth()) {
            for (col in 0 until 3) {
                val year = pageStart + row * 3 + col
                LifeCalPickerChip(
                    label = year.toString(),
                    picked = year == anchorYear,
                    onClick = { onPickYear(year) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** 快选面板的标题行：`‹ 2026年 ›  ✕`；中间文字可点（年月 → 年份），文字为 null 时不可点。
 *  切页箭头到边后经 [canPrev]/[canNext] 置灰停用，不做「点了没反应」的死按钮。 */
@Composable
private fun LifeCalPickerHeader(
    title: String,
    onCenterClick: (() -> Unit)?,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    canPrev: Boolean = true,
    canNext: Boolean = true
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LifeCalArrow(
            icon = Icons.Filled.KeyboardArrowLeft,
            descRes = R.string.life_calendar_prev_year,
            enabled = canPrev,
            onClick = onPrev
        )
        Text(
            title,
            fontSize = TypeScale.titleS,
            fontWeight = FontWeight.Bold,
            color = if (onCenterClick != null) ModuleLife else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onCenterClick != null) {
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onCenterClick)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 4.dp)
        )
        LifeCalArrow(
            icon = Icons.Filled.KeyboardArrowRight,
            descRes = R.string.life_calendar_next_year,
            enabled = canNext,
            onClick = onNext
        )
    }
}

/** 快选面板里的圆角小格（月份 / 年份共用）。 */
@Composable
private fun LifeCalPickerChip(
    label: String,
    picked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        label,
        fontSize = TypeScale.note,
        fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
        color = if (picked) ModuleLife else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = modifier
            .padding(3.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (picked) {
                    Modifier
                        .background(ModuleLife.copy(alpha = 0.08f))
                        .border(1.dp, ModuleLife, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 9.dp)
    )
}

/** 面板标题行的圆形小箭头（28dp 触达，视觉 18dp）；[enabled]=false 时置灰停用（30% 透明，同文件灰字口径）。 */
@Composable
private fun LifeCalArrow(icon: ImageVector, descRes: Int, onClick: () -> Unit, enabled: Boolean = true) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = if (enabled) stringResource(descRes) else null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(18.dp)
        )
    }
}

// ───────────────────────── 首屏容器 ─────────────────────────

/**
 * 首屏滚动容器（V27b）：日期卡（日期行 + 周历 + 三分类入口）→ [逾期（仅当有逾期事项）] →
 * 今日安排 → 生活事件 → 最近记录。每块走 [AnimatedCard] 依次入场（index 递增，50ms 错峰）；
 * 逾期卡不渲染时 index 会跳过 1，只让后面几块入场晚一档，不影响功能。
 * 日期选择弹层由 LifeScreen 以窗口级 ModalBottomSheet 托管，不在这里。
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
internal fun LifeHomeContent(
    innerPadding: PaddingValues,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    dayMap: Map<LocalDate, LifeCalendarViewModel.DayCalInfo>,
    scheduledItems: List<LifeItemDao.LifeBoardItemRow>,
    boardRows: List<LifeItemDao.LifeBoardItemRow>,
    overdueItems: List<LifeItemDao.LifeBoardItemRow>,
    /** 追踪汇总卡：每个有记录的追踪事项一行（空列表时整卡不渲染，同逾期卡定案）。 */
    trackTopics: List<LifeItemDao.TrackTopicSummaryRow> = emptyList(),
    onOpenCalendar: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onSetItemStatus: (Long, Boolean?) -> Unit,
    onOpenFullList: (LifeFullListMode, Long) -> Unit,
    onOpenCategory: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(top = 2.dp)
    ) {
        // 日期卡：日期行 + 周历 + 四分类入口同一张白卡。
        AnimatedCard(index = 0, slideDistance = 10.dp) {
            Card(
                // 与其他卡统一用 padding(bottom = 8.dp) 控制卡间距（此前这里是卡后 Spacer，
                // 视觉同为 8dp 但两套写法混用，调间距时容易漏改一处）。
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    LifeHomeDateRow(
                        selectedDate = selectedDate,
                        onOpenCalendar = onOpenCalendar,
                        onBackToday = { onSelectDate(LocalDate.now()) }
                    )
                    Spacer(Modifier.height(8.dp))
                    LifeWeekStrip(selectedDate = selectedDate, dayMap = dayMap, onSelectDate = onSelectDate)
                    Spacer(Modifier.height(10.dp))
                    LifeCategoryEntryRow(rows = boardRows, onOpenCategory = onOpenCategory)
                }
            }
        }
        // 2026-12-13 定案：无逾期事项则整卡不渲染（此前空态也占位一行「暂无逾期事项」）。
        if (overdueItems.isNotEmpty()) {
            AnimatedCard(index = 1) {
                LifeOverdueCard(
                    items = overdueItems,
                    selectedDate = selectedDate,
                    onOpenList = { onOpenFullList(LifeFullListMode.OVERDUE, selectedDate.toEpochDay()) },
                    onOpenDetail = onOpenDetail,
                    onToggleComplete = { onSetItemStatus(it, null) },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
        AnimatedCard(index = 2) {
            LifeAgendaCard(
                items = scheduledItems,
                selectedDate = selectedDate,
                onOpenDetail = onOpenDetail,
                onToggleComplete = { onSetItemStatus(it, null) },
                onOpenFullList = { onOpenFullList(LifeFullListMode.AGENDA, selectedDate.toEpochDay()) },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        // 追踪汇总卡（V3 第四分类）：无有记录的事项则整卡不渲染（同逾期卡定案）。
        if (trackTopics.isNotEmpty()) {
            AnimatedCard(index = 3) {
                LifeTrackCard(
                    topics = trackTopics,
                    onOpenDetail = onOpenDetail,
                    onOpenViewAll = { onOpenCategory(CAT_TRACK) },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
        AnimatedCard(index = 4) {
            LifeEventsCard(
                rows = boardRows,
                onOpenDetail = onOpenDetail,
                onOpenAll = { onOpenFullList(LifeFullListMode.ALL_RECORDS, selectedDate.toEpochDay()) },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        AnimatedCard(index = 5) {
            LifeRecentCard(
                rows = boardRows,
                onOpenDetail = onOpenDetail,
                onOpenFullList = { onOpenFullList(LifeFullListMode.ALL_RECORDS, selectedDate.toEpochDay()) },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        // 96dp：FAB 距内容底 16dp + 高 56dp ≈ 72dp，留 96 保证滚到底时最后一张卡完整露出。
        Spacer(Modifier.height(96.dp))
    }
}
