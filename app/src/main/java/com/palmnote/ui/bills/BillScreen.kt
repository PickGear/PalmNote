package com.palmnote.ui.bills
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.palmnote.app.R
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.getDisplayDescription
import com.palmnote.data.db.entity.getDisplayName
import com.palmnote.domain.model.BillType
import com.palmnote.domain.model.DemoOrigin
import com.palmnote.domain.model.toMoney
import com.palmnote.domain.util.CurrencyUtils
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.components.*
import com.palmnote.ui.life.PillToggle
import com.palmnote.ui.life.PillTint
import com.palmnote.ui.theme.*
import com.palmnote.ui.theme.ModuleBill
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillScreen(
    onNavigateToAdd: (Long) -> Unit = {},
    onNavigateToDetail: (Long) -> Unit = {},
    onNavigateToBudget: () -> Unit = {},
    onNavigateToReport: (Long, String) -> Unit = { _, _ -> },
    onNavigateToImportCsv: () -> Unit = {},
    onNavigateToAccountBook: () -> Unit = {},
    onNavigateToReimbursement: () -> Unit = {},
    onNavigateToRecurringTransfers: () -> Unit = {},
    viewModel: BillViewModel = hiltViewModel()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val baseCurrency by viewModel.baseCurrencyCode.collectAsStateWithLifecycle()
    // 每次进入本页补默认选中今天（见 ensureTodaySelected：VM 复用不重跑 init，
    // 本页取消过选中后切 tab 回来会停在「整月、无选中」）
    LaunchedEffect(Unit) { viewModel.ensureTodaySelected() }
    val customExpenseCategories by viewModel.customExpenseCategories.collectAsStateWithLifecycle()
    val customIncomeCategories by viewModel.customIncomeCategories.collectAsStateWithLifecycle()
    val receiptStyle by viewModel.receiptStyle.collectAsStateWithLifecycle()
    val allCustomExpenseCategories by viewModel.allCustomExpenseCategories.collectAsStateWithLifecycle()
    val allCustomIncomeCategories by viewModel.allCustomIncomeCategories.collectAsStateWithLifecycle()
    val billPresetOverrides by viewModel.presetCategoryOverrides.collectAsStateWithLifecycle()
    // 待报销支出（含只报了一部分的）。空列表即隐藏列表顶部那张提示卡。
    val pendingReimbursements by viewModel.pendingReimbursements.collectAsStateWithLifecycle()
    val pendingReimburseRemaining = remember(pendingReimbursements) {
        pendingReimbursements.sumOf { it.amount - it.reimbursedAmount }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.clearFilter() }
    }

    var calendarExpanded by remember { mutableStateOf(false) }
    // 「回今天」令牌：点卡片左上的「日历」时写一个新时间戳。不能只靠 setMonth 触发 —— 已经在
    // 当月浏览别的周时，setMonth 写进去的是同一个值，StateFlow 不会重发，周视图也就等不到这一跳。
    var calendarTodayJump by remember { mutableLongStateOf(0L) }
    val selectedFilter = state.currentFilter.type?.value ?: "ALL"
    // 无 key 的 remember(derivedStateOf)：状态字段变化时只重算本块，避免整个过滤器随任意 state 发射重建
    val filteredBills by remember {
        derivedStateOf {
            val base = if (state.currentFilter.isActive || state.searchQuery.isNotBlank()) state.filteredBills else state.bills
            val byType = when (state.currentFilter.type?.value ?: "ALL") {
                "EXPENSE" -> base.filter { it.type == BillType.EXPENSE }
                "INCOME" -> base.filter { it.type == BillType.INCOME }
                "TRANSFER" -> base.filter { it.type == BillType.TRANSFER }
                else -> base
            }
            val sd = state.selectedDay
            if (sd != null) {
                byType.filter { DateUtils.getDayOfMonth(it.date) == sd }
            } else {
                byType
            }
        }
    }

    val groupedBills = remember(filteredBills) { filteredBills.groupBy { DateUtils.formatDate(it.date) }.mapValues { it.value.sortedByDescending { b -> b.createdAt } } }
    // 明细区按「视觉位置」从上往下连续编号：日期头与账单行在同一条时间线里依次错峰，
    // 入场是整块明细一次自上而下的扫过。之前每段日期各自从头编号（日期头固定 2、
    // 段内行从 3 起）、同屏几段并行起波，观感杂乱。上限仍为 10（500ms 起始），
    // 长列表尾部与首批一起就位，铺开时长不随记录数无限增长。
    val detailIndexByDay = remember(groupedBills) {
        var i = 2
        groupedBills.entries.associate { entry ->
            val idx = i
            i += entry.value.size + 1
            entry.key to idx
        }
    }
    val detailIndexByBillId = remember(groupedBills) {
        var i = 3
        val map = mutableMapOf<Long, Int>()
        groupedBills.forEach { (_, bills) ->
            bills.forEach { bill -> map[bill.id] = i++ }
        }
        map
    }

    var showBookMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    // 每日小票：点日期行弹出当日流水的热敏小票预览（可保存/分享）
    var receiptDayKey by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = showSearch) {
        showSearch = false
        viewModel.clearSearch()
    }
    val currentBook = state.accountBooks.find { it.id == state.selectedBookId }
        ?: state.allAccountBooks.find { it.id == state.selectedBookId }

    var billToDelete by remember { mutableStateOf<Bill?>(null) }

    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets
            .exclude(WindowInsets.navigationBars),
        topBar = {
            CompactTopAppBar(
                title = {
                    if (showSearch) {
                        ModuleSearchBar(
                            query = state.searchQuery,
                            onQueryChange = { viewModel.onSearchQueryChanged(it) },
                            onClear = { viewModel.clearSearch() },
                            placeholder = stringResource(R.string.search),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable { showBookMenu = true }
                                    .padding(end = 4.dp)
                            ) {
                                Text(
                                    text = currentBook?.getDisplayName(context) ?: stringResource(R.string.bill_title),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ModuleBill
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    if (showBookMenu) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                                    contentDescription = stringResource(R.string.bill_switch_book),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (showBookMenu) {
                                Popup(
                                    alignment = Alignment.TopStart,
                                    offset = with(LocalDensity.current) { IntOffset(0, 56.dp.roundToPx()) },
                                    onDismissRequest = { showBookMenu = false },
                                    properties = PopupProperties(focusable = true)
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shadowElevation = 3.dp
                                    ) {
                                        // 账本数无上界（用户可自建）：菜单封顶可滚，否则账本一多下半截就点不到
                                        Column(
                                            modifier = Modifier
                                                .width(260.dp)
                                                .heightIn(max = 320.dp)
                                                .verticalScroll(rememberScrollState())
                                                .padding(vertical = 4.dp)
                                        ) {
                                            Text(stringResource(R.string.bill_book_list), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp))
                                            state.accountBooks.forEach { book ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            viewModel.selectAccountBook(book.id)
                                                            showBookMenu = false
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                                ) {
                                                    AccountBookBadge(
                                                        icon = book.icon,
                                                        colorHex = book.color,
                                                        size = 32.dp,
                                                        iconSize = 16.dp,
                                                        iconImage = book.iconImage
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Text(book.getDisplayName(context), style = MaterialTheme.typography.bodyMedium)
                                                            if (book.isDefault) {
                                                                Spacer(Modifier.width(6.dp))
                                                                Surface(
                                                                    shape = MaterialTheme.shapes.extraSmall,
                                                                    color = AccentOrange.copy(alpha = 0.1f)
                                                                ) {
                                                                    Text(
                                                                        stringResource(R.string.bill_default),
                                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = AccentOrange
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (book.getDisplayDescription(context).isNotEmpty()) {
                                                            Text(book.getDisplayDescription(context), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                                        }
                                                    }
                                                    if (book.id == state.selectedBookId) {
                                                        Icon(
                                                            Icons.Filled.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        showBookMenu = false
                                                        onNavigateToAccountBook()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Icon(Icons.Filled.Add, null, modifier = Modifier.padding(end = 8.dp))
                                                Text(stringResource(R.string.settings_bill_manage))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (showSearch) {
                        TextButton(onClick = {
                            showSearch = false
                            viewModel.clearSearch()
                        }, modifier = Modifier.padding(end = 4.dp)) {
                            Text(stringResource(R.string.cancel), style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        IconButton(onClick = { showSearch = true }) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // 入口指向的是「导入 / 导出」双能力页：用双向箭头，
                        // 避免单向下箭头只讲了一半、导出无处可点（2026-10-26 用户定案）。
                        IconButton(onClick = { onNavigateToImportCsv() }) {
                            Icon(
                                Icons.Outlined.ImportExport,
                                contentDescription = stringResource(R.string.bill_import_export_entry),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val allBooksLabel = stringResource(R.string.bill_all_books)
                        // 正常路径：BillViewModel 初始化在演示模式下已把 selectedBookId 钉到示例账本
                        // （与 demoBookId 同口径），这里直接取当前账本名即可。第二分支只兜
                        // 「演示开但没有示例账本」的退化情形，别出现「标的全部账本、数据只有一个账本」。
                        val reportBookLabel = when {
                            state.selectedBookId != com.palmnote.data.db.entity.AccountBook.ALL_BOOKS_ID ->
                                currentBook?.getDisplayName(context) ?: allBooksLabel
                            state.isDemoMode ->
                                state.allAccountBooks.minByOrNull { it.id }?.getDisplayName(context) ?: allBooksLabel
                            else -> allBooksLabel
                        }
                        IconButton(onClick = { onNavigateToReport(state.selectedBookId, reportBookLabel) }) {
                            Icon(
                                Icons.Outlined.Assessment,
                                contentDescription = stringResource(R.string.bill_report),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // 顶栏放高频动作：搜索 / 导入 / 统计（报表）。
                        // 预算与报销属低频配置，收进溢出菜单，菜单项带文字标签更好认。
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = stringResource(R.string.more),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.recurring_transfer_title)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Repeat,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onNavigateToRecurringTransfers()
                                    }
                                )
                                DropdownMenuItem(
                                    // 与预算页标题同串（预算管理），菜单项和落地页永远同名
                                    text = { Text(stringResource(R.string.budget_title)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.AccountBalance,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onNavigateToBudget()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.reimbursement_title)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onNavigateToReimbursement()
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val sd = state.selectedDay
                    val date = if (sd != null) {
                        DateUtils.preserveTimeOfDay(System.currentTimeMillis(), DateUtils.toMillis(state.currentYearMonth, sd))
                    } else {
                        System.currentTimeMillis()
                    }
                    // 记一笔继承当前筛选的账本（全部账本视图时交由默认逻辑决定）
                    com.palmnote.PalmNoteApp.pendingAddBillBookId =
                        state.selectedBookId.takeIf { it != com.palmnote.data.db.entity.AccountBook.ALL_BOOKS_ID }
                    onNavigateToAdd(date)
                },
                containerColor = ModuleBill,
                contentColor = Color.White,
                shape = MaterialTheme.shapes.large,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.bill_add), fontWeight = FontWeight.Medium) }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Calendar (fixed)
                AnimatedVisibility(
                    visible = !showSearch,
                    enter = fadeIn(tween(120)) + expandVertically(tween(120)),
                    exit = fadeOut(tween(300)) + shrinkVertically(tween(300))
                ) {
                    AnimatedCard(index = 1) {
                        ModuleCard(
                            tint = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        ) {
                            // 头部一行三元素：左「日历」（点击 = 回今天）、中月份（相对整卡居中）、右「周 | 月」。
                            // 月份用 Box 叠放而非 Row + weight：左右元素宽度天然不等（中文「日历」窄、
                            // 英文 "Calendar" 宽），weight 版会把月份挤得偏离中心；叠放才是真正的整行居中。
                            // 切月仍只靠左右滑动，滑动落定后才回写 currentYearMonth，故这里取外部当前月。
                            val isOnToday = state.selectedDay == DateUtils.getDayOfMonth(System.currentTimeMillis()) &&
                                state.currentYearMonth == DateUtils.getCurrentYearMonth()
                            val todayLabel = stringResource(R.string.common_today)
                            Box(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                                Text(
                                    text = DateUtils.formatDisplayMonth(LocalContext.current, state.currentYearMonth),
                                    fontSize = TypeScale.metricValue,
                                    fontWeight = FontWeight.Medium,
                                    // 与生活页月历标题同款：onSurface
                                    // 才是正文色。原先误用 onSurfaceVariant（#7A7570 次要灰）→ 15sp Medium
                                    // 的小字在白卡上对比度仅 4.6:1，看着「发虚」（用户 2026-10-10 截图指出）。
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                // 左：点「日历」= 回到今天（切回当月并选中今日），取代原「今天」按钮；
                                // 已在今天用常规色、离开后转主色，兼作「可点回今天」的提示。
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .clip(CircleShape)
                                        .clickable(onClickLabel = todayLabel) {
                                            viewModel.setMonth(DateUtils.getCurrentYearMonth())
                                            // 周视图下 month 可能本来就是当月，只靠上面这行不会引起任何
                                            // 状态变化；补一个令牌，保证「回今天」在周视图里也真的跳回本周。
                                            calendarTodayJump = System.currentTimeMillis()
                                        }
                                        // 上下 8dp 把点击区撑到整行 40dp（titleMedium 行高约 24dp）
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        stringResource(R.string.bill_calendar),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOnToday) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                                // 右：周 / 月 —— 沿用生活页月历同款 PillToggle，与原来的「展开 / 收起」
                                // 是同一个状态，只是换成了全 App 统一的分段控件。
                                // 皮用日历选中橙实心 + 白字：与选中日的圆底同色（AccentOrange）。
                                PillToggle(
                                    options = listOf(
                                        stringResource(R.string.life_calendar_view_week),
                                        stringResource(R.string.life_calendar_view_month)
                                    ),
                                    selectedIndex = if (calendarExpanded) 1 else 0,
                                    onSelect = { calendarExpanded = it == 1 },
                                    tint = PillTint(AccentOrange, Color.White),
                                    contentDescriptions = listOf(
                                        stringResource(R.string.life_calendar_toggle_week),
                                        stringResource(R.string.life_calendar_toggle_month)
                                    ),
                                    modifier = Modifier.align(Alignment.CenterEnd)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            CalendarView(
                                yearMonth = state.currentYearMonth,
                                dailyData = state.dailySummary,
                                selectedDay = state.selectedDay,
                                onDaySelected = { day ->
                                    viewModel.setSelectedDay(if (state.selectedDay == day) null else day)
                                },
                                collapsed = !calendarExpanded,
                                onMonthChanged = { newMonth -> viewModel.setMonth(newMonth) },
                                todayJumpSignal = calendarTodayJump
                            )
                        }
                    }
                }

                // Filter chips (fixed)
                AnimatedCard(index = 2) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        BillTypeFilterTrack(
                            selectedFilter = selectedFilter,
                            onSelect = { viewModel.setFilterType(it) },
                            modifier = Modifier.weight(1f)
                        )
                        val hasAdvancedFilter = state.currentFilter.category != null ||
                            state.currentFilter.amountMin != null ||
                            state.currentFilter.amountMax != null
                        // 漏斗保持裸图标（不套胶囊底），只和胶囊垂直居中对齐、视觉等高；
                        // 点击区高 32dp = 胶囊高度（不能给 48dp，会把整行撑高、胶囊上下
                        // 多出 8+8dp 留白）；宽 48dp，有进阶筛选时图标变橙。
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(32.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClickLabel = stringResource(R.string.bill_filter),
                                    onClick = { viewModel.toggleFilterSheet() }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasAdvancedFilter) Icons.Filled.FilterList else Icons.Outlined.FilterList,
                                contentDescription = stringResource(R.string.bill_filter),
                                tint = if (hasAdvancedFilter) AccentOrange else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Bill list (scrollable)
                val billListState = rememberLazyListState()
                // 滚动状态用 derivedStateOf 收敛，列表项读取它才不会在每次滚动帧重组整张列表
                val isListScrolling by remember { derivedStateOf { billListState.isScrollInProgress } }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    state = billListState,
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    // 待报销提示卡（列表首项，随列表滚走，不占固定高度）。
                    // 报销管理在顶栏只是溢出菜单里的二级入口，靠这张卡补上「进账单页就能看见」的曝光。
                    // 列表内每张 AnimatedCard 都带 restartKey = calendarExpanded：
                    // 周/月切换只改日历卡高度，已组好的卡片 key 不变不会重播，
                    // 而新组出来的会从头播，混在一起看着像掉帧。统一重放保持一致。
                    if (pendingReimbursements.isNotEmpty()) {
                        item {
                            AnimatedCard(index = 0, instant = isListScrolling, restartKey = calendarExpanded) {
                                ReimbursementPendingCard(
                                    count = pendingReimbursements.size,
                                    remaining = pendingReimburseRemaining,
                                    // 列表 contentPadding 已给 16dp 页边距；不再加内边距，
                                    // 让卡片与上方日历卡左右对齐（列表行才缩进 12dp）。
                                    modifier = Modifier.padding(top = 0.dp, bottom = 8.dp),
                                    onClick = onNavigateToReimbursement
                                )
                            }
                        }
                    }
                    item {
                        AnimatedCard(index = 1, instant = billListState.isScrollInProgress, restartKey = calendarExpanded) {
                            // 顶部不留额外间距：紧接筛选行时筛选行自带 8dp 下边距；紧接待报销卡时
                            // 由那张卡的下边距出 8dp。两处都写死 8dp，结果一致。
                            Row(modifier = Modifier.fillMaxWidth().padding(top = 0.dp, bottom = 4.dp, start = 12.dp, end = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.bill_detail),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.bill_count,
                                        filteredBills.size,
                                        filteredBills.size
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(100.dp)
                                )
                            }
                        }
                    }

                    if (filteredBills.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Receipt,
                                title = stringResource(R.string.bill_no_records),
                                subtitle = stringResource(R.string.bill_start_recording),
                                tint = AccentOrange
                            )
                        }
                    } else {
                        groupedBills.forEach { (day, bills) ->
                            item {
                                // 天小计按天分组缓存，避免该行随整页任何状态变化反复 filter+sumOf
                                val (dayIncome, dayExpense) = remember(bills) {
                                    Pair(
                                        bills.filter { it.type == BillType.INCOME }.sumOf { it.amount },
                                        bills.filter { it.type == BillType.EXPENSE }.sumOf { it.amount }
                                    )
                                }
                                // 日期行矮小，20dp 滑距相当于自身高度大半，观感偏重偏慢；改 12dp
                                AnimatedCard(
                                    index = (detailIndexByDay[day] ?: 2).coerceAtMost(10),
                                    instant = billListState.isScrollInProgress,
                                    restartKey = calendarExpanded,
                                    slideDistance = 12.dp
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable { receiptDayKey = day }
                                            .padding(top = 4.dp, bottom = 4.dp, start = 12.dp, end = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = DateUtils.formatDisplayDateWithWeekday(context, bills.first().date),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Spacer(modifier = Modifier.weight(1f))
                                            if (dayIncome > 0) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.bill_income_short,
                                                        CurrencyUtils.formatCurrency(context, dayIncome.toMoney())
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (dayExpense > 0) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.bill_expense_short,
                                                        CurrencyUtils.formatCurrency(context, dayExpense.toMoney())
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            // 小票入口：点日期行任意处弹出，图标只作可见暗示
                                            Icon(
                                                Icons.AutoMirrored.Outlined.ReceiptLong,
                                                contentDescription = stringResource(R.string.bill_receipt_title),
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            itemsIndexed(bills, key = { _, bill -> bill.id }) { index, bill ->
                                AnimatedCard(
                                    index = (detailIndexByBillId[bill.id] ?: 10).coerceAtMost(10),
                                    instant = isListScrolling,
                                    restartKey = calendarExpanded
                                ) {
                                    // 天块圆角：首行圆上角、末行圆下角、单行整天全圆，
                                    // 与 ModuleCard 同为 shapes.large（16dp）。裁切包住行的
                                    // 不透明 surface 与滑动删除背板——不透明度不变（背板仍被
                                    // 压住，壁纸模式重叠修复不受影响），只是整组边缘随圆角。
                                    Box(
                                        modifier = Modifier.clip(
                                            when {
                                                bills.size == 1 -> RoundedCornerShape(16.dp)
                                                index == 0 -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                                                index == bills.size - 1 -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                                                else -> RectangleShape
                                            }
                                        )
                                    ) {
                                        BillListItem(
                                            bill = bill,
                                            wallets = state.wallets,
                                            baseCurrency = baseCurrency,
                                            onDetail = { onNavigateToDetail(bill.id) },
                                            onDelete = { billToDelete = bill },
                                            customExpenseItems = allCustomExpenseCategories,
                                            customIncomeItems = allCustomIncomeCategories,
                                            presetOverrides = billPresetOverrides,
                                            showDivider = index != bills.size - 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }

    // 删除确认弹窗
    billToDelete?.let { bill ->
        AppDialog(
            onDismissRequest = { billToDelete = null },
            title = { Text(stringResource(R.string.delete), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteBill(bill.id)
                    billToDelete = null
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { billToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // 高级筛选Sheet
    if (state.showFilterSheet) {
        val resolvedExpense = expenseCategoryItems.map { item ->
            val resolved = ColorResolver.resolve(item.name, item.color)
            if (resolved != item.color) item.copy(color = resolved) else item
        }
        val resolvedIncome = incomeCategoryItems.map { item ->
            val resolved = ColorResolver.resolve(item.name, item.color)
            if (resolved != item.color) item.copy(color = resolved) else item
        }
        BillFilterSheet(
            onDismiss = { viewModel.toggleFilterSheet() },
            onApply = { filter -> viewModel.applyFilter(filter) },
            currentFilter = state.currentFilter,
            expenseCategories = resolvedExpense + customExpenseCategories,
            incomeCategories = resolvedIncome + customIncomeCategories,
            presetOverrides = billPresetOverrides
        )
    }

    // 每日小票：当日流水预览（分类名解析与列表同口径）
    receiptDayKey?.let { key ->
        groupedBills[key]?.let { dayBills ->
            val entries = dayBills.map { b ->
                DailyReceiptEntry(
                    bill = b,
                    categoryName = if (b.type == BillType.TRANSFER) {
                        stringResource(R.string.bill_transfer)
                    } else {
                        resolvePresetCategoryName(billPresetOverrides, b.category, b.type.value, context)
                    }
                )
            }
            DailyReceiptSheet(
                style = receiptStyle,
                dayKey = key,
                entries = entries,
                wallets = state.wallets,
                bookName = currentBook?.name ?: stringResource(R.string.bill_all_books),
                monthExpense = state.monthlyExpense,
                monthIncome = state.monthlyIncome,
                onDismiss = { receiptDayKey = null }
            )
        }
    }
}

/**
 * 账单类型筛选分段（全部 / 支出 / 收入 / 转账），嵌在同一条 surfaceVariant 胶囊轨道里。
 *
 * 选中指示片与账户管理「视图切换」同款动画：滑动 `tween(220, FastOutSlowInEasing)`，
 * 按下缩放 `spring(0.72, 560)`；指示片颜色随选中类型过渡。
 * 轨道铺满剩余宽度，内部四段按文字宽度 SpaceBetween 均匀排；英文或大字号排不下时
 * 收紧横向内边距并横向滚动，文案永远不折行。
 */
private data class BillTypeFilterSpec(
    val filters: List<String>,
    val labels: List<String>,
    val colors: List<Color>,
    val icons: List<ImageVector?>,
    val textWidths: List<Dp>
)

private data class BillTypeFilterLayout(
    val chipWidths: List<Dp>,
    val chipGap: Dp,
    val viewportWidth: Dp,
    val selectedIndex: Int
)

private fun billTypeFilterLayout(
    spec: BillTypeFilterSpec,
    selectedFilter: String,
    viewportWidth: Dp
): BillTypeFilterLayout {
    val iconAndGap = 20.dp // 16dp 图标 + 4dp 间距
    fun chipWidthAt(index: Int, horizontalPadding: Dp): Dp =
        spec.textWidths[index] + (if (spec.icons[index] == null) 0.dp else iconAndGap) + horizontalPadding * 2
    val wideTotal = spec.labels.indices.fold(0.dp) { acc, index -> acc + chipWidthAt(index, 12.dp) }
    // 中文默认宽松 12dp；英文（或大字号）四段排不下时收紧到 8dp
    // （393dp 屏宽下 All/Expense/Income/Transfer 最宽组合从约 329dp 降到 297dp ≤ 309dp）。
    val chipHorizontalPadding = if (wideTotal <= viewportWidth) 12.dp else 8.dp
    val chipWidths = spec.labels.indices.map { chipWidthAt(it, chipHorizontalPadding) }
    val totalChipWidth = chipWidths.fold(0.dp) { acc, width -> acc + width }
    val chipGap = if (totalChipWidth < viewportWidth) {
        (viewportWidth - totalChipWidth) / (spec.labels.size - 1)
    } else {
        0.dp
    }
    return BillTypeFilterLayout(
        chipWidths = chipWidths,
        chipGap = chipGap,
        viewportWidth = viewportWidth,
        selectedIndex = spec.filters.indexOf(selectedFilter).coerceAtLeast(0)
    )
}

@Composable
private fun BillTypeFilterTrack(
    selectedFilter: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    val labels = listOf(
        stringResource(R.string.bill_all),
        stringResource(R.string.bill_expense),
        stringResource(R.string.bill_income),
        stringResource(R.string.bill_transfer)
    )
    val spec = BillTypeFilterSpec(
        filters = listOf("ALL", "EXPENSE", "INCOME", "TRANSFER"),
        labels = labels,
        colors = listOf(ModuleBill, ExpenseRed, StatusActive, InfoBlue),
        icons = listOf(
            null,
            Icons.AutoMirrored.Outlined.TrendingDown,
            Icons.AutoMirrored.Outlined.TrendingUp,
            Icons.Outlined.SwapVert
        ),
        textWidths = labels.map { label ->
            with(density) {
                textMeasurer.measure(
                    label,
                    labelStyle.copy(fontWeight = FontWeight.Bold)
                ).size.width.toDp()
            }
        }
    )
    BoxWithConstraints(modifier = modifier) {
        val layout = billTypeFilterLayout(spec, selectedFilter, maxWidth - 4.dp) // 轨道左右各 2dp 内衬
        BillTypeFilterTrackContent(spec = spec, layout = layout, onSelect = onSelect)
    }
}

@Composable
private fun BillTypeFilterTrackContent(
    spec: BillTypeFilterSpec,
    layout: BillTypeFilterLayout,
    onSelect: (String) -> Unit
) {
    val indicatorOffset by animateDpAsState(
        targetValue = layout.chipWidths.take(layout.selectedIndex).fold(0.dp) { acc, width -> acc + width } +
            layout.chipGap * layout.selectedIndex,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "billTypeIndicatorOffset"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = layout.chipWidths[layout.selectedIndex],
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "billTypeIndicatorWidth"
    )
    val indicatorColor by animateColorAsState(
        targetValue = spec.colors[layout.selectedIndex].copy(alpha = 0.85f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "billTypeIndicatorColor"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .widthIn(min = layout.viewportWidth)
        ) {
            BillTypeSlidingIndicator(
                offset = indicatorOffset,
                width = indicatorWidth,
                color = indicatorColor,
                modifier = Modifier.matchParentSize()
            )
            Row(
                modifier = Modifier.widthIn(min = layout.viewportWidth),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                spec.labels.forEachIndexed { index, label ->
                    BillTypeChip(
                        label = label,
                        selected = index == layout.selectedIndex,
                        width = layout.chipWidths[index],
                        icon = spec.icons[index],
                        onClick = { onSelect(spec.filters[index]) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BillTypeSlidingIndicator(
    offset: Dp,
    width: Dp,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = offset)
                .width(width)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(color)
        )
    }
}

/** 分段控件单段：底色由 [BillTypeFilterTrack] 的滑动指示片统一绘制，选中 = 白字加粗。 */
@Composable
private fun BillTypeChip(
    label: String,
    selected: Boolean,
    width: Dp,
    onClick: () -> Unit,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "billTypeChipPress"
    )
    Box(
        modifier = Modifier
            .width(width)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    null,
                    Modifier.size(16.dp),
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

/**
 * 账单列表首项的「待报销」提示卡，只在存在未报完的支出时渲染（调用方判空）。
 * 数字口径与报销页一致：笔数 = 待报销条数，金额 = 各笔「原额 − 已报额」之和。
 */
@Composable
private fun ReimbursementPendingCard(
    count: Int,
    remaining: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    ModuleCard(
        tint = billTint(),
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(AccentOrange.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = AccentOrange,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.reimbursement_tab_pending),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = stringResource(
                        R.string.reimbursement_pending_card_subtitle,
                        count,
                        CurrencyUtils.formatCurrency(context, remaining.toMoney())
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun BillListItem(
    bill: Bill,
    wallets: Map<Long, String> = emptyMap(),
    baseCurrency: String = "CNY",
    onDetail: () -> Unit,
    onDelete: () -> Unit,
    customExpenseItems: List<CategoryItem>? = null,
    customIncomeItems: List<CategoryItem>? = null,
    presetOverrides: Map<String, String> = emptyMap(),
    showDivider: Boolean = true
) {
    val context = LocalContext.current
    val isExpense = bill.type == BillType.EXPENSE
    val categoryItem = remember(bill.category, bill.type, customExpenseItems, customIncomeItems, presetOverrides) {
        val presetList = if (isExpense) expenseCategoryItems else incomeCategoryItems
        presetList.find { it.name == bill.category }?.let {
            it.copy(color = ColorResolver.resolve(it.name, it.color))
        } ?: (if (isExpense) customExpenseItems else customIncomeItems)?.find { it.name == bill.category }
    }
    // 孤儿分类兜底（预设/自定义都匹配不上 = 分类已被删除，多见于回收站恢复后）
    // 红 ✕ 是有意的产品决策：当「分类已失效」的警示信号，提醒用户及时重挂分类
    val catColor = categoryItem?.color ?: ErrorLight
    val displayName = remember(bill.category, bill.type, presetOverrides) {
        resolvePresetCategoryName(presetOverrides, bill.category, bill.type.value, context)
    }

    val density = LocalDensity.current
    var offsetX by remember { mutableFloatStateOf(0f) }
    val deleteWidthPx = with(density) { 80.dp.toPx() }
    val thresholdPx = with(density) { 60.dp.toPx() }
    // 演示种子行只读：无滑动删除（关演示时 SEED 整批清理，单行删除入口不暴露）；
    // 详情查看不受限
    val deletable = bill.demoOrigin != DemoOrigin.SEED

    Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        if (deletable) {
            BillItemDeleteBackdrop(onDelete = onDelete, modifier = Modifier.align(Alignment.CenterEnd))
        }
        Box(
            modifier = Modifier.fillMaxWidth().offset { IntOffset(offsetX.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.surface)
                .then(
                    if (deletable) {
                        Modifier.pointerInput(bill.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = { offsetX = if (offsetX < -thresholdPx) -deleteWidthPx else 0f },
                                onDragCancel = { offsetX = 0f },
                                onHorizontalDrag = { _, dragAmount -> offsetX = (offsetX + dragAmount).coerceIn(-deleteWidthPx, 0f) }
                            )
                        }
                    } else Modifier
                )
                .clickable { if (offsetX == 0f) onDetail() else offsetX = 0f }
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).padding(start = 12.dp, end = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                BillItemLeadingColumn(bill, categoryItem, catColor, displayName, wallets, baseCurrency)
                BillItemTrailingColumn(bill, wallets, baseCurrency)
            }
        }
        // 分隔线必须显式贴行底：它是外层 Box 的直接子节点，而 Box 的子节点重叠叠放，
        // 不指定对齐时线会画在**行顶**——于是"行间线"其实是下一行的顶线，末行不画线
        // 就出现「末行与上一行之间缺线」。起点贴齐文字列（12 边距 + 36 图标 + 10 间距）。
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 58.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

/** 左滑露出的红色删除背板：常驻在行底下，前景层滑开多少就露多少。 */
@Composable
private fun BillItemDeleteBackdrop(onDelete: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        // 不自带圆角：边缘全交给外层天块裁切——背板若自带圆角，左缘两个圆角与
        // 前景滑开的直边衔接会豁口，右缘也会和外层 16dp 圆角叠加出双曲率
        modifier = modifier.fillMaxHeight().width(80.dp)
            .background(MaterialTheme.colorScheme.errorContainer)
            .clickable { onDelete() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(stringResource(R.string.delete), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** 左侧列：分类图标 + 标题/转账方向 + 商户·地点/转账钱包对等说明行。 */
@Suppress("LongMethod")
@Composable
private fun RowScope.BillItemLeadingColumn(
    bill: Bill,
    categoryItem: CategoryItem?,
    catColor: Color,
    displayName: String,
    wallets: Map<Long, String>,
    baseCurrency: String
) {
    Row(modifier = Modifier.weight(1f, false), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(
                if (bill.type == BillType.TRANSFER) InfoBlue.copy(alpha = 0.12f) else catColor.copy(alpha = 0.12f)
            ),
            contentAlignment = Alignment.Center
        ) {
            val customIconImage = if (bill.type == BillType.TRANSFER) "" else categoryItem?.iconImage.orEmpty()
            if (hasCustomIconImage(customIconImage)) {
                CustomIconImage(path = customIconImage, modifier = Modifier.fillMaxSize())
            } else {
                Icon(
                    if (bill.type == BillType.TRANSFER) Icons.Outlined.SwapVert else categoryItem?.icon ?: Icons.Outlined.Cancel,
                    null,
                    tint = if (bill.type == BillType.TRANSFER) InfoBlue else catColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    if (bill.type == BillType.TRANSFER) {
                        stringResource(R.string.bill_transfer)
                    } else {
                        displayName
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                // 非本位币账单：标题后跟一个琥珀色币种胶囊（如 USD），和列表金额橙色呼应
                if (!bill.currency.equals(baseCurrency, true)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = DopamineAmber.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = bill.currency,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = DopamineAmber
                        )
                    }
                }
            }
            val merchantText = billMerchantText(bill)
            if (merchantText != null) {
                Text(merchantText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            if (bill.type == BillType.TRANSFER && bill.walletId != null && bill.toWalletId != null) {
                val fromName = wallets[bill.walletId] ?: ""
                val toName = wallets[bill.toWalletId] ?: ""
                Text(
                    "$fromName \u2192 $toName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

/** 「商户 · 地点」说明行文案：转账行没有商户概念，返回 null 不显示。 */
private fun billMerchantText(bill: Bill): String? = when {
    bill.type == BillType.TRANSFER -> null
    bill.merchant.isNotEmpty() && bill.location.isNotEmpty() -> "${bill.merchant} · ${bill.location}"
    bill.merchant.isNotEmpty() -> bill.merchant
    bill.location.isNotEmpty() -> bill.location
    else -> null
}

// 尾部列：金额 + 钱包名。银行卡的显示名是「招商银行 ****6214」，比普通钱包名长得多。
// 原先这里写死 `width(100.dp)`，那个长度正好比它短一点点，于是字符串在空格处折成两行，
// 白占一行高度（用户 2026-10-10 反馈：右边明明还有空位却折了行）。
// 现改为「下限 100dp、上限 180dp」：普通行仍是 100dp、外观与原先完全一致；
// 名字偏长的行按内容撑开，一行放得下就不再折行。
// 注意两个子项都不再 `fillMaxWidth()` —— 列宽要按内容撑开，右对齐交给
// Column 的 horizontalAlignment = End（带 fillMaxWidth 的子项会把列直接撑到行满宽）。
@Suppress("LongMethod")
@Composable
private fun BillItemTrailingColumn(bill: Bill, wallets: Map<Long, String>, baseCurrency: String) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 100.dp, max = 180.dp)) {
        val prefix = if (bill.type == BillType.EXPENSE) {
            "-"
        } else if (bill.type == BillType.TRANSFER) {
            ""
        } else {
            "+"
        }
        val formattedAmount = CurrencyUtils.formatCompact(context, bill.amount, bill.currency)
        val amountText = "$prefix$formattedAmount"
        val isForeign = !bill.currency.equals(baseCurrency, true)
        val amountColor = if (isForeign) {
            DopamineAmber
        } else if (bill.type == BillType.EXPENSE) {
            ExpenseRed
        } else if (bill.type == BillType.TRANSFER) {
            InfoBlue
        } else {
            StatusActive
        }
        Text(
            text = if (isForeign) {
                val symbol = com.palmnote.domain.model.CurrencyMeta.ofOrNull(bill.currency)?.symbol.orEmpty()
                buildAnnotatedString {
                    if (symbol.isNotEmpty() && amountText.startsWith(symbol, prefix.length)) {
                        withStyle(SpanStyle(color = DopamineAmber)) { append(prefix) }
                        withStyle(SpanStyle(color = DopamineAmber, fontWeight = FontWeight.Bold)) {
                            append(symbol)
                        }
                        withStyle(SpanStyle(color = DopamineAmber)) {
                            append(amountText.substring(prefix.length + symbol.length))
                        }
                    } else {
                        withStyle(SpanStyle(color = DopamineAmber)) { append(amountText) }
                    }
                }
            } else {
                AnnotatedString(amountText)
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = amountColor,
            textAlign = TextAlign.End
        )
        bill.walletId?.let { walletId ->
            wallets[walletId]?.let { walletName ->
                // 单行显示：撑开列宽就是为了这一行不折行；真的长到 180dp 还放不下
                // （银行名起得很长的用户）才退化为省略号，此时至少不会挤掉金额。
                Text(
                    walletName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
