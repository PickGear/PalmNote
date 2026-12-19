package com.palmnote.ui.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.dao.FieldNumAggregate
import com.palmnote.data.db.dao.FieldValueDao
import com.palmnote.data.db.dao.LIFE_DEMO_META
import com.palmnote.data.db.dao.LifeDayCategoryCount
import com.palmnote.data.db.dao.LifeDayCount
import com.palmnote.data.db.dao.LifeItemDao
import com.palmnote.data.db.dao.LifeTemplateDao
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.model.FieldConfig
import com.palmnote.domain.model.FieldType
import com.palmnote.domain.util.LifeTemplateKind
import com.palmnote.domain.util.getKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.roundToInt

/** 近 16 周热力的周数（§14.12：热力按模板取语义，此处为「全生活记录密度」总览）。 */
private const val HEAT_WEEKS = 16

/**
 * 生活统计页数据源 —— **统计页即「本期报告」**。
 *
 * ⚠️ v1.27：原来的「周报月报」模板**已退役**（用户 2026-09-22 定：报告不该是模板），
 * 报告内容全部落在本页：4 张指标卡 + 本期/上期对比 + 分布 + 趋势 + 热力。
 *
 * 全部来自**真实聚合**（无硬编码示例值）：
 * - 今日专注分钟：专注模板（`timer`）今天会话的 `duration` 求和；
 * - 最长连胜：各打卡模板（`calendar_month`）真实连击取最大；
 * - 今日待办：待办模板（`checklist`）今天的未完成条目数；
 * - 习惯完成率：各打卡模板本周打卡天数之和 ÷ (7 × 打卡模板数)；
 * - 记录条数 / 习惯完成率的**上期值**：同一批数据按上周窗口再算一遍（**零额外查询**）；
 * - 本周记录分布：按模板分类汇总的本周条数占比（设计稿 dtl#15 的「堆叠占比条」）；
 * - 近 7 天看板 = 本周（周一起始）每日记录条数；
 * - 近 16 周热力 = 16 周 × 7 天网格（最右列 = 本周），格值 = 当日记录条数。
 *
 * 口径统一走 `LifeItemDao` 的 **demo-aware 查询（互斥）**：开演示＝只看示例，关＝只看用户自己的；
 * 且按模板可见性过滤（关闭的模板不进统计，§4.8(3) 的 11 出口之一）。
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class LifeStatsViewModel @Inject constructor(
    private val itemDao: LifeItemDao,
    private val templateDao: LifeTemplateDao,
    private val fieldValueDao: FieldValueDao,
    private val preferences: PreferencesManager
) : ViewModel() {

    private val zone = ZoneId.systemDefault()

    val state: StateFlow<LifeStatsUi> = preferences.demoMode
        .flatMapLatest { demo ->
            // 窗口在每次订阅时重算：挂着统计页跨天/跨周后重订阅会跟到新窗口。
            val today = LocalDate.now()
            val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val todayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val weekStart: LocalDate = today.with(DayOfWeek.MONDAY)
            val weekStartMs = weekStart.atStartOfDay(zone).toInstant().toEpochMilli()
            val weekEnd = weekStart.plusWeeks(1)
            val weekEndMs = weekEnd.atStartOfDay(zone).toInstant().toEpochMilli()
            val gridStart = weekStart.minusWeeks((HEAT_WEEKS - 1).toLong())
            val gridStartMs = gridStart.atStartOfDay(zone).toInstant().toEpochMilli()
            val weekDays = weekDayKeys(weekStart)
            val prevWeekDays = weekDayKeys(weekStart.minusWeeks(1))
            // 本周已过去的天数（周一 = 1，含今天）：完成率的分母不能恒按 7 算
            val weekElapsedDays = today.dayOfWeek.value

            templateDao.getAllVisibleTemplates().flatMapLatest { templates ->
                // 语义身份走统一入口（原来是 icon 字面量比较，用户改图标就会漂移）
                // 同类模板可能不止一个（用户可复制/自建第二个专注或待办模板）：
                // 统计页的数字是全 App 口径，取 firstOrNull 会让第二个模板的数据凭空消失。
                val focusTs = templates.filter { it.getKind() == LifeTemplateKind.FOCUS }
                val todoTs = templates.filter { it.getKind() == LifeTemplateKind.TODO }
                val checkinTs = templates.filter { it.getKind() == LifeTemplateKind.HABIT }

                val focusFlow = if (focusTs.isEmpty()) {
                    flowOf(0)
                } else {
                    combine(
                        focusTs.map { t ->
                            itemDao.getFocusSessionFields(t.id, todayStart, todayEnd, demo, LIFE_DEMO_META)
                                .map { sumFocusMinutes(it) }
                        }
                    ) { perTemplate -> perTemplate.sum() }
                }

                val todoFlow = if (todoTs.isEmpty()) {
                    flowOf(0)
                } else {
                    combine(
                        todoTs.map { t ->
                            itemDao.getUnfinishedCountByTemplate(
                                t.id,
                                todayStart,
                                todayEnd,
                                demo,
                                LIFE_DEMO_META
                            )
                        }
                    ) { perTemplate -> perTemplate.sum() }
                }

                // 各打卡模板的打卡天集合（连击、本期与上期完成率**共用同一份源数据**）。
                val checkinFlow = if (checkinTs.isEmpty()) {
                    flowOf(emptyList<List<String>>())
                } else {
                    combine(checkinTs.map { t -> itemDao.getDistinctCheckInDays(t.id, demo, LIFE_DEMO_META) }) { arr ->
                        arr.toList()
                    }
                }

                // 一张查询同时喂三处：16 周网格、本周柱状、本期/上期记录条数对比。
                val countsFlow = itemDao.getDayCountsBetweenDemoAware(
                    start = gridStartMs,
                    end = weekEndMs,
                    includeDemo = demo,
                    demoMeta = LIFE_DEMO_META
                )

                // 本周（7 天）按模板分类的条数 —— 「堆叠占比条」的源数据。
                val categoryFlow = itemDao.getDayCategoryCountsBetweenDemoAware(
                    start = weekStartMs,
                    end = weekEndMs,
                    includeDemo = demo,
                    demoMeta = LIFE_DEMO_META
                )

                // 「字段统计」（P4 收口）：可见模板数值字段的 SUM/AVG 聚合，SQL 直出不进内存。
                val fieldStatsFlow = fieldStatsFlowOf(numericFieldDefsOf(templates), demo)

                val baseFlow = combine(
                    focusFlow,
                    todoFlow,
                    checkinFlow,
                    countsFlow,
                    categoryFlow
                ) { focusMin, todo, checkinDays, counts, categories ->
                    val heat = buildHeatGrid(counts, gridStart, HEAT_WEEKS)
                    LifeStatsUi(
                        loaded = true,
                        focusMinutesToday = focusMin,
                        // 文案是「最长连胜」：必须取历史最长段，不能取当前连击（断卡后两者会分叉）
                        maxStreak = checkinDays.maxOfOrNull { computeCheckInLongest(it) } ?: 0,
                        todoToday = todo,
                        habitRatePercent = weeklyHabitRate(checkinDays, weekDays, weekStart, weekElapsedDays),
                        // 上一周是完整周，分母恒为 7
                        habitRatePrevPercent = weeklyHabitRate(checkinDays, prevWeekDays, weekStart.minusWeeks(1), prevWeekDays.size),
                        recordsThisWeek = heat.lastOrNull()?.sum() ?: 0,
                        recordsPrevWeek = heat.getOrNull(HEAT_WEEKS - 2)?.sum() ?: 0,
                        categoryShare = buildCategoryShare(categories),
                        heatWeeks = heat
                    )
                }

                combine(baseFlow, fieldStatsFlow) { ui, fieldStats ->
                    ui.copy(fieldStats = fieldStats)
                }
            }
        }
        // 兜底态带 loaded=true + error：此前 fallback 的 loaded=false 会让页面**永久转圈**
        //（catch 终止流、stateIn 停在初始值），用户没有任何自愈入口。
        .catchLife("stats.state", LifeStatsUi(loaded = true, error = "stats"))
        // 这一条要做 16 周热力 + 连击 + 分类占比等聚合：放到 Default，别占主线程
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            LifeStatsUi()
        )

    /** 某一周（周一起始）的 7 个日期串，用于按周统计打卡完成率。 */
    private fun weekDayKeys(weekStart: LocalDate): Set<String> = (0L until 7L).map { weekStart.plusDays(it).toString() }.toSet()

    /**
     * 「字段统计」聚合流：逐字段 [FieldValueDao.numAggregateDemoAware] 合并。
     * combine 的源顺序 = [numericFieldDefsOf] 的排序（模板 sortOrder → 字段 sortOrder），输出保持同序。
     */
    private fun fieldStatsFlowOf(
        defs: List<NumericFieldDef>,
        demo: Boolean
    ): Flow<List<LifeFieldStatUi>> {
        if (defs.isEmpty()) return flowOf(emptyList())
        val perField = defs.map { def ->
            fieldValueDao.numAggregateDemoAware(def.templateId, def.key, demo, LIFE_DEMO_META)
                .map { agg -> def to agg }
        }
        return combine(perField) { pairs -> buildFieldStats(pairs.toList()) }
    }

    /**
     * 习惯完成率（%）：各打卡模板的打卡天数之和 ÷ (计分天数 × 打卡模板数)，四舍五入。
     *
     * 分母用**已过去的天数**而不是恒定的 7：本周才过两天时按 7 算，用户把这两天都打满
     * 也只显示 28%，看着像没完成，实际是分母算错了。上一周是完整周，传 7 即可。
     */
    private fun weeklyHabitRate(
        checkinDays: List<List<String>>,
        weekDays: Set<String>,
        weekStart: LocalDate,
        daysElapsed: Int
    ): Int {
        if (checkinDays.isEmpty()) return 0
        // 分子只数**已过去的天**（weekStart 起前 N 天，有序生成——Set 无序不能用 take）：
        // 用户预填未来日期时分子会大于分母，出现「完成率 143%」这种不可能的读数。
        val elapsed = (0L until daysElapsed.coerceIn(0, weekDays.size).toLong())
            .map { weekStart.plusDays(it).toString() }.toSet()
        val done = checkinDays.sumOf { list -> list.count { it in elapsed } }
        val total = daysElapsed.coerceIn(0, weekDays.size) * checkinDays.size
        if (total <= 0) return 0
        return (done * 100.0 / total).roundToInt().coerceAtMost(100)
    }

    /** 本周各分类条数 → 占比（降序）。无记录返回空表（**不画空占位条**）。 */
    private fun buildCategoryShare(rows: List<LifeDayCategoryCount>): List<LifeCategoryShare> {
        if (rows.isEmpty()) return emptyList()
        val byCategory = rows.groupingBy { it.category }.fold(0) { acc, row -> acc + row.cnt }
        val total = byCategory.values.sum()
        if (total <= 0) return emptyList()
        return byCategory.entries
            .sortedByDescending { it.value }
            .map { LifeCategoryShare(it.key, it.value, (it.value * 100.0 / total).roundToInt()) }
    }

    /**
     * 近 [weeks] 周 × 7 天网格（外层 = 周，最右 = 本周；内层 = 周一…周日）。
     * 无记录的格子留 0（**照常画**，不留白）。
     */
    private fun buildHeatGrid(counts: List<LifeDayCount>, gridStart: LocalDate, weeks: Int): List<List<Int>> {
        val grid = MutableList(weeks) { MutableList(7) { 0 } }
        counts.forEach { row ->
            val date = runCatching { LocalDate.parse(row.day) }.getOrNull() ?: return@forEach
            val weekIndex = ChronoUnit.WEEKS.between(gridStart, date.with(DayOfWeek.MONDAY)).toInt()
            val dayIndex = date.dayOfWeek.value - 1
            if (weekIndex in 0 until weeks && dayIndex in 0..6) {
                grid[weekIndex][dayIndex] = row.cnt
            }
        }
        return grid.map { it.toList() }
    }
}

