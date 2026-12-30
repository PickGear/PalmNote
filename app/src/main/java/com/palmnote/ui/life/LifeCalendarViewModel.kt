package com.palmnote.ui.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palmnote.data.DemoDataSeeder
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.dao.LIFE_DEMO_META
import com.palmnote.data.db.dao.LifeItemDao
import com.palmnote.data.db.dao.LifeTemplateDao
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.repository.LifeItemRepository
import com.palmnote.domain.util.AppLogger
import com.palmnote.domain.util.LifeTemplateKind
import com.palmnote.ui.widget.WidgetUpdateHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * 生活页数据源（首页三卡：分类卡 / 今日看板 / 待安排卡）。
 *
 * **数据一律来自数据库**，没有画在界面上的假数据：
 * - 演示模式开启（默认）：先确保示例数据已播种（[LifeDemoSeeder]，真实 `life_items` 行，
 *   可查看 / 编辑 / 删除），查询时**包含**这些行；
 * - 演示模式关闭：查询时**排除**带示例标记的行，只看用户自己的记录。
 *
 * 日历 / 看板口径：**只认滚动后的到期日**（[LifeBoardRows]：普通条目即 `dueDate`，
 * 「每年重复」滚到下一次周年）+ 本地时区（防跨时区错日）。
 * 打卡 / 心情 / 日记这类模板里**没有日期字段**的记录，写入时已由
 * `LifeItemRepositoryImpl.recordFallbackDueDate` 把 `dueDate` 兜底为**记录发生当天**，
 * 所以它们同样会落到日历格与当日看板上，两个消费方口径一致（见 [calendarDayMap]）。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LifeCalendarViewModel @Inject constructor(
    private val preferences: PreferencesManager,
    private val lifeItemDao: LifeItemDao,
    private val templateDao: LifeTemplateDao,
    private val itemRepository: LifeItemRepository,
    private val demoSeeder: DemoDataSeeder
) : ViewModel() {

    /**
     * 今天的本地日期，跨零点自动再发射：逾期判定 / 「今日新增」都以此为准。
     * 此前 `LocalDate.now()` 在 map 求值时固化，挂机过夜后这些读数全是昨天的。
     */
    private val todayFlow: Flow<LocalDate> = flow {
        while (true) {
            val today = LocalDate.now()
            emit(today)
            val nextMidnight = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay(nextMidnight - System.currentTimeMillis() + 1_000)
        }
    }

    init {
        // 演示模式的示例数据生命周期：
        // - **开启**：确保示例数据在位（财富侧播种示例账本/账单/物品；生活侧演示内容
        //   暂空载，只清历史示例行——生活示例随渲染闭环后重建，见 LifeDemoSeeder）；
        // - **关闭**：**物理删除**示例行（不只是隐藏）——备份是整库拷贝，只隐藏的话
        //   示例仍会被打包进备份；用户要的是「关闭后等同没有数据、不出现在页面也不进备份」；
        // - **再开启**：重新播种 = **重置**（编辑过 / 删过的示例都复原）。
        //
        // `todayFlow` 也进组合：示例行的日期锚在**播种当天**，挂机跨零点后不重播的话
        // 「今天」就没有任何示例行（三分类全 0、今日安排空）。跨零点重发时 ensureSeeded
        // 会按日期判定并重播——一天最多一次，且只删 `isSeedSample` 行。
        viewModelScope.launch {
            combine(preferences.demoMode, todayFlow) { enabled, _ -> enabled }
                .collect { enabled ->
                    // 播种 / 清理的策略集中在 [LifeDemoSeeder]（应用启动走同一入口），此处只跟随开关。
                    // 关闭路径的清理由开关/引导的发起方负责（含「毕业询问」的归宿决定），
                    // 收集器只负责开启时的播种/重置——否则会按默认「保留」抢答用户的「删除」选择。
                    if (enabled) demoSeeder.ensureSeeded(preferences)
                }
        }
    }

    /**
     * 首页三卡 / 页内搜索的数据源：**条目 + 模板元数据**，演示感知（**互斥**）。
     * 卡片计数、逾期、待办补集、周历标记点都从这份全量行派生，避免多条重复 SQL。
     */
    private val boardRowsSource = preferences.demoMode
        .flatMapLatest { demo -> lifeItemDao.getBoardItemsDemoAware(demo, LIFE_DEMO_META) }
        // 首页所有派生数据（三卡计数 / 逾期 / 待安排 / 月历密度）都源自这一条流，
        // 兜底放在这里即可覆盖整棵派生树。
        .catchLife("calendar.boardRows", emptyList())
        // shareIn：boardRows / boardLoading / searchSnippets 三条 StateFlow **共享同一条**上游订阅。
        // 此前各自 stateIn 会开三条独立 Room 订阅（三套 invalidation observer），且首值时序
        // 各自独立——boardLoading 可能先于 boardRows 变 false，冷启动仍会闪一帧空看板。
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    // 显式 stateIn：shareIn 的返回类型在部分版本里推断为 SharedFlow，这里需要稳定的 StateFlow 口径。
    val boardRows: StateFlow<List<LifeItemDao.LifeBoardItemRow>> = boardRowsSource
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * 首条看板数据尚未到达（冷启动 / 演示模式异步播种期间）。空看板与「还没加载完」
     * 对用户是两种状态：没有这个门，首启会先闪一帧空看板再被数据填上。
     */
    val boardLoading: StateFlow<Boolean> =
        boardRowsSource.map { false }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /**
     * 页内搜索的可搜文本（itemId → snippet）：解析每行 fieldsData 提取字符串值与清单行。
     * 与 [boardRows] 同源、放 Default——此前在组合期 remember 里对全部行逐个解析，搜索面板
     * 一打开就把主线程占满。
     */
    val searchSnippets: StateFlow<Map<Long, String>> =
        boardRowsSource.map { rows -> rows.associate { it.itemId to searchSnippetOf(it) } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * **所有模板都被关闭**（§4.8(8)）：生活页显示轻量空态 + 「去模板管理」入口。
     * 允许全关（不设「至少留一个」）：那会让「只用记账」的用户关不掉最后一个，且零数据风险。
     */
    val allTemplatesClosed: StateFlow<Boolean> = templateDao.getAllTemplates()
        .map { list -> list.isNotEmpty() && list.all { it.isHidden } }
        .catchLife("calendar.allTemplatesClosed", false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** 可见模板（FAB 创建面板按 category 分组展示）。 */
    val visibleTemplates: StateFlow<List<LifeTemplate>> = templateDao.getAllTemplates()
        .map { list -> list.filter { !it.isHidden } }
        .catchLife("calendar.visibleTemplates", emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 上次从创建面板选择的模板 **id**（FAB 长按直达；未选过为 null）。 */
    val lastTemplateId: StateFlow<Long?> = preferences.lifeLastTemplateId
        .catchLife<Long?>("calendar.lastTemplateId", null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * 首页「追踪」汇总卡（第四分类）：每个**有记录**的事项一行（累计次数 + 最近发生）。
     * 演示感知（互斥）与看板同口径；无事项时为空列表（卡片整块不渲染，同逾期卡定案）。
     */
    val trackTopicSummaries: StateFlow<List<LifeItemDao.TrackTopicSummaryRow>> =
        preferences.demoMode
            .flatMapLatest { demo ->
                lifeItemDao.getTrackTopicSummaries(LifeTemplateKind.TRACK.name, demo, LIFE_DEMO_META)
            }
            .catchLife("calendar.trackTopics", emptyList())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun rememberLastTemplateId(templateId: Long) {
        viewModelScope.launch {
            safely("rememberLastTemplateId") { preferences.setLifeLastTemplateId(templateId) }
        }
    }

    // ───────── 看板选中日期（持久化，回进页保持上次状态）─────────

    /** 看板选中日期（周历点选 / 月历点选共用）。 */
    val selectedDate: StateFlow<LocalDate> = preferences.lifeCalendarSelectedDate
        .map { LocalDate.ofEpochDay(it) }
        .catchLife("calendar.selectedDate", LocalDate.now())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalDate.now())

    fun setSelectedDate(date: LocalDate) {
        viewModelScope.launch {
            // DataStore 写失败不能让"选中的日期"静默跳回今天（读侧 catchLife 的兜底语义）——
            // 至少要留下日志，排查才有入口。
            safely("setSelectedDate") { preferences.setLifeCalendarSelectedDate(date.toEpochDay()) }
        }
    }

    // ───────── 今日看板 ─────────

    /**
     * 选中日的安排（看板「今日安排」区）：从 [boardRows] 投影（[scheduledOn]），
     * 与月历热力 / 完整清单页**同一口径**——只认滚动后的到期日、本地时区、排除归档。
     * 此前走独立的 DAO 查询（完整实体），年度重复不滚、子条目口径还与热力不一致。
     */
    val scheduledItems: StateFlow<List<LifeItemDao.LifeBoardItemRow>> =
        combine(selectedDate, boardRows, todayFlow) { date, rows, today ->
            rows.scheduledOn(date, today)
        }
            // 投影要遍历整份看板行（每行带双份 JSON），与 [calendarDayMap] 同样放 Default
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 月历格子信息：每日事件总数 + 出现的分类集合（A 版粉阶热力 + 三色点所需）。 */
    data class DayCalInfo(val count: Int, val categories: Set<String>)

    /**
     * 月历派生数据：只统计**滚动后到期日非空**的活跃条目，聚合成「日期 → (事件数, 分类集合)」。
     *
     * ⚠️ 口径必须与「今日看板列表」（[scheduledItems]，同样走 [LifeBoardRows] 的 [scheduledOn]）
     * **严格一致**，保证「日历格有底色/圆点 ⟺ 那天的列表里有条目」，不会出现
     * 「点了有颜色的格子、下面却显示暂无安排」。
     *
     * 曾经用 `COALESCE(dueDate, createdAt)`（月历密度口径）：它会把**没有日期字段**的模板
     * （打卡 / 心情 / 日记 / 专注 / 身体记录）按 `createdAt` 落到创建日上日历，而列表按 `dueDate`
     * 取不到这些行 —— 于是日历有颜色、点进去却是空的。故统一收窄为「有明确日期才上日历」。
     *
     * 收窄后这些记录"凭空消失"的问题，改由**写入侧**解决：`recordFallbackDueDate` 在落库时就把
     * 它们的 `dueDate` 写成记录发生当天 —— 数据是真的有日期，两个消费方依旧是同一口径。
     *
     * 「每年重复」同样滚到下一次周年：否则生日 / 纪念日只在**原始年份**的那一天有热力，
     * 今年的周年日反而不亮。只统计**活跃**（非 ARCHIVED）条目：归档的既不该占热力也不该出点。
     */
    val calendarDayMap: StateFlow<Map<LocalDate, DayCalInfo>> =
        combine(boardRows, todayFlow) { rows, today ->
            val zone = ZoneId.systemDefault()
            rows.asSequence()
                .filter { it.status != "ARCHIVED" }
                .mapNotNull { r ->
                    val ts = r.effectiveDueMillis(today, zone) ?: return@mapNotNull null
                    Instant.ofEpochMilli(ts).atZone(zone).toLocalDate() to r.category
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, cats) -> DayCalInfo(count = cats.size, categories = cats.toSet()) }
            // 月历密度要遍历**整份**看板行做分组：放到 Default，别在组合期占主线程
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * 逾期未完成条目（看板顶部红色区）：滚动后到期日 < 今日零点 ∧ 未完成。
     *
     * **排除记录类**：打卡 / 心情 / 日记 / 专注 / 身体记录的日期是「记录发生日」，
     * 对它们来说落在过去是**常态**（连续 21 天晨跑就是 21 个过去日期）。若一并算逾期，
     * 首页逾期区会瞬间被记录淹没。「逾期」只对**计划 / 时间**类（有截止日语义）成立。
     *
     * **「每年重复」不逾期**：生日 / 纪念日在 [overdueOn] 里先滚到下一次周年（恒为今天或未来），
     * 自然退出红区；否则周年一过就永久挂红，「推迟到今天」还会把锚点改写掉（见 LifeBoardRows.kt）。
     */
    val overdueItems: StateFlow<List<LifeItemDao.LifeBoardItemRow>> =
        combine(selectedDate, boardRows, todayFlow) { date, rows, today ->
            // 剔除已排入**选中日**的条目（与完整清单页同口径）：
            // 选中过去日期 X 时，dueDate=X 的条目既在 scheduledOn(X) 又在逾期区，
            // 不剔除的话同一条在首页出现两次、点「立即处理」进完整页又消失。
            // selectedDate = today 时两集合天然不相交（一个=今天、一个<今天），剔除是 no-op。
            val scheduledIds = rows.scheduledOn(date, today).mapTo(mutableSetOf()) { it.itemId }
            rows.overdueOn(today).filter { it.itemId !in scheduledIds }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * 「待安排」卡：**未完成、未归档、无日期**的条目（收件箱；**不限模板**）。
     *
     * 口径与看板互补：**有日期**的条目归日历 / 看板（按时间）；**无日期**的归此卡。
     * 因此逾期与未来项**不再**出现在这里（逾期归看板红区，未来靠日历圆点 / 分类卡 / 当天看板）。
     */
    val unscheduledItems: StateFlow<List<LifeItemDao.LifeBoardItemRow>> = boardRows.map { rows ->
        rows.filter { r ->
            r.status != "COMPLETED" && r.status != "ARCHIVED" && r.dueDate == null
        }.sortedBy { it.createdAt }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ───────── 就地操作 ─────────

    /**
     * 写路径统一兜底：磁盘满 / 库被锁 / 迁移失败等 DB/DataStore 异常不能把
     * 勾选、推迟、删除、选日期这类**高频操作**变成应用崩溃（此前全部裸调用，
     * viewModelScope 也没有 CoroutineExceptionHandler，异常直达全局处理器）。
     * 读路径有 [catchLife]，写路径统一走这里——失败记日志，UI 保持原值。
     */
    private suspend fun safely(tag: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            AppLogger.e(TAG, "$tag failed", e)
        }
    }

    /** 条目完成状态切换（看板 / 待安排卡的勾圈）：COMPLETED ⇄ ACTIVE。 */
    fun toggleItemStatus(itemId: Long) {
        viewModelScope.launch {
            safely("toggleItemStatus") {
                val item = lifeItemDao.getItemById(itemId) ?: return@safely
                lifeItemDao.updateStatus(itemId, if (item.status == "COMPLETED") "ACTIVE" else "COMPLETED")
                WidgetUpdateHelper.refreshTodoWidgets()
                WidgetUpdateHelper.refreshSubscriptionWidgets()
            }
        }
    }

    /**
     * **按方向**设置完成状态（滑动确认用）。
     *
     * 与 [toggleItemStatus] 的区别是这里不读当前值：滑动对话框的文案已经按
     * `PendingSwipe.Complete.toCompleted` 承诺了方向（「标记为完成」/「标记为未完成」），
     * 若此处仍用 toggle，一旦手势与确认之间状态被别处改过，实际结果就与文案相反。
     * 幂等：已经是目标状态时写回同值，不会把「标记为完成」变成「取消完成」。
     */
    fun setItemCompleted(itemId: Long, completed: Boolean) {
        viewModelScope.launch {
            safely("setItemCompleted") {
                lifeItemDao.updateStatus(itemId, if (completed) "COMPLETED" else "ACTIVE")
                WidgetUpdateHelper.refreshTodoWidgets()
                WidgetUpdateHelper.refreshSubscriptionWidgets()
            }
        }
    }

    /**
     * 逾期条目一键推迟到今天（显式 dueDate 优先；保留原 dueTime 与 fieldsData）。
     *
     * **「每年重复」拒绝推迟**：这些行已滚到下一次周年、本就不该出现在逾期区；
     * 万一从别的入口调进来，也不能把周年锚点改写成今天——那会毁掉整个年度语义
     * （改循环任务的日期必须走"编辑母本"，而不是推迟）。
     */
    fun rescheduleToToday(itemId: Long) {
        viewModelScope.launch {
            safely("rescheduleToToday") {
                val item = lifeItemDao.getItemById(itemId) ?: return@safely
                val template = templateDao.getTemplateById(item.templateId)
                if (template?.repeatYearly == true) return@safely
                val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                lifeItemDao.updateFieldsDataWithSchedule(itemId, item.fieldsData, todayStart, item.dueTime)
                WidgetUpdateHelper.refreshTodoWidgets()
                WidgetUpdateHelper.refreshSubscriptionWidgets()
            }
        }
    }

    /**
     * 逾期区「全部推迟」：批量推到今天。推迟是低风险操作，不逐条确认；
     * 年度重复行 [overdueOn] 本就不会出现在逾期区，这里同样按模板跳过兜底。
     */
    fun rescheduleAllToToday(itemIds: List<Long>) {
        viewModelScope.launch {
            safely("rescheduleAllToToday") {
                val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                itemIds.forEach { itemId ->
                    val item = lifeItemDao.getItemById(itemId) ?: return@forEach
                    val template = templateDao.getTemplateById(item.templateId)
                    if (template?.repeatYearly == true) return@forEach
                    lifeItemDao.updateFieldsDataWithSchedule(itemId, item.fieldsData, todayStart, item.dueTime)
                }
                WidgetUpdateHelper.refreshTodoWidgets()
                WidgetUpdateHelper.refreshSubscriptionWidgets()
            }
        }
    }

    /**
     * 待安排条目一键排期（收件箱 → 看板的整理闭环）：日期来自 M3 选择器，
     * 落当天零点（本地时区）；保留原 dueTime 与 fieldsData。
     */
    fun scheduleItem(itemId: Long, date: LocalDate) {
        viewModelScope.launch {
            safely("scheduleItem") {
                val item = lifeItemDao.getItemById(itemId) ?: return@safely
                val dayStart = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                lifeItemDao.updateFieldsDataWithSchedule(itemId, item.fieldsData, dayStart, item.dueTime)
                WidgetUpdateHelper.refreshTodoWidgets()
                WidgetUpdateHelper.refreshSubscriptionWidgets()
            }
        }
    }

    /** 看板左滑删除（确认弹窗通过后才调用）；走仓储快照入回收站，可恢复。 */
    fun deleteItem(itemId: Long) {
        // 小组件刷新已下沉到 LifeItemRepositoryImpl.delete（含此前漏掉的 habit）。
        viewModelScope.launch {
            safely("deleteItem") { itemRepository.delete(itemId) }
        }
    }
}

private const val TAG = "LifeCalendarViewModel"
