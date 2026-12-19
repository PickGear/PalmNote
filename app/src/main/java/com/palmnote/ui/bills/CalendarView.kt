package com.palmnote.ui.bills

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.palmnote.app.R
import com.palmnote.domain.model.toMoney
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * 账单页日历网格（不含标题栏）。
 *
 * 头部右上角的「周 | 月」＝ `collapsed`：**两套 Pager 各自分页** ——
 * 月视图按「月」翻、周视图按「周」翻，左右滑动的手感（跟手 + 惯性）一致。
 * （早期折叠视图直接复用了按月分页的 Pager，于是周视图里左右滑动会一次跳一整月，
 * 用户 2026-10-10 反馈「周视图下左右滑动应该是切换上下周才对」——见 [WeekRow]。）
 *
 * 交互（与生活页月历弹层对齐）：
 * - **翻月 / 翻周只靠左右滑动**（HorizontalPager），原 `< >` 导航按钮已移除；
 *   年月文案不再画在这里，改由卡片头部（`BillScreen`）与「日历」标题同一行显示；
 * - 点击月视图里上下月的灰号 → 滑到相邻月；周视图里点跨月的灰号 → 切到那一天所属月的
 *   上下文（标题 + 数据），本行不动（与月视图「点灰号换月」同款）；
 * - 月视图网格行数按月动态（4~6 行，见 [billCalMonthRows]），Pager 滑动时相邻两页同时可见，
 *   容器高度只能取其一，故高度锚定「**落定页**」并用动画平滑伸缩（不能直接用 currentPage——
 *   它拖动过半就翻转）；滑动进行中高度取相邻三页的最大行数，避免滑入的 6 行月被裁掉末行；
 *   周视图固定一行高，周/月切换由同一处动画平滑伸缩；
 * - **圆点只在「数据所属月」画**：`dailyData` 是按「日」索引的单月数据，滑动到相邻月/周时外部
 *   还没换数，此时先不画点，免得把本月的点错画到新月上（换月是滑动落定后才通知外部取数）；
 * - 周视图翻周时**只改「正在浏览的周」，不改选中日**（与生活页同口径）：只有翻到该月之外的周
 *   才上报换月，外部 `setMonth` 据此更新标题与数据。
 *
 * `todayJumpSignal` 是「回今天」的显式令牌（外部点卡片左上的「日历」时写入一个新时间戳，
 * `0` = 未触发）：周视图下已经在当月浏览别的周时，外部 `setMonth` 写进去的是同一个值、
 * StateFlow 不会重发，只靠 `yearMonth` 变化等不到这一跳。
 */