/** 统计页真实指标（默认全 0 = 无数据态）。 */
data class LifeStatsUi(
    /** 首批真实数据已到（此前全 0 默认值会先闪一帧假「无数据」）。 */
    val loaded: Boolean = false,
    /** 非空 = 数据流失败（UI 渲染错误态 + 提示重进，而不是永久转圈/假空态）。 */
    val error: String? = null,
    /** 今日专注分钟（专注模板会话 duration 求和，毫秒 / 60000）。 */
    val focusMinutesToday: Int = 0,
    /** 最长连胜（各打卡模板真实连击取最大）。 */
    val maxStreak: Int = 0,
    /** 今日待办：待办模板今天的未完成条目数。 */
    val todoToday: Int = 0,
    /** 本周习惯完成率（%）。 */
    val habitRatePercent: Int = 0,
    /** 上周习惯完成率（%，用于「与上期对比」）。 */
    val habitRatePrevPercent: Int = 0,
    /** 本周记录条数。 */
    val recordsThisWeek: Int = 0,
    /** 上周记录条数。 */
    val recordsPrevWeek: Int = 0,
    /** 本周记录分布（按模板分类，降序）；空 = 本周无记录。 */
    val categoryShare: List<LifeCategoryShare> = emptyList(),
    /** 「字段统计」：可见模板数值字段的聚合（已滤除无数据行）；空 = 无可展示字段。 */
    val fieldStats: List<LifeFieldStatUi> = emptyList(),
    /** 近 16 周热力：外层 16 列（周，最右＝本周），内层 7 天（周一…周日）。 */
    val heatWeeks: List<List<Int>> = List(HEAT_WEEKS) { List(7) { 0 } }
)

