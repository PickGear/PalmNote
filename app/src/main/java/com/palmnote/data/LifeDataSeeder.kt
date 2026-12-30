package com.palmnote.data

import android.content.Context
import androidx.room.withTransaction
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.model.ReminderSpec
import com.palmnote.domain.repository.LifeTemplateRepository
import com.palmnote.domain.util.BuiltinGoalTemplate
import com.palmnote.domain.util.kindFromIcon
import com.palmnote.ui.theme.lifeTemplateIdentityHex
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 生活模板种子（P2，§五 / §7.3）。
 * 种子版本 3（2026-09-24）：在 2 的基础上为「打卡」和「专注」补「备注」TEXT 字段。
 * 铁律：**不删除任何模板行**（唯一例外见 [removeRetiredBuiltinTemplates]：只退役**系统型**模板、
 * 且该模板下**无任何用户记录**）；已有字段不改 key / type；重写只做「配置变更 + 纯新增」（§5.0）。
 * 投递红线：用户改过的模板（customizedTemplateIds 显式声明 或 current != lastSynced 隐式判定）绝不被覆盖。
 */
class LifeDataSeeder(
    @ApplicationContext private val context: Context,
    private val templateRepo: LifeTemplateRepository,
    private val appDatabase: AppDatabase,
    private val syncPrefs: android.content.SharedPreferences? = null
) {
    companion object {
        /** 当前种子版本；每次重写种子默认值时 +1（§7.3 seedVersion 投递）。 */
        const val SEED_VERSION = 16
        private const val KEY_SEED_VERSION = "life_seed_version"
        private const val KEY_CUSTOMIZED = "customized_template_ids"

        /**
         * 已退役的内置模板（按 icon 识别身份）：不再播种，并在存量安装上清理。
         * 目前仅 `BarChart`（周报月报，v1.27 退役 → 报告改由统计页承担）。
         */
        private val RETIRED_BUILTIN_ICONS = setOf("BarChart")
    }

    /** 显式「已被用户编辑」的内置模板 id 集合（§7.3：与 lastSynced 隐式判定双保险）。 */
    fun customizedTemplateIds(): Set<Long> = syncPrefs?.getStringSet(KEY_CUSTOMIZED, emptySet())
        ?.mapNotNull { it.toLongOrNull() }
        ?.toSet()
        ?: emptySet()

    /**
     * 种子的**本地化副本**：名称 / 描述**不动**（它们由显示层经 `getDisplayName` /
     * `getDisplayDescription` 按语义身份翻译，名字列存中文快照是既定设计），
     * 只本地化 fieldsConfig 与 statusFlowConfig 里的**展示文案**——字段标签、
     * 表格列契约、选项、单位、占位提示、状态标签——经 DemoTexts 按当前应用语言映射。
     *
     * fields_config 的同步标记记录的就是这份本地化串：语言切换后 localized != 标记，
     * 未定制的内置模板自动重写为新语言；用户改过的（stored != 标记）由既有判定跳过。
     */
    private fun localizedSeed(seed: LifeTemplate): LifeTemplate = seed.copy(
        fieldsConfig = DemoTexts.localizeJson(context, seed.fieldsConfig),
        statusFlowConfig = DemoTexts.localizeJson(context, seed.statusFlowConfig)
    )

    fun markCustomized(templateId: Long) {
        val prefs = syncPrefs ?: return
        val ids = prefs.getStringSet(KEY_CUSTOMIZED, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (ids.add(templateId.toString())) prefs.edit().putStringSet(KEY_CUSTOMIZED, ids).apply()
    }

    /**
     * 「恢复出厂」（§4.1）：唯一把 id 从 customized 集合移除的动作；
     * 模板回到种子值并重新纳入投递。不减少任何 LifeItem。
     */
    suspend fun restoreToSeed(templateId: Long) {
        val stored = templateRepo.getTemplateById(templateId) ?: return
        if (!stored.isBuiltin) return
        val seed = lifeTemplateSeeds.firstOrNull { it.icon == stored.icon }?.let(::localizedSeed) ?: return
        templateRepo.updateTemplate(
            stored.copy(
                name = seed.name, category = seed.category, description = seed.description,
                color = seed.color, fieldsConfig = seed.fieldsConfig,
                statusFlowConfig = seed.statusFlowConfig, linkConfig = seed.linkConfig,
                availableLayouts = seed.availableLayouts, isSpecial = seed.isSpecial,
                reminderConfig = seed.reminderConfig,
                // 恢复出厂要连「每年重复」一起回到种子值：它是模板语义的一部分，
                // 漏掉会让用户点了「恢复出厂」却发现生日还是不自增（选择性复制的典型遗漏）
                repeatYearly = seed.repeatYearly,
                updatedAt = System.currentTimeMillis()
            )
        )
        recordSynced(stored.icon, seed.fieldsConfig)
        val prefs = syncPrefs ?: return
        val ids = prefs.getStringSet(KEY_CUSTOMIZED, emptySet())?.toMutableSet() ?: return
        if (ids.remove(templateId.toString())) prefs.edit().putStringSet(KEY_CUSTOMIZED, ids).apply()
    }

    suspend fun seedIfEmpty() {
        val existingTemplates = templateRepo.getAllTemplates().first()
        if (existingTemplates.isEmpty()) {
            appDatabase.withTransaction {
                seedTemplates()
            }
            // 标记记录的是**实际写入**的本地化串：语言切换后 localized != 标记，才能触发重同步
            lifeTemplateSeeds.forEach { recordSynced(it.icon, localizedSeed(it).fieldsConfig) }
            recordSeedVersion()
        } else {
            // 版本升级新增的内置模板：存量安装按 icon 补插（如「专注」/「身体记录」/「物品维护」）
            val firstSeedDelivery = syncPrefsHasNoFieldBaseline()
            migrateCustomizedTemplateIds(existingTemplates)
            removeRetiredBuiltinTemplates()
            ensureBuiltinTemplatesExist()
            refreshBuiltinFieldsConfigs(applySeedWithoutBaseline = firstSeedDelivery)
            syncBuiltinStaticProps()
            recordSeedVersion()
        }
    }

    private fun recordedSeedVersion(): Int = syncPrefs?.getInt(KEY_SEED_VERSION, 0) ?: 0

    /**
     * 首次投递必须是「没有任何字段基线」的旧安装。
     * v2 全新安装只写了 seedVersion、没有写 fields_config:*；若只看 seedVersion，
     * 这类安装升到 v3 时会漏投递新字段。
     */
    private fun syncPrefsHasNoFieldBaseline(): Boolean {
        val prefs = syncPrefs ?: return false
        return !prefs.all.any { (key, _) -> key.startsWith("fields_config:") }
    }

    private fun recordSeedVersion() {
        if (recordedSeedVersion() < SEED_VERSION) {
            syncPrefs?.edit()?.putInt(KEY_SEED_VERSION, SEED_VERSION)?.apply()
        }
    }

    /**
     * 首次建立显式自定义集合（§7.3 老用户兜底）。
     *
     * 已有 `lastSynced` 且当前值与快照不同，说明用户改过模板；必须先把 id 纳入保护集合，
     * 再做首次种子投递。无 `lastSynced` 的旧安装视为未编辑过的旧种子：当时内置模板尚不可编辑，
     * 因此由 [refreshBuiltinFieldsConfigs] 直接应用新种子。
     */
    private fun migrateCustomizedTemplateIds(existing: List<LifeTemplate>) {
        val prefs = syncPrefs ?: return
        if (prefs.contains(KEY_CUSTOMIZED)) return
        val customized = existing
            .asSequence()
            .filter { it.isBuiltin }
            .filter { stored ->
                val lastSynced = prefs.getString(syncKey(stored.icon), null)
                lastSynced != null && stored.fieldsConfig != lastSynced
            }
            .map { it.id.toString() }
            .toMutableSet()
        prefs.edit().putStringSet(KEY_CUSTOMIZED, customized).apply()
    }

    /** 存量安装补插缺失的内置模板（按 icon 识别身份），写入本地化副本。 */
    private suspend fun ensureBuiltinTemplatesExist() {
        val existingIcons = templateRepo.getAllTemplates().first().map { it.icon }.toSet()
        val missing = lifeTemplateSeeds.filter { it.icon !in existingIcons }
        if (missing.isEmpty()) return
        appDatabase.withTransaction {
            missing.forEach { templateRepo.insertTemplate(localizedSeed(it)) }
        }
    }

    /**
     * 退役内置模板（v1.27）：把**已从种子中移除**的系统型模板行从库里清掉。
     *
     * ⚠️ 这是本仓库**第一次删除内置模板行** —— 原铁律是「不删除任何模板行」（见类注释），
     * 此处属**用户明确要求的撤销**（2026-09-22：「周报月报应该放在统计里面」）。
     * 为守住铁律的**本意**（保护用户数据），这里加一道闸：**该模板下只要还有用户自己的记录就不删**，
     * 宁可留一个不再展示的行，也不制造孤儿记录。
     *
     * 幂等：退役列表为空或无匹配行即无动作，重复启动安全。
     */
    private suspend fun removeRetiredBuiltinTemplates() {
        val existing = templateRepo.getAllTemplates().first()
        existing
            .filter { it.isBuiltin && it.icon in RETIRED_BUILTIN_ICONS }
            .forEach { stored ->
                val userItems = appDatabase.lifeItemDao().countUserItemsByTemplate(stored.id)
                if (userItems == 0) {
                    templateRepo.deleteTemplateCascade(stored.id)
                }
            }
    }

    /**
     * 存量安装：把内置模板的 fieldsConfig 同步为种子值，但**不动用户自定义过的模板**。
     * 双重判定（§7.3）：customizedTemplateIds 显式声明 / current == lastSynced 隐式判定，两者都过才写。
     * 无同步记录且尚未记录 seedVersion（首次投递）时也允许增量补字段；
     * 其它情况下无同步记录只建立基线，保证后续种子变更能正常识别「用户没改过」并修复。
     */
    private suspend fun refreshBuiltinFieldsConfigs(applySeedWithoutBaseline: Boolean) {
        val existing = templateRepo.getAllTemplates().first()
        val seedByIdentity = lifeTemplateSeeds.associateBy { it.icon }
        val customized = customizedTemplateIds()
        existing.filter { it.isBuiltin }.forEach { stored ->
            if (stored.id in customized) return@forEach // 显式声明：用户改过，绝不覆盖
            val seed = seedByIdentity[stored.icon]?.let(::localizedSeed) ?: return@forEach
            applySeedToBuiltin(stored, seed, applySeedWithoutBaseline)
        }
    }

    private suspend fun applySeedToBuiltin(stored: LifeTemplate, seed: LifeTemplate, applySeedWithoutBaseline: Boolean) {
        if (stored.fieldsConfig == seed.fieldsConfig) {
            recordSynced(stored.icon, seed.fieldsConfig)
            return
        }
        val lastSynced = syncPrefs?.getString(syncKey(stored.icon), null)
        if (lastSynced == null && applySeedWithoutBaseline && hasFieldsOutsideSeed(stored.fieldsConfig, seed.fieldsConfig)) {
            // 第一次投递无法凭基线区分旧种子和用户字段；只要存量含有种子之外的 key，就永久纳入保护。
            markCustomized(stored.id)
        }
        val canApplySeed = (lastSynced != null && stored.fieldsConfig == lastSynced) ||
            (lastSynced == null && applySeedWithoutBaseline)
        when {
            canApplySeed -> {
                // 已有历史基线时，存量就是旧种子；按约定整份应用新种子，兼容配置变更与纯新增。
                // 首次投递没有基线，只补缺失字段，避免覆盖无法识别的旧用户字段。
                val appliedConfig = if (lastSynced != null) {
                    seed.fieldsConfig
                } else {
                    mergeMissingSeedFields(stored.fieldsConfig, seed.fieldsConfig)
                }
                if (appliedConfig != stored.fieldsConfig) {
                    templateRepo.updateTemplate(
                        stored.copy(fieldsConfig = appliedConfig, updatedAt = System.currentTimeMillis())
                    )
                }
                recordSynced(stored.icon, appliedConfig)
            }
            // 建立基线：把当前值记为「上次写入值」，供下一次种子变更比对。
            lastSynced == null -> recordSynced(stored.icon, stored.fieldsConfig)
        }
    }

    private fun hasFieldsOutsideSeed(storedConfig: String, seedConfig: String): Boolean {
        val stored = runCatching { Json.decodeFromString<JsonArray>(storedConfig) }.getOrNull()
        val seed = runCatching { Json.decodeFromString<JsonArray>(seedConfig) }.getOrNull()
        val storedKeys = stored?.let(::fieldKeys)
        val seedKeys = seed?.let(::fieldKeys)
        // 任一侧不可解析都按「有种子之外的字段」处理，走保守保护分支。
        return storedKeys == null || seedKeys == null || !seedKeys.containsAll(storedKeys)
    }

    /**
     * 只追加种子中新增、存量模板尚无的字段（仅供首次无基线的旧安装投递）。
     *
     * 存量字段及其顺序原样保留，避免首次投递覆盖用户字段；
     * 任一侧 JSON 不合法时返回存量值，宁可少迁移也不破坏模板。
     */
    private fun mergeMissingSeedFields(storedConfig: String, seedConfig: String): String {
        val stored = runCatching { Json.decodeFromString<JsonArray>(storedConfig) }.getOrNull()
        val seed = runCatching { Json.decodeFromString<JsonArray>(seedConfig) }.getOrNull()
        return when {
            stored == null -> storedConfig
            stored.isEmpty() -> seedConfig
            seed == null -> storedConfig
            else -> {
                val storedKeys = fieldKeys(stored) ?: return storedConfig
                val missing = missingSeedFields(seed, storedKeys) ?: return storedConfig
                if (missing.isEmpty()) {
                    storedConfig
                } else {
                    Json.encodeToString(JsonArray.serializer(), JsonArray(stored + missing))
                }
            }
        }
    }

    private fun fieldKeys(fields: JsonArray): Set<String>? {
        val keys = mutableSetOf<String>()
        fields.forEach { field ->
            val key = ((field as? JsonObject)?.get("key") as? JsonPrimitive)?.content ?: return null
            keys += key
        }
        return keys
    }

    private fun missingSeedFields(seed: JsonArray, storedKeys: Set<String>): List<JsonElement>? {
        val missing = mutableListOf<JsonElement>()
        seed.forEach { field ->
            val key = ((field as? JsonObject)?.get("key") as? JsonPrimitive)?.content ?: return null
            if (key !in storedKeys) missing += field
        }
        return missing
    }

    /**
     * 存量安装：把内置模板的身份色、isSpecial 与**分类**同步为种子值（A6 / A7，定案 26 / §5.0）。
     * P1 起颜色与分类都有编辑入口：用户在编辑器改过的模板（customized 集合内）跳过同步。
     *
     * 分类进同步（seedVersion 16，随「追踪」第四分类落地）：存量安装的记录追踪模板
     * 从「记录」迁到「追踪」靠这里——幂等，已同值即无动作。
     */
    private suspend fun syncBuiltinStaticProps() {
        val existing = templateRepo.getAllTemplates().first()
        val seedByIdentity = lifeTemplateSeeds.associateBy { it.icon }
        val customized = customizedTemplateIds()
        existing.filter { it.isBuiltin && it.id !in customized }.forEach { stored ->
            val seed = seedByIdentity[stored.icon] ?: return@forEach
            if (stored.color != seed.color || stored.isSpecial != seed.isSpecial || stored.category != seed.category) {
                templateRepo.updateTemplate(
                    stored.copy(
                        color = seed.color,
                        isSpecial = seed.isSpecial,
                        category = seed.category,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun recordSynced(icon: String, config: String) {
        val prefs = syncPrefs ?: return
        if (prefs.getString(syncKey(icon), null) != config) {
            prefs.edit().putString(syncKey(icon), config).apply()
        }
    }

    private fun syncKey(icon: String) = "fields_config:$icon"

    // ============================================================
    // 种子定义（§5.0 表 / §14.11）
    // ============================================================

    private fun flowJson(vararg statuses: Pair<String, String>, detailMode: String = "ITEM"): String {
        val statusesJson = (listOf("ACTIVE" to "进行中") + statuses)
            .joinToString(", ") { """{"key":"${it.first}","label":"${it.second}"}""" }
        return """{"detailMode":"$detailMode","defaultStatus":"ACTIVE","statuses":[$statusesJson]}"""
    }

    internal val lifeTemplateSeeds: List<LifeTemplate> = listOf(
        // ── 1 存钱计划（§5.0 #1）：currentAmount 开进度 + progressTargetKey + REMAINING 派生 + 凭证 IMAGE ──
        buildTemplate(
            "存钱计划", "计划", "savings", "设定存款目标，记录储蓄进度", 1,
            """[{"key":"targetAmount","label":"目标金额","type":"NUMBER","required":false,"unit":"元","showInCard":true,"sortOrder":1},{"key":"currentAmount","label":"已存金额","type":"NUMBER","required":false,"unit":"元","showInCard":true,"showAsProgress":true,"progressTargetKey":"targetAmount","step":500,"sortOrder":2},{"key":"deadline","label":"目标日期","type":"DATE","required":false,"showInCard":true,"sortOrder":3},{"key":"remain","label":"还差","type":"REMAINING","options":["targetAmount","currentAmount"],"showInCard":true,"sortOrder":4},{"key":"voucher","label":"凭证","type":"IMAGE","showInCard":false,"sortOrder":5},{"key":"details","label":"明细","type":"TABLE","options":["name:名目:TEXT","amount:金额:CURRENCY"],"showInCard":false,"sortOrder":6},{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":7}]""",
            """["card","list","timeline"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["TODO","NOTE"]}"""
        ),
        // ── 2 购物计划（§14.3）：spent 进度 + items_detail 明细表（定案 20：旧 items/photo 字段退役，
        //    数据保留但不再进详情结构区 —— consumedKeys 兜底隐藏存量自定义安装）──
        buildTemplate(
            "购物计划", "计划", "shopping_cart", "管理购物清单和预算", 2,
            """[{"key":"budget","label":"预算金额","type":"NUMBER","required":false,"unit":"元","showInCard":true,"sortOrder":1},{"key":"spent","label":"已花费","type":"NUMBER","required":false,"unit":"元","showInCard":true,"showAsProgress":true,"progressTargetKey":"budget","sortOrder":2},{"key":"store","label":"店铺","type":"LOCATION","required":false,"showInCard":false,"sortOrder":3},{"key":"category","label":"分类","type":"MULTI_SELECT","options":["日用","服饰","数码","食品","其他"],"showInCard":false,"sortOrder":4},{"key":"items_detail","label":"购物明细","type":"TABLE","options":["name:品名:TEXT","price:单价:CURRENCY","qty:数量:NUMBER","bought:已买:BOOLEAN"],"showInCard":true,"sortOrder":5}]""",
            """["card","list"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["TODO","NOTE"]}"""
        ),
        // ── 3 待办（§5.0 #3，原无字段）：deadline chips + subtasks 清单；detailMode=PLAN ──
        buildTemplate(
            "待办", "计划", "checklist", "管理日常待办事项", 3,
            """[{"key":"deadline","label":"截止日期","type":"DATE","required":false,"showInCard":true,"sortOrder":1},{"key":"subtasks","label":"子任务","type":"CHECKLIST","showInCard":true,"sortOrder":2}]""",
            """["list","card"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档", detailMode = "PLAN"),
            """{"allowCrossLink":true,"targetTypes":["NOTE","MOMENT"]}"""
        ),
        // ── 4 旅行计划（§14.4）：companions PERSON + booked 进度 + itinerary TABLE + photos IMAGE + route MAP ──
        buildTemplate(
            "旅行计划", "计划", "flight", "规划旅行，记录美好回忆", 4,
            """[
            {"key":"destination","label":"目的地","type":"LOCATION","required":true,"showInCard":true,"sortOrder":1},
            {"key":"startDate","label":"出发日期","type":"DATE","required":true,"showInCard":true,"sortOrder":2},
            {"key":"endDate","label":"返程日期","type":"DATE","required":false,"showInCard":false,"sortOrder":3},
            {"key":"budget","label":"预算","type":"CURRENCY","required":false,"showInCard":true,"sortOrder":4},
            {"key":"booked","label":"已订","type":"CURRENCY","required":false,"showInCard":false,"showAsProgress":true,"progressTargetKey":"budget","sortOrder":5},
            {"key":"companions","label":"同行人","type":"PERSON","showInCard":false,"sortOrder":6},
            {"key":"itinerary","label":"行程明细","type":"TABLE","options":["day:天:TEXT","place:地点:TEXT","traffic:交通:TEXT","cost:费用:CURRENCY"],"showInCard":true,"sortOrder":7},
            {"key":"photos","label":"照片","type":"IMAGE","showInCard":false,"sortOrder":8},
            {"key":"route","label":"路线","type":"MAP","showInCard":false,"sortOrder":9}]""",
            """["card","list","timeline"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["TODO","NOTE"]}"""
        ),
        // ── 5 阅读：currentPage 进度 + rating + cover ──
        buildTemplate(
            "阅读", "计划", "menu_book", "记录阅读进度", 6,
            """[{"key":"totalPages","label":"总页数","type":"NUMBER","required":false,"unit":"页","showInCard":true,"sortOrder":1},{"key":"currentPage","label":"当前页数","type":"NUMBER","required":false,"unit":"页","showInCard":true,"showAsProgress":true,"progressTargetKey":"totalPages","sortOrder":2},{"key":"author","label":"作者","type":"TEXT","required":false,"showInCard":false,"sortOrder":3},{"key":"rating","label":"评分","type":"RATING","showInCard":true,"sortOrder":4},{"key":"tags","label":"标签","type":"TAG","showInCard":false,"sortOrder":5},{"key":"cover","label":"封面","type":"IMAGE","showInCard":false,"sortOrder":6},{"key":"excerpt","label":"书摘","type":"RICH_TEXT","placeholder":"摘一句打动你的话","showInCard":false,"sortOrder":7}]""",
            """["card","list","timeline"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["NOTE","TODO"]}"""
        ),
        // ── 6 学习计划：completedLessons 进度 + duration + lessons 清单；detailMode=PLAN ──
        buildTemplate(
            "学习计划", "计划", "school", "添加课程，追踪学习进度", 5,
            """[{"key":"courseName","label":"课程名称","type":"TEXT","required":true,"showInCard":true,"sortOrder":1},{"key":"totalLessons","label":"总节数","type":"NUMBER","required":false,"unit":"节","showInCard":true,"sortOrder":2},{"key":"completedLessons","label":"完成节数","type":"NUMBER","required":false,"unit":"节","showInCard":true,"showAsProgress":true,"progressTargetKey":"totalLessons","sortOrder":3},{"key":"duration","label":"单次时长","type":"DURATION","required":false,"unit":"分钟","showInCard":false,"sortOrder":4},{"key":"lessons","label":"课时清单","type":"CHECKLIST","showInCard":false,"sortOrder":5},{"key":"rating","label":"评分","type":"RATING","showInCard":false,"sortOrder":6},{"key":"notes","label":"笔记","type":"RICH_TEXT","placeholder":"今天学到了什么？","showInCard":false,"sortOrder":7}]""",
            """["card","list","timeline"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档", detailMode = "PLAN"),
            """{"allowCrossLink":true,"targetTypes":["TODO","NOTE"]}"""
        ),
        // ── 7 倒计时：remainDays ELAPSED 派生 + 配图 ──
        buildTemplate(
            "倒计时", "时间", "timer_off", "记录重要事件倒计时", 14,
            """[{"key":"targetDate","label":"目标日期","type":"DATE","required":true,"showInCard":true,"sortOrder":1},{"key":"reminder","label":"提醒","type":"BOOLEAN","required":false,"defaultValue":"true","showInCard":true,"sortOrder":2},{"key":"remainDays","label":"剩余天数","type":"ELAPSED","options":["targetDate"],"showInCard":true,"sortOrder":3},{"key":"photo","label":"配图","type":"IMAGE","showInCard":false,"sortOrder":4},{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":5}]""",
            """["card","list"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["NOTE","TODO"]}""",
            reminderConfig = ReminderSpec(ReminderSpec.Kind.COUNTDOWN, dateKey = "targetDate")
        ),
        // ── 8 正数日：elapsedDays ELAPSED 派生 + 配图 ──
        buildTemplate(
            "正数日", "时间", "trending_up", "记录一个值得纪念的起点", 15,
            """[{"key":"start_date","label":"起始日期","type":"DATE","required":true,"showInCard":true,"sortOrder":1},{"key":"elapsedDays","label":"已经过","type":"ELAPSED","options":["start_date"],"showInCard":true,"sortOrder":2},{"key":"milestones","label":"里程碑","type":"TAG","showInCard":false,"sortOrder":3},{"key":"reminder","label":"提醒","type":"BOOLEAN","required":false,"defaultValue":"true","showInCard":false,"sortOrder":4},{"key":"photo","label":"配图","type":"IMAGE","showInCard":false,"sortOrder":5},{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":6}]""",
            """["card","list"]""", flowJson("COMPLETED" to "已完成", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["NOTE","TODO"]}""",
            reminderConfig = ReminderSpec(ReminderSpec.Kind.MILESTONE, dateKey = "start_date")
        ),
        // ── 9 生日：person + avatar + lunar（v2：+关系/提前提醒/礼物想法，2026-11-11）──
        buildTemplate(
            "生日", "时间", "cake", "记录重要日期", 13,
            """[{"key":"date","label":"日期","type":"DATE","required":true,"showInCard":true,"showInDetail":false,"sortOrder":1},""" +
                """{"key":"reminder","label":"提醒","type":"BOOLEAN","required":false,""" +
                """"defaultValue":"true","showInCard":true,"showInDetail":false,"sortOrder":2},""" +
                """{"key":"relation","label":"关系","type":"SELECT",""" +
                """"options":["家人","亲戚","朋友","同学","同事","其他"],"showInCard":true,"sortOrder":3},""" +
                """{"key":"advanceDays","label":"提前提醒","type":"NUMBER","required":false,""" +
                """"unit":"天","min":0.0,"max":30.0,"showInCard":false,"showInDetail":false,"sortOrder":4},""" +
                """{"key":"gifts","label":"礼物","type":"CHECKLIST","showInCard":false,"sortOrder":5},""" +
                """{"key":"person","label":"人物","type":"PERSON","showInCard":false,"showInDetail":false,"sortOrder":6},""" +
                """{"key":"avatar","label":"头像","type":"IMAGE","showInCard":false,"showInDetail":false,"sortOrder":7},""" +
                """{"key":"photos","label":"生日照片","type":"IMAGE","showInCard":false,"sortOrder":8},""" +
                """{"key":"lunar","label":"按农历重复","type":"BOOLEAN","showInCard":false,"showInDetail":false,"sortOrder":9},""" +
                """{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":10}]""",
            """["card","list"]""", flowJson("ARCHIVED" to "已归档"),
            """{"allowCrossLink":false,"targetTypes":[]}""",
            reminderConfig = ReminderSpec(ReminderSpec.Kind.BIRTHDAY, dateKey = "date"),
            // 生日**天生**每年重复（提醒路径一直这么认为），种子里直接给对默认值
            repeatYearly = true
        ),
        // ── 10 纪念日 v2：person + 相册 + 关系 / 提前量 / 农历（与生日 v2 同族，视觉身份另出稿）──
        buildTemplate(
            "纪念日", "时间", "celebration", "记录那些值得铭记的日子", 16,
            """[{"key":"date","label":"日期","type":"DATE","required":true,"showInCard":true,"sortOrder":1},""" +
                """{"key":"reminder","label":"提醒","type":"BOOLEAN","required":false,""" +
                """"defaultValue":"true","showInCard":false,"showInDetail":false,"sortOrder":2},""" +
                """{"key":"relation","label":"关系","type":"SELECT",""" +
                """"options":["家人","亲戚","朋友","同学","同事","其他"],"showInCard":true,"sortOrder":3},""" +
                """{"key":"advanceDays","label":"提前提醒","type":"NUMBER","required":false,""" +
                """"unit":"天","min":0.0,"max":30.0,"showInCard":false,"showInDetail":false,"sortOrder":4},""" +
                """{"key":"person","label":"人物","type":"PERSON","showInCard":false,"sortOrder":5},""" +
                """{"key":"photos","label":"相册","type":"IMAGE","showInCard":false,"sortOrder":6},""" +
                """{"key":"lunar","label":"按农历重复","type":"BOOLEAN","showInCard":false,"showInDetail":false,"sortOrder":7},""" +
                """{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":8}]""",
            """["card","list"]""", flowJson("ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["NOTE","TODO"]}""",
            reminderConfig = ReminderSpec(ReminderSpec.Kind.ANNIVERSARY, dateKey = "date"),
            // 纪念日同理：每年到日子都该重新数一遍
            repeatYearly = true
        ),
        // ── 11 打卡：currentStreak 进度（STREAK 派生待 P4 聚合层）+ 备注 ──
        buildTemplate(
            "打卡", "记录", "calendar_month", "记录每日打卡习惯", 7,
            """[{"key":"targetDays","label":"目标天数","type":"NUMBER","required":false,"unit":"天","showInCard":false,"sortOrder":1},""" +
                """{"key":"currentStreak","label":"连续天数","type":"NUMBER","required":false,"unit":"天","showInCard":true,""" +
                """"showAsProgress":true,"progressTargetKey":"targetDays","sortOrder":2},""" +
                """{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":3}]""",
            """["card","list"]""", flowJson("PAUSED" to "已暂停", "COMPLETED" to "已完成", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":false,"targetTypes":[]}"""
        ),
        // ── 12 心情（原无字段）：mood chips + energy 拖动 + factors + note ──
        buildTemplate(
            "心情", "记录", "mood", "记录每日心情", 8,
            """[{"key":"mood","label":"心情","type":"SELECT","options":["开心","平静","疲惫","难过","焦虑"],"showInCard":true,"sortOrder":1},{"key":"energy","label":"精力","type":"SLIDER","min":0.0,"max":100.0,"step":5.0,"showInCard":true,"sortOrder":2},{"key":"factors","label":"影响因素","type":"MULTI_SELECT","options":["工作","学习","健康","家庭","社交","天气"],"showInCard":false,"sortOrder":3},{"key":"note","label":"备注","type":"RICH_TEXT","placeholder":"此刻的感觉，因为什么？","showInCard":false,"sortOrder":4}]""",
            """["card","list"]""", flowJson("ARCHIVED" to "已归档"),
            """{"allowCrossLink":false,"targetTypes":[]}"""
        ),
        // ── 13 日记（原无字段）：weather + mood + photos + content + location ──
        buildTemplate(
            "日记", "记录", "book", "记录每日心情和想法", 9,
            """[{"key":"weather","label":"天气","type":"SELECT","options":["晴","阴","雨","雪"],"showInCard":true,"sortOrder":1},{"key":"mood","label":"心情","type":"SELECT","options":["开心","平静","疲惫","难过","焦虑"],"showInCard":true,"sortOrder":2},{"key":"content","label":"正文","type":"RICH_TEXT","placeholder":"今天最值得记住的一件小事？","showInCard":false,"sortOrder":3},{"key":"photos","label":"配图","type":"IMAGE","showInCard":false,"sortOrder":4},{"key":"location","label":"地点","type":"LOCATION","showInCard":false,"sortOrder":5}]""",
            """["card","list"]""", flowJson("ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["MOMENT","TODO","NOTE"]}"""
        ),
        // ── 14 订阅记录：周期 chips（修 monthly 直出）+ daysToBilling ELAPSED + URL ──
        buildTemplate(
            "订阅记录", "记录", "subscriptions", "管理你的订阅服务", 10,
            """[{"key":"price","label":"扣费金额","type":"NUMBER","required":false,"unit":"元","showInCard":true,"sortOrder":1},{"key":"billingCycle","label":"扣费周期","type":"SELECT","required":true,"options":["monthly","quarterly","yearly"],"showInCard":true,"sortOrder":2},{"key":"billingDay","label":"扣费日","type":"NUMBER","required":false,"unit":"号","showInCard":false,"sortOrder":3},{"key":"nextBilling","label":"下次扣费","type":"DATE","required":false,"showInCard":true,"sortOrder":4},{"key":"daysToBilling","label":"距扣费","type":"ELAPSED","options":["nextBilling"],"showInCard":true,"sortOrder":5},{"key":"billingHistory","label":"扣费历史","type":"TABLE","options":["date:扣费日:DATE","amount:金额:CURRENCY"],"showInCard":false,"sortOrder":6},{"key":"url","label":"管理链接","type":"URL","showInCard":false,"sortOrder":7}]""",
            """["card","list"]""", flowJson("PAUSED" to "已暂停", "ARCHIVED" to "已归档"),
            """{"allowCrossLink":true,"targetTypes":["BILL"]}""",
            reminderConfig = ReminderSpec(ReminderSpec.Kind.SUBSCRIPTION)
        ),
        // ── 15 周报月报 → **已退役（v1.27）**：报告不是模板，改由**统计页**承担 ──
        //    用户 2026-09-22 定：它没有「手」（无字段）、没有新建入口、本体就是聚合结果，
        //    放在模板列表里既无处可进也无人可配。存量行由 removeRetiredBuiltinTemplates() 清理。
        //    ⚠️ 编号 15 就此空出，不重排后续编号（避免与 §5.0 表的历史编号打架）。
        // ── 16 专注（系统型）：计时能力不依赖字段，备注由详情页渲染 ──
        buildTemplate(
            "专注", "记录", "timer", "番茄钟专注计时", 11,
            """[{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":1}]""",
            """["card","list"]""", "{}", "{}", isSpecial = true
        ),
        // ── 17 身体记录（新增 A，§5.3；定案 25）：体重步进 + 睡眠 + BMI 派生 ──
        buildTemplate(
            "身体记录", "记录", "fitness_center", "记录体重、睡眠与运动，健康看得见", 17,
            """[{"key":"weight","label":"体重","type":"NUMBER","required":false,"unit":"kg","min":20.0,"max":300.0,"step":0.1,"showInCard":true,"sortOrder":1},{"key":"sleep","label":"睡眠","type":"DURATION","required":false,"unit":"小时","showInCard":true,"sortOrder":2},{"key":"exercise","label":"运动","type":"CHECKLIST","showInCard":false,"sortOrder":3},{"key":"height","label":"身高","type":"NUMBER","required":false,"unit":"cm","min":50.0,"max":250.0,"showInCard":false,"sortOrder":4},{"key":"bmi","label":"BMI","type":"FORMULA","defaultValue":"weight / (height * height / 10000)","showInCard":true,"sortOrder":5},{"key":"nextCheckup","label":"下次体检","type":"DATE","showInCard":false,"sortOrder":6}]""",
            """["card","list"]""", flowJson("ARCHIVED" to "已归档"),
            """{"allowCrossLink":false,"targetTypes":[]}"""
        ),
        // ── 18 物品维护（新增 B，§5.3；定案 25）：周期提醒，与「物品」资产台账互补 ──
        buildTemplate(
            "物品维护", "计划", "build", "滤芯、牙刷等消耗品的更换周期提醒（区别于「物品」的资产台账）", 18,
            """[{"key":"item","label":"物品","type":"TEXT","required":true,"showInCard":true,"sortOrder":1},""" +
                """{"key":"boughtAt","label":"更换日期","type":"DATE","required":false,"showInCard":true,"sortOrder":2},""" +
                """{"key":"cycle","label":"更换周期","type":"DURATION","required":false,"unit":"天","showInCard":false,"sortOrder":3},""" +
                """{"key":"photo","label":"照片","type":"IMAGE","showInCard":false,"sortOrder":4},""" +
                """{"key":"reminder","label":"提醒","type":"BOOLEAN","required":false,""" +
                """"defaultValue":"true","showInCard":false,"sortOrder":5}]""",
            """["card","list"]""", flowJson("ARCHIVED" to "已归档"),
            """{"allowCrossLink":false,"targetTypes":[]}""",
            // 周期提醒（audit-1110 补齐描述承诺）：起点 boughtAt + cycle 天数，Worker 到周期/过期提醒
            reminderConfig = ReminderSpec(ReminderSpec.Kind.UPKEEP, dateKey = "boughtAt")
        ),
        // ── 20 记录追踪（新增，2026-12-29）：累计型记录，每次发生追加一条（dueDate=发生日）──
        //    与「打卡」的区别：打卡是「今天有没有」（toggle、软撤销），记录追踪是
        //    「这件事累计发生过几次」（只增不退，一天最多一条）。详情页给累计统计 +「记录今天」。
        //    V3 独立成第四分类「追踪」（与时间/计划/记录同级，seedVersion 15→16 随分类迁移）：
        //    事项→事件两级结构，创建统一走事项库面板。
        buildTemplate(
            "记录追踪", "追踪", "track", "记录一件事每次发生的时间，累计统计", 20,
            """[{"key":"note","label":"备注","type":"TEXT","required":false,"showInCard":false,"sortOrder":1}]""",
            """["card","list"]""", flowJson("ARCHIVED" to "已归档"),
            """{"allowCrossLink":false,"targetTypes":[]}"""
        ),
        // ── 19 目标（v1.4.2）：原独立 `goals` 表并入模板体系 ——
        //    定义常量抽在 core 的 BuiltinGoalTemplate（迁移 MIGRATION_17_18 要建同一行模板，
        //    两处必须逐字节一致）；进度用 current/target，**递减型**（戒烟 20→0）填「起始值」即可，
        //    方向由数据决定（起始值 > 目标值 → 递减），配置层没有方向开关。
        //    ⚠️ 历史编号 19 不重排（与 §5.0 表对齐）；列表顺序上它排在 20 记录追踪之后仅因
        //    buildTemplate 调用顺序，展示排序由 sortOrder 决定。
        buildTemplate(
            BuiltinGoalTemplate.NAME, BuiltinGoalTemplate.CATEGORY, BuiltinGoalTemplate.ICON,
            BuiltinGoalTemplate.DESCRIPTION, BuiltinGoalTemplate.SORT_ORDER,
            BuiltinGoalTemplate.FIELDS_CONFIG, BuiltinGoalTemplate.AVAILABLE_LAYOUTS,
            BuiltinGoalTemplate.STATUS_FLOW, BuiltinGoalTemplate.LINK_CONFIG
        ),
    )

    private suspend fun seedTemplates() {
        lifeTemplateSeeds.forEach { templateRepo.insertTemplate(localizedSeed(it)) }
    }

    @Suppress("LongParameterList")
    private fun buildTemplate(name: String, category: String, icon: String, description: String, sortOrder: Int, fieldsConfig: String, availableLayouts: String, statusFlowConfig: String, linkConfig: String, isHidden: Boolean = false, isSpecial: Boolean = false, reminderConfig: ReminderSpec? = null, repeatYearly: Boolean = false) = LifeTemplate(
        name = name, category = category, icon = icon, color = lifeTemplateIdentityHex(icon) ?: "#8A8580", description = description,
        fieldsConfig = fieldsConfig, layoutType = "card", availableLayouts = availableLayouts,
        statusFlowConfig = statusFlowConfig, linkConfig = linkConfig, isBuiltin = true,
        isHidden = isHidden, isSpecial = isSpecial, sortOrder = sortOrder,
        // 内置模板的语义身份与种子 icon 一致（种子是唯一权威，见 §4.1 的身份色/isSpecial 同步）。
        // 显式存 GENERIC 而非 null：null 只用于 v12 之前的存量行（按 icon 兜底）。
        kind = kindFromIcon(icon).name,
        reminderConfig = reminderConfig?.toJson(),
        repeatYearly = repeatYearly
    )
}