@Composable
fun CalendarView(
    yearMonth: String, // "2024-01"
    dailyData: Map<Int, Pair<Long, Long>>, // day -> (expense, income)
    selectedDay: Int?,
    onDaySelected: (Int) -> Unit,
    collapsed: Boolean = false,
    onMonthChanged: ((String) -> Unit)? = null,
    todayJumpSignal: Long = 0L,
    modifier: Modifier = Modifier
) {
    // 基准月只在进入时取一次，之后翻月全部由 Pager 驱动（外部 yearMonth 变化只用于「回跳」）。
    val baseMonth = remember {
        runCatching { YearMonth.parse(yearMonth, BILL_CAL_YM_FMT) }.getOrDefault(YearMonth.now())
    }
    // 外部数据所属月：用来判断某个页面该不该画圆点。
    val dataMonth = remember(yearMonth) {
        runCatching { YearMonth.parse(yearMonth, BILL_CAL_YM_FMT) }.getOrNull()
    }
    val pagerState = rememberPagerState(initialPage = BILL_CAL_CENTER_PAGE) { BILL_CAL_PAGE_COUNT }
    // 周视图（`collapsed`）另起一套「按周分页」的 Pager：基准周 + 居中页，page ↔ 周一一映射，
    // 与月 Pager 同构。基准周的锚点：看当月就锚**今天所在周**（此前用「选中日 ?: 当月1日」，
    // 进入时选中尚为 null → 锁到 1 日那周，今天可能落在下一周、屏幕上根本看不到选中态），
    // 看历史月份则锚当月 1 日。
    val baseWeek = remember {
        val anchor = if (baseMonth == YearMonth.now()) {
            LocalDate.now()
        } else {
            baseMonth.atDay((selectedDay ?: 1).coerceIn(1, baseMonth.lengthOfMonth()))
        }
        billCalWeekStart(anchor)
    }
    val weekPagerState = rememberPagerState(initialPage = BILL_CAL_CENTER_PAGE) { BILL_CAL_PAGE_COUNT }
    val scope = rememberCoroutineScope()
    var settledPage by remember { mutableIntStateOf(pagerState.currentPage) }
    val latestYearMonth = rememberUpdatedState(yearMonth)

    /** 把周 Pager 滑到某一周：相邻走动画，跨多直接跳。 */
    fun scrollWeekTo(weekStart: LocalDate) {
        val page = (BILL_CAL_CENTER_PAGE + ChronoUnit.WEEKS.between(baseWeek, weekStart)).toInt()
            .coerceIn(0, BILL_CAL_PAGE_COUNT - 1)
        scope.launch {
            when {
                page == weekPagerState.currentPage -> Unit
                abs(page - weekPagerState.currentPage) <= 1 -> weekPagerState.animateScrollToPage(page)
                else -> weekPagerState.scrollToPage(page)
            }
        }
    }

    // 月视图滑动落定 → 通知外部换月（外部的 dailyData 会跟着换）。
    // 首次发射（进入组合时的 isScrollInProgress=false）只是初始状态、不是「用户滑完」，跳过不报。
    LaunchedEffect(pagerState, collapsed) {
        if (collapsed) return@LaunchedEffect
        var primed = false
        snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) {
                settledPage = pagerState.currentPage
                if (primed) {
                    val ym = baseMonth.plusMonths((settledPage - BILL_CAL_CENTER_PAGE).toLong())
                    val str = ym.format(BILL_CAL_YM_FMT)
                    if (str != latestYearMonth.value) onMonthChanged?.invoke(str)
                } else {
                    primed = true
                }
            }
        }
    }

    // 周视图滑动落定 → 上报落定周的「锚定月」（标题与数据都跟着走）。
    // 注：`billCalWeekAnchorMonth` 对同一周是纯函数，所以这次上报引起的 yearMonth 回声会在下面
    // 那个「外部换月 → 对齐周」的 effect 里被判为「已在看该月的周」而跳过，不会来回追打。
    LaunchedEffect(weekPagerState, collapsed) {
        if (!collapsed) return@LaunchedEffect
        var primed = false
        snapshotFlow { weekPagerState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) {
                if (primed) {
                    val week = baseWeek.plusWeeks(
                        (weekPagerState.currentPage - BILL_CAL_CENTER_PAGE).toLong()
                    )
                    val str = billCalWeekAnchorMonth(week, dataMonth).format(BILL_CAL_YM_FMT)
                    if (str != latestYearMonth.value) onMonthChanged?.invoke(str)
                } else {
                    primed = true
                }
            }
        }
    }

    // 月视图：外部指定月份（点「回今天」等）→ 把那一页滑进视野：相邻走动画，跨多直接跳。
    // 周视图下月 Pager 不参与显示，也不能去动它，否则切回月视图时它会把月份「拖回去」。
    LaunchedEffect(yearMonth, collapsed) {
        if (collapsed) return@LaunchedEffect
        val target = runCatching { YearMonth.parse(yearMonth, BILL_CAL_YM_FMT) }.getOrNull()
            ?: return@LaunchedEffect
        val page = (BILL_CAL_CENTER_PAGE + ChronoUnit.MONTHS.between(baseMonth, target)).toInt()
            .coerceIn(0, BILL_CAL_PAGE_COUNT - 1)
        when {
            page == pagerState.currentPage -> Unit
            abs(page - pagerState.currentPage) <= 1 -> pagerState.animateScrollToPage(page)
            else -> pagerState.scrollToPage(page)
        }
    }

    // 周视图：外部换月（回今天 / 点灰号换月 / 从月视图切进来）→ 把「该月的锚定周」带进视野。
    // 若当前这一周本就在该月范围内（`billCalWeekAnchorMonth(shown, target) == target`）就不动它：
    // 既吞掉上面那次上报的回声，也保证「点灰号换月」后视图停在原地、只看标题与数据切换。
    LaunchedEffect(yearMonth, collapsed) {
        if (!collapsed) return@LaunchedEffect
        val target = runCatching { YearMonth.parse(yearMonth, BILL_CAL_YM_FMT) }.getOrNull()
            ?: return@LaunchedEffect
        val shown = baseWeek.plusWeeks((weekPagerState.currentPage - BILL_CAL_CENTER_PAGE).toLong())
        if (billCalWeekAnchorMonth(shown, target) == target) return@LaunchedEffect
        scrollWeekTo(billCalWeekStart(target.atDay((selectedDay ?: 1).coerceIn(1, target.lengthOfMonth()))))
    }

    // 「回今天」：已经在当月浏览别的周时，`setMonth` 写进去的是同一个值，StateFlow 不会重发，
    // 只靠 yearMonth 变化永远等不到这一跳 —— 所以外部另给一个令牌。
    LaunchedEffect(todayJumpSignal) {
        if (todayJumpSignal <= 0L || !collapsed) return@LaunchedEffect
        scrollWeekTo(billCalWeekStart(LocalDate.now()))
    }

    val dayNames = remember {
        listOf(
            DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY
        ).map { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    }
    val today = LocalDate.now()

    Column(modifier = modifier) {
        // 星期标题
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            dayNames.forEach { day ->
                // 星期表头与日号同一档钳制：超大字号下 2 字表头会在 1/7 列宽里折行。
                CalendarType.CalendarFontScale {
                    Text(
                        text = day,
                        // 与生活页两处星期表头同款：11sp / Medium / onSurfaceVariant。
                        fontSize = CalendarType.headerSize,
                        fontWeight = CalendarType.headerWeight,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(CalendarType.headerGap))

        // 日历网格 —— 横向分页：周视图一周一页、月视图一月一页，左右滑动各自切换
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // 列宽由可用宽度推出（7 列）。日格直径**周 / 月统一**（见 CalendarType）：
            // 两处都封顶 40dp 且按列宽收缩（窄屏 / 分屏时不压列）。宽屏上也不无限涨大。
            val column = maxWidth / BILL_CAL_COLUMNS
            val weekCircle = minOf(CalendarType.weekCell, column)
            val monthCircle = CalendarType.monthCircle(column)
            // 行高 = 日号圆 + 圆下方独立点行（见 CalendarType.dotBlock）。点不塞进圆里：
            // 选中圆只包日号，红绿点始终落在卡片底色上，有 / 无点、选中 / 未选中都同一位置。
            val rowHeight = if (collapsed) {
                weekCircle + CalendarType.dotBlock
            } else {
                monthCircle + CalendarType.dotBlock
            }

            fun rowsOfPage(page: Int): Int = if (collapsed) {
                1
            } else {
                billCalMonthRows(baseMonth.plusMonths((page - BILL_CAL_CENTER_PAGE).toLong()))
            }
            val rows = if (pagerState.isScrollInProgress) {
                maxOf(rowsOfPage(settledPage - 1), rowsOfPage(settledPage), rowsOfPage(settledPage + 1))
            } else {
                rowsOfPage(settledPage)
            }
            // +1dp 裁剪余量：格边长是小数 dp，容器与格子各自取整可能差 1px，
            // 不留余量时选中/今天的圆底会被 clipToBounds 裁掉一截。
            val gridHeight by animateDpAsState(
                targetValue = rowHeight * rows + BILL_CAL_CLIP_SLACK,
                label = "billMonthGridHeight"
            )
            Box(modifier = Modifier.fillMaxWidth().height(gridHeight).clipToBounds()) {
                if (collapsed) {
                    // 周视图：一周一页，左右滑动切换上/下周（不再复用按月分页的 Pager）。
                    HorizontalPager(state = weekPagerState, modifier = Modifier.fillMaxSize()) { page ->
                        WeekRow(
                            weekStart = baseWeek.plusWeeks((page - BILL_CAL_CENTER_PAGE).toLong()),
                            dataMonth = dataMonth,
                            dailyData = dailyData,
                            selectedDay = selectedDay,
                            today = today,
                            slotHeight = weekCircle + CalendarType.dotBlock,
                            circleSize = weekCircle,
                            onDaySelected = onDaySelected,
                            onJumpMonth = { ym -> onMonthChanged?.invoke(ym) }
                        )
                    }
                } else {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        val pageMonth = baseMonth.plusMonths((page - BILL_CAL_CENTER_PAGE).toLong())
                        MonthPage(
                            displayMonth = pageMonth,
                            dailyData = if (dataMonth != null && pageMonth == dataMonth) dailyData else emptyMap(),
                            selectedDay = selectedDay,
                            today = today,
                            slotHeight = monthCircle + CalendarType.dotBlock,
                            circleSize = monthCircle,
                            onDaySelected = onDaySelected,
                            onJumpMonth = { delta ->
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        (pagerState.currentPage + delta).coerceIn(0, BILL_CAL_PAGE_COUNT - 1)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // 汇总（选日期显示当天，否则显示当月）
        val summaryMonth = dataMonth ?: baseMonth
        val showDay = selectedDay != null && selectedDay in 1..summaryMonth.lengthOfMonth()
        val dayData = if (showDay) {
            dailyData[selectedDay]
        } else {
            Pair(dailyData.values.sumOf { it.first }, dailyData.values.sumOf { it.second })
        }
        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.bill_expense),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CurrencyUtils.formatCurrency(
                            androidx.compose.ui.platform.LocalContext.current,
                            (dayData?.first ?: 0L).toMoney()
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if ((dayData?.first ?: 0L) > 0) ExpenseRed
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.bill_income),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CurrencyUtils.formatCurrency(
                            androidx.compose.ui.platform.LocalContext.current,
                            (dayData?.second ?: 0L).toMoney()
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if ((dayData?.second ?: 0L) > 0) StatusActive
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.bill_balance),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val balance = (dayData?.second ?: 0L) - (dayData?.first ?: 0L)
                    Text(
                        text = CurrencyUtils.formatCurrency(
                            androidx.compose.ui.platform.LocalContext.current,
                            balance.toMoney()
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (balance >= 0) StatusActive else ErrorLight
                    )
                }
            }
        }
    }
}

/**
 * 日历一格的数据。
 * [jumpMonth] 区分格子的点击语义：`0` = 本月日（点选该日）；`-1` / `+1` = 相邻月的灰号
 * （点后翻到上 / 下一月，与旧版「点灰号换月」一致，不改选中日）。
 * [WeekRow] 自己处理跨月点击，构造时固定传 `0`，这里的值不参与它的点击判定。
 */
private data class BillCalCell(
    val day: Int,
    val inMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val hasExpense: Boolean,
    val hasIncome: Boolean,
    val jumpMonth: Int
)

/** 单月的一页网格：行数按月动态（4~6）。折叠成周视图时不再复用本页（改用 [WeekRow] 按周分页）。 */
@Composable
private fun MonthPage(
    displayMonth: YearMonth,
    dailyData: Map<Int, Pair<Long, Long>>,
    selectedDay: Int?,
    today: LocalDate,
    slotHeight: Dp,
    circleSize: Dp,
    onDaySelected: (Int) -> Unit,
    onJumpMonth: (Int) -> Unit
) {
    val daysInMonth = displayMonth.lengthOfMonth()
    val firstDayOfWeek = displayMonth.atDay(1).dayOfWeek.value % 7 // 0 = 周日
    val rows = billCalMonthRows(displayMonth)
    val prevMonth = displayMonth.minusMonths(1)
    val nextMonth = displayMonth.plusMonths(1)

    Column {
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (col in 0 until BILL_CAL_COLUMNS) {
                    val index = row * 7 + col
                    val day = index - firstDayOfWeek + 1
                    val cell = when {
                        day in 1..daysInMonth -> {
                            val d = dailyData[day]
                            BillCalCell(
                                day, true, today == displayMonth.atDay(day), day == selectedDay,
                                d != null && d.first > 0, d != null && d.second > 0, 0
                            )
                        }
                        index < firstDayOfWeek -> {
                            val pd = prevMonth.lengthOfMonth() - firstDayOfWeek + index + 1
                            BillCalCell(pd, false, today == prevMonth.atDay(pd), false, false, false, -1)
                        }
                        else -> {
                            val nd = day - daysInMonth
                            BillCalCell(nd, false, today == nextMonth.atDay(nd), false, false, false, 1)
                        }
                    }
                    DayCell(
                        cell = cell,
                        slotHeight = slotHeight,
                        circleSize = circleSize,
                        dayText = CalendarType.monthDayText,
                        onClick = { if (cell.jumpMonth == 0) onDaySelected(cell.day) else onJumpMonth(cell.jumpMonth) }
                    )
                }
            }
        }
    }
}

/**
 * 周视图的一行 7 格（周日打头，与本页表头同序，也与 [MonthPage] 的行分组一致）。
 *
 * 跨月的格子按「非本月」灰字处理（与月视图同规则、同样不画圆点）。点它的语义与月视图
 * 「点灰号换月」同款：切到那一天所属月的上下文（标题 + 数据），行的位置由外部的换月联动决定，
 * 所以不会凭空跳走；先报换月再报选中，顺序不能反（`setMonth` 会把选中日重置）。
 */
@Composable
private fun WeekRow(
    weekStart: LocalDate,
    dataMonth: YearMonth?,
    dailyData: Map<Int, Pair<Long, Long>>,
    selectedDay: Int?,
    today: LocalDate,
    slotHeight: Dp,
    circleSize: Dp,
    onDaySelected: (Int) -> Unit,
    onJumpMonth: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for (col in 0 until BILL_CAL_COLUMNS) {
            val date = weekStart.plusDays(col.toLong())
            val inMonth = dataMonth != null && YearMonth.from(date) == dataMonth
            val data = if (inMonth) dailyData[date.dayOfMonth] else null
            DayCell(
                cell = BillCalCell(
                    day = date.dayOfMonth,
                    inMonth = inMonth,
                    isToday = date == today,
                    isSelected = inMonth && date.dayOfMonth == selectedDay,
                    hasExpense = data != null && data.first > 0,
                    hasIncome = data != null && data.second > 0,
                    jumpMonth = 0
                ),
                slotHeight = slotHeight,
                circleSize = circleSize,
                // 周视图与生活页周历条同一套字（CalendarType）。
                dayText = CalendarType.weekDayText,
                onClick = {
                    if (inMonth) {
                        onDaySelected(date.dayOfMonth)
                    } else {
                        onJumpMonth(date.format(BILL_CAL_YM_FMT))
                        onDaySelected(date.dayOfMonth)
                    }
                }
            )
        }
    }
}