/** 一个分类在本周记录里的占比（[percent] 已按总数四舍五入，可能合计不为 100 —— 属正常）。 */
data class LifeCategoryShare(val name: String, val count: Int, val percent: Int)

/** 会话 `fieldsData` 列表 → 今日专注分钟（解析 `duration` 字段求和）。 */
private fun sumFocusMinutes(fields: List<String>): Int {
    val json = Json { ignoreUnknownKeys = true }
    val ms = fields.sumOf { raw ->
        runCatching { json.decodeFromString<JsonObject>(raw) }.getOrNull()
            ?.get("duration")
            ?.let { (it as? JsonPrimitive)?.content?.toDoubleOrNull() }
            ?: 0.0
    }
    return (ms / 60000).toInt()
}

/** 「字段统计」区块最多展示的字段数（按模板 sortOrder → 字段 sortOrder 取前 N，防查询数与 UI 失控）。 */
private const val MAX_FIELD_BLOCKS = 6

/**
 * 「字段统计」的聚合候选：数值七类型，与 [com.palmnote.data.db.FieldValueExtractor] 的 numericTypes
 * 必须保持同集 —— extractor 不写入 num 列的类型在这里查不到聚合值。
 * 可累加三种（NUMBER/CURRENCY/DURATION）以累计为主读数；率值四种以均值为主（累计无意义）。
 */
