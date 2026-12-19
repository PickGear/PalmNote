package com.palmnote.data

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.dao.LIFE_DEMO_META
import com.palmnote.data.db.entity.LifeItem
import com.palmnote.data.event.EventBusImpl
import com.palmnote.data.repository.LifeItemRepositoryImpl
import com.palmnote.data.repository.LifeTemplateRepositoryImpl
import com.palmnote.domain.util.BuiltinGoalTemplate
import com.palmnote.domain.util.BuiltinTemplates
import com.palmnote.domain.util.DateUtils
import com.palmnote.ui.life.scheduledOn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 生活演示播种的**端到端**核对：真实 LifeDataSeeder（19 内置模板）+ 真实双写仓库 +
 * 真实 LifeDemoSeeder，跑在 in-memory Room 上。
 *
 * 三层守卫（demo-mode-sandbox 惯例）：
 * - **覆盖率**：reseed 后每个可建模板（17 个，专注 isSpecial 除外）都有示例行；
 * - **不变量**：全部行 `meta = LIFE_DEMO_META` 且 `isSeedSample = 1`；提醒型模板的
 *   示例行 `reminder=false`（演示不发真通知）；重复播种幂等、孤儿统计副本不累积；
 * - **聚合**：双写生效——演示口径下「字段统计」能从示例行聚合出数值。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class LifeDemoSeedEndToEndTest {

    private lateinit var db: AppDatabase
    private lateinit var seeder: LifeDemoSeeder
    private lateinit var dataSeeder: LifeDataSeeder
    private lateinit var preferences: PreferencesManager
    private lateinit var itemRepo: LifeItemRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val templateRepo = LifeTemplateRepositoryImpl(
            db.lifeTemplateDao(), db.lifeItemDao(), db.fieldValueDao(), db.lifeRecycleBinDao(), db, context
        )
        itemRepo = LifeItemRepositoryImpl(
            db.lifeItemDao(), db.fieldValueDao(), db, templateRepo,
            PreferencesManager(context, CoroutineScope(Dispatchers.IO)), EventBusImpl(),
            db.lifeRecycleBinDao(), context
        )
        seeder = LifeDemoSeeder(
            context, db.lifeItemDao(), db.lifeRecycleBinDao(), db.fieldValueDao(), db.crossLinkDao(),
            itemRepo, templateRepo
        )
        dataSeeder = LifeDataSeeder(context, templateRepo, db)
        preferences = PreferencesManager(context, CoroutineScope(Dispatchers.IO))
    }

    @After
    fun tearDown() {
        db.close()
    }

    /** 可建模板 icons（专注 isSpecial 不播种）。 */
    private val buildableIcons = setOf(
        "savings", "shopping_cart", "checklist", "flight", "menu_book", "school",
        "timer_off", "trending_up", "cake", "celebration", "calendar_month", "mood",
        "book", "subscriptions", "fitness_center", "build", BuiltinGoalTemplate.ICON
    )

    /** 演示开启口径（PreferencesManager 默认演示开）下按 icon 收示例行。 */
    private suspend fun seedRowsByIcon(): Map<String, List<LifeItem>> {
        val templates = db.lifeTemplateDao().getAllTemplates().first()
        return buildMap {
            templates.forEach { tpl ->
                val rows = itemRepo.getActiveItemsByTemplate(tpl.id, 200).first()
                if (rows.isNotEmpty()) put(tpl.icon, rows)
            }
        }
    }

    @Test
    fun `播种覆盖全部可建模板，行身份完整`() = runBlocking {
        dataSeeder.seedIfEmpty()
        val seeded = seeder.reseed(preferences)
        assertTrue(seeded >= 30)

        val byIcon = seedRowsByIcon()
        assertEquals(buildableIcons, byIcon.keys)
        byIcon.values.flatten().forEach { row ->
            assertEquals(LIFE_DEMO_META, row.meta)
            assertTrue(row.isSeedSample)
        }
    }

    @Test
    fun `双写生效，演示口径可聚合体重`() = runBlocking {
        dataSeeder.seedIfEmpty()
        seeder.reseed(preferences)
        val body = db.lifeTemplateDao().getAllTemplates().first().first { it.icon == "fitness_center" }

        val demo = db.fieldValueDao()
            .numAggregateDemoAware(body.id, "weight", includeDemo = true, demoMeta = LIFE_DEMO_META)
            .first()
        assertEquals(4, demo?.cnt)
        assertEquals(273.4, demo?.total!!, 0.01)

        val user = db.fieldValueDao()
            .numAggregateDemoAware(body.id, "weight", includeDemo = false, demoMeta = LIFE_DEMO_META)
            .first()
        assertEquals(0, user?.cnt)
    }

    @Test
    fun `重复播种幂等，孤儿统计副本不累积`() = runBlocking {
        dataSeeder.seedIfEmpty()
        val first = seeder.reseed(preferences)
        seeder.reseed(preferences)
        assertEquals(first, db.lifeItemDao().countSeedItems())

        // 若旧示例行的统计副本没清，weight 的副本数会是 8 而不是 4
        val body = db.lifeTemplateDao().getAllTemplates().first().first { it.icon == "fitness_center" }
        assertEquals(4, db.fieldValueDao().countBy("weight").first())
        assertNotEquals(0, first)
    }

    @Test
    fun `提醒型示例行一律关闭提醒，不发真通知`() = runBlocking {
        dataSeeder.seedIfEmpty()
        seeder.reseed(preferences)
        val byIcon = seedRowsByIcon()
        listOf("timer_off", "trending_up", "cake", "celebration", "subscriptions", "build").forEach { icon ->
            byIcon.getValue(icon).forEach { row ->
                assertTrue("$icon 示例行应关闭提醒: ${row.fieldsData}", row.fieldsData.contains("\"reminder\":\"false\""))
            }
        }
    }

    @Test
    fun `ensureSeeded 版本协议`() = runBlocking {
        dataSeeder.seedIfEmpty()
        seeder.reseed(preferences)
        assertEquals(0, seeder.ensureSeeded(preferences))

        // 标记被清（如 clearAllTables 后）→ ensureSeeded 自动重建
        preferences.setLifeDemoSeeded(false)
        val reseeded = seeder.ensureSeeded(preferences)
        assertTrue(reseeded >= 30)
        assertEquals(0, db.lifeItemDao().countSeedItems() - reseeded)
    }

    @Test
    fun `生日模板 v2 字段已随种子就位`() = runBlocking {
        dataSeeder.seedIfEmpty()
        val birthday = db.lifeTemplateDao().getAllTemplates().first().first { it.icon == "cake" }
        // v2 新增：关系 / 每条独立提前提醒 / 礼物想法 / lunar 更名「按农历重复」。
        // label 断言用语言无关的 key（Robolectric 默认 EN locale，种子按设计存英文标签）
        listOf("relation", "advanceDays", "gifts", "lunar").forEach { key ->
            assertTrue("生日模板缺 $key", birthday.fieldsConfig.contains("\"key\":\"$key\""))
        }
        assertTrue(
            "农历应更名",
            birthday.fieldsConfig.contains("按农历重复") || birthday.fieldsConfig.contains("Lunar repeat")
        )
    }

    /**
     * 示例数据必须**锚定播种当天**：播种后「今日看板」不能为空，三分类计数不能是 0。
     *
     * 2026-12-14 用户截图反馈「计划 / 时间 / 记录 怎么都是 0」——根因就是示例行日期
     * 锚在播种当天、隔天不重播，于是「今天」一条都没有。这条测试守住播种侧的不变量，
     * 跨天重锚由下一条守住。
     */
    @Test
    fun `播后今日看板非空且三分类计数不为零`() = runBlocking {
        dataSeeder.seedIfEmpty()
        seeder.reseed(preferences)
        val today = LocalDate.now()
        val rows = db.lifeItemDao().getBoardItemsDemoAware(true, LIFE_DEMO_META).first()

        val scheduled = rows.scheduledOn(today, today)
        assertTrue(
            "示例行必须锚定播种当天，今日看板不能为空（实际 ${scheduled.size} 条）",
            scheduled.isNotEmpty()
        )
        listOf(
            BuiltinTemplates.PLAN_CATEGORY,
            BuiltinTemplates.TIME_CATEGORY,
            BuiltinTemplates.RECORD_CATEGORY
        ).forEach { cat ->
            assertTrue("分类「$cat」的示例计数不应为 0", rows.count { it.category == cat } > 0)
        }
    }

    /** 跨天后 ensureSeeded 必须按**日期**重锚（不只是版本号），否则第二天首页全空。 */
    @Test
    fun `跨天后自动重锚示例数据`() = runBlocking {
        dataSeeder.seedIfEmpty()
        seeder.reseed(preferences)
        assertEquals("同一天不应重播", 0, seeder.ensureSeeded(preferences))

        // 模拟「昨天播的」：只把播种日期改成昨天，版本号不动。
        preferences.setLifeDemoSeedDay(LocalDate.now().minusDays(1).toEpochDay())
        val reseeded = seeder.ensureSeeded(preferences)
        assertTrue("跨天应重播（实际 $reseeded）", reseeded > 0)
        assertEquals(LocalDate.now().toEpochDay(), preferences.lifeDemoSeedDay.first())
    }

    /**
     * 物品维护（周期维护）：`dueDate` 必须是「更换日期 + 周期」，不能是更换日期本身 ——
     * 否则条目一买回来就进逾期区（2026-12-14 修的缺陷）。
     */
    @Test
    fun `物品维护示例行的到期日按周期算`() = runBlocking {
        dataSeeder.seedIfEmpty()
        seeder.reseed(preferences)
        val rows = db.lifeItemDao().getBoardItemsDemoAware(true, LIFE_DEMO_META).first()
        val upkeep = rows.filter { it.icon == "build" }
        assertTrue("应播到物品维护示例行", upkeep.isNotEmpty())
        val zone = java.time.ZoneId.systemDefault()
        upkeep.forEach { row ->
            val obj = Json.parseToJsonElement(row.fieldsData).jsonObject
            val bought = DateUtils.parseDateValueOrNull((obj["boughtAt"] as? JsonPrimitive)?.contentOrNull)
            val cycle = (obj["cycle"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
            assertTrue("缺 boughtAt / cycle：${row.fieldsData}", bought != null && cycle != null && cycle > 0)
            val expected = DateUtils.millisToLocalDate(bought!!).plusDays(cycle!!)
                .atStartOfDay(zone).toInstant().toEpochMilli()
            assertEquals("${row.title} 的 dueDate 应为更换日 + 周期", expected, row.dueDate)
            assertNotEquals("dueDate 不能等于更换日", bought, row.dueDate)
        }
    }

    @Test
    fun `关闭演示清理示例行`() = runBlocking {
        dataSeeder.seedIfEmpty()
        seeder.reseed(preferences)
        seeder.clear()
        assertEquals(0, db.lifeItemDao().countSeedItems())
    }
}