@Composable
private fun RowScope.DayCell(
    cell: BillCalCell,
    slotHeight: Dp,
    circleSize: Dp,
    dayText: CalendarDayText,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(slotHeight)
            // 点击区保留整格（比圆略大）；选中 / 今天的圆底见 [DayCircle]，不随列宽涨大。
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // 日号在超大系统字号下只放到 1.3x（见 CalendarType.maxFontScale），避免数字被圆裁掉。
        CalendarType.CalendarFontScale {
            // 日号圆在上、点行在下：选中底只包日号，点永远落在卡片底色上，
            // 有 / 无点、选中 / 未选中的圆大小和点位置完全一致（见 CalendarType.dotBlock）。
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DayCircle(cell, circleSize, dayText)
                Spacer(Modifier.height(CalendarType.dotGap))
                BillCalDots(cell)
            }
        }
    }
}

/** 日格里只负责日号的圆底；尺寸固定，与生活页月历格同口径。 */
@Composable
private fun DayCircle(
    cell: BillCalCell,
    circleSize: Dp,
    dayText: CalendarDayText
) {
    Box(
        modifier = Modifier
            .size(circleSize)
            .clip(CircleShape)
            .background(
                when {
                    // 选中底 = AccentOrange 实色（2026-12-14 用户：日历橙色改回原来的品牌橙）。
                    // 不用 alpha：深色主题下叠暗卡底会变浑浊深棕。
                    cell.isSelected -> AccentOrange
                    cell.isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    else -> Color.Transparent
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${cell.day}",
            // 字号 / 粗细全部来自 CalendarType（与生活页周历条、月历格同源）。
            fontSize = dayText.size,
            fontWeight = when {
                cell.isSelected -> CalendarType.selectedWeight
                cell.isToday -> dayText.todayWeight
                else -> dayText.weight
            },
            color = when {
                cell.isSelected -> Color.White
                cell.isToday -> MaterialTheme.colorScheme.primary
                cell.inMonth -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }
        )
    }
}

/**
 * 圆下方的收支点行：恒定占位（空行也占 [CalendarType.dotSize] 高），
 * 让有没有点的日号纵向位置不变。点恒用红 / 绿语义色，选中不换色、不贴圆边。
 */
@Composable
private fun BillCalDots(cell: BillCalCell) {
    Row(
        modifier = Modifier.height(CalendarType.dotSize),
        horizontalArrangement = Arrangement.spacedBy(CalendarType.dotGap)
    ) {
        if (cell.hasExpense) Dot(ExpenseRed)
        if (cell.hasIncome) Dot(StatusActive)
    }
}

/** 单个 5dp 收支点。 */
@Composable
private fun Dot(color: Color) {
    Box(Modifier.size(CalendarType.dotSize).clip(CircleShape).background(color))
}

/**
 * 某月需要几行格子（周日为每周首日）：`(前导空位数 + 当月天数)` 向上取整到整周。
 * 取值范围 4~6（如 2 月 28 天且周日开头 = 4 行；31 天且偏移 5/6 = 6 行）。
 */
private fun billCalMonthRows(month: YearMonth): Int {
    val firstDayOfWeek = month.atDay(1).dayOfWeek.value % 7
    return (firstDayOfWeek + month.lengthOfMonth() + 6) / 7
}

/** 某日所在周的周首（**周日**，与本页表头、[MonthPage] 的前导偏移同一口径）。 */
private fun billCalWeekStart(date: LocalDate): LocalDate =
    date.minusDays((date.dayOfWeek.value % 7).toLong())

/**
 * 周视图某一页该挂在哪个「月份上下文」上：这一周只要还落在 [month] 里就留在该月，
 * 否则按周首日所在月。对同一周是纯函数 —— 这正是「周 Pager 上报换月」与「外部换月对齐周」
 * 两条联动能互相收敛、不打转的关键（见 `CalendarView` 里两个 effect 的注释）。
 */
private fun billCalWeekAnchorMonth(weekStart: LocalDate, month: YearMonth?): YearMonth {
    val weekEnd = weekStart.plusDays(6)
    if (month != null && weekStart <= month.atEndOfMonth() && weekEnd >= month.atDay(1)) return month
    return YearMonth.from(weekStart)
}

/** 与 `DateUtils` 的 `yyyy-MM` 同构，用于与外部 `yearMonth` 字符串互转。 */
private val BILL_CAL_YM_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

/** 网格列数（周日至周六）。 */
private const val BILL_CAL_COLUMNS = 7

/** 滑动切月的总页数与居中页（约 100 年；居中页对应进入时所在月份）。 */
private const val BILL_CAL_PAGE_COUNT = 1200
private const val BILL_CAL_CENTER_PAGE = BILL_CAL_PAGE_COUNT / 2

/** 网格容器高度的裁剪余量（小数 dp 取整，1dp 视觉不可感知）。 */
private val BILL_CAL_CLIP_SLACK = 1.dp