private val NUMERIC_STAT_TYPES: Set<FieldType> = setOf(
    FieldType.NUMBER, FieldType.CURRENCY, FieldType.DURATION,
    FieldType.RATING, FieldType.SLIDER, FieldType.PERCENT, FieldType.PERCENTAGE
)

private val SUM_PRIMARY_TYPES: Set<FieldType> = setOf(
    FieldType.NUMBER, FieldType.CURRENCY, FieldType.DURATION
)

/** 一个数值字段的聚合定位（模板 + 字段）。internal 仅为 [buildFieldStats] 的单测可见性。 */
internal data class NumericFieldDef(
    val templateId: Long,
    val templateName: String,
    val key: String,
    val label: String,
    val sumPrimary: Boolean,
    val currency: Boolean
)

private val fieldConfigJson = Json { ignoreUnknownKeys = true; isLenient = true }

private fun parseFieldConfigs(raw: String): List<FieldConfig> = runCatching {
    fieldConfigJson.decodeFromString<List<FieldConfig>>(raw)
}.getOrDefault(emptyList())

/**
 * 从可见模板挑出数值字段：模板按 [LifeTemplate.sortOrder]、字段按 [FieldConfig.sortOrder]，
 * 截前 [MAX_FIELD_BLOCKS] 个。不挪用 showInCard / showInList 等渲染提示键 —— 它们的语义是
 * 卡片/列表向的，统计展示不撑大其含义。
 */
private fun numericFieldDefsOf(templates: List<LifeTemplate>): List<NumericFieldDef> =
    templates.asSequence()
        .sortedBy { it.sortOrder }
        .flatMap { t ->
            parseFieldConfigs(t.fieldsConfig)
                .filter { it.type in NUMERIC_STAT_TYPES }
                .sortedBy { it.sortOrder }
                .map { cfg ->
                    NumericFieldDef(
                        templateId = t.id,
                        templateName = t.name,
                        key = cfg.key,
                        label = cfg.label,
                        sumPrimary = cfg.type in SUM_PRIMARY_TYPES,
                        // 历史种子把金额记成 NUMBER+unit=元（§15.3.6 禁改 type，展示层统一走 money 口径）
                        currency = cfg.type == FieldType.CURRENCY || cfg.unit == "元"
                    )
                }
        }
        .take(MAX_FIELD_BLOCKS)
        .toList()

/** 「字段统计」一行：某模板某数值字段的真实聚合。数值原样携带，格式化在 UI 层（LifeNumFormat）。 */
data class LifeFieldStatUi(
    val templateName: String,
    val fieldLabel: String,
    /** true = 可累加类型，[primary] 是累计（SUM）；false = 率值类型，[primary] 是均值（AVG）。 */
    val sumPrimary: Boolean,
    /** true = 金额字段（CURRENCY），UI 按 money 口径展示。 */
    val currency: Boolean,
    val primary: Double,
    /** 均值（两种主读数下都有；率值类型它就是主读数）。 */
    val avg: Double?,
    val count: Int
)

/**
 * 聚合行 → 展示模型（纯函数，便于单测）：
 * - 无数据（聚合 null / cnt 0 / 主读数 null）整行丢弃 —— 区块级「无数据自动隐藏」；
 * - 源顺序即展示顺序。
 */
internal fun buildFieldStats(pairs: List<Pair<NumericFieldDef, FieldNumAggregate?>>): List<LifeFieldStatUi> =
    pairs.mapNotNull { (def, agg) ->
        val a = agg ?: return@mapNotNull null
        if (a.cnt <= 0) return@mapNotNull null
        val primary = if (def.sumPrimary) a.total else a.avg
        LifeFieldStatUi(
            templateName = def.templateName,
            fieldLabel = def.label,
            sumPrimary = def.sumPrimary,
            currency = def.currency,
            primary = primary ?: return@mapNotNull null,
            avg = a.avg,
            count = a.cnt
        )
    }
