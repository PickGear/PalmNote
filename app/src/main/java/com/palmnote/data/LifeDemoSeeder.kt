package com.palmnote.data

import android.content.Context
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.dao.LIFE_DEMO_META
import com.palmnote.data.db.dao.LifeItemDao
import com.palmnote.data.db.dao.LifeRecycleBinDao
import com.palmnote.data.db.dao.FieldValueDao
import com.palmnote.data.db.entity.LifeItem
import com.palmnote.domain.repository.LifeItemRepository
import com.palmnote.domain.repository.LifeTemplateRepository
import com.palmnote.domain.util.BuiltinGoalTemplate
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 生活页演示播种器。
 *
 * 2026-11-10 生活页功能打磨收口（统计聚合/提醒闭环就位），演示内容从此重建：
 * 覆盖**全部 17 个可建模板**（专注是系统型 `isSpecial`，不播种），让演示模式下的
 * 生活页/统计页（含「字段统计」聚合）/日历/看板都有真实形状的数据可看。
 *
 * 播种协议：
 * - **走 [LifeItemRepository.insertItem] 落库**——双写（field_values 统计副本）必须与主行
 *   同事务生成，直接写 `itemDao` 会留下「主表有行、统计表没有」的分裂快照；
 * - 行身份 = `isSeedSample = true` + `meta = [LIFE_DEMO_META]`（前者是清理判据，后者是互斥口径）；
 * - 日期全部**相对今天**锚定（`reseed` 当天重算），示例永远鲜活；
 * - 提醒型模板（倒计时/正数日/生日/纪念日/订阅/物品维护）的示例行一律 `"reminder":"false"`
 *   ——演示不该发真通知（worker 的记录级开关会跳过它们）；
 * - 文案经 [DemoTexts.localizeJson]/[DemoTexts.localizeText] 双语化，EN 安装的示例值与
 *   本地化后的模板选项严格同词（选项 chips / 心情热力都按值匹配）。
 *
 * 模板不在此列：内置模板是**应用结构**（所有用户一致，由 BuiltinTemplates 播种），
 * 不是演示数据；关闭演示不会清模板。
 */
@Singleton
class LifeDemoSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val itemDao: LifeItemDao,
    private val recycleBinDao: LifeRecycleBinDao,
    private val fieldValueDao: FieldValueDao,
    private val crossLinkDao: com.palmnote.data.db.dao.CrossLinkDao,
    private val itemRepo: LifeItemRepository,
    private val templateRepo: LifeTemplateRepository
) {

    companion object {
        /**
         * 演示内容版本号：26 = 纪念日行补 v2 字段（关系/提前量/农历，2026-11-18）。
         * 25 = 生日行补 v2 字段（关系/提前量/礼物想法，2026-11-13）。
         * 24 = 生活示例内容重建（2026-11-10）。
         */
        const val SEED_VERSION = 26
    }

    data class DemoClearResult(val removed: Int, val kept: Int)

    /** 演示模式**关闭**时的清理：示例行物理删除、孤儿统计副本清掉、清「已播种」标记。 */
    suspend fun clear() {
        itemDao.clearSeedItems()
        // clear 只删主行：示例行的统计副本（field_values）会变孤儿——聚合 INNER JOIN 虽无视
        // 孤儿，但行会随每次重播种累积；重播种/关闭演示都走这里，顺手清干净。
        fieldValueDao.deleteOrphans()
    }

    /** 一行示例：icon 定位模板，fieldsData 为原始中文（落库前经 DemoTexts 双语化）。 */
    private data class SeedRow(
        val icon: String,
        val title: String,
        val fieldsData: String,
        val status: String = "ACTIVE",
        val createdDaysAgo: Long = 0
    )

    /** 重建示例数据：清旧（含孤儿统计副本）→ 逐行走 repository 落库（双写同事务）→ 落「已播种」标记。返回播种条数。 */
    suspend fun reseed(preferences: PreferencesManager): Int {
        clear()
        val templates = templateRepo.getAllVisibleTemplates().first()
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        fun iso(days: Long): String = today.plusDays(days).toString()

        var seeded = 0
        for (row in seedRows(::iso)) {
            val templateId = templates.firstOrNull { it.icon == row.icon }?.id ?: continue
            itemRepo.insertItem(
                LifeItem(
                    templateId = templateId,
                    title = DemoTexts.localizeText(context, row.title),
                    fieldsData = DemoTexts.localizeJson(context, row.fieldsData),
                    status = row.status,
                    meta = LIFE_DEMO_META,
                    isSeedSample = true,
                    createdAt = today.minusDays(row.createdDaysAgo).atStartOfDay(zone).toInstant().toEpochMilli()
                )
            )
            seeded++
        }
        preferences.setLifeDemoSeeded(true)
        preferences.setLifeDemoSeedVersion(SEED_VERSION)
        preferences.setLifeDemoSeedDay(today.toEpochDay())
        return seeded
    }

    /** 示例内容（合成数据，锚定「今天」；JSON 键与内置模板的 fieldsConfig 逐一对齐）。 */
    private fun seedRows(iso: (Long) -> String): List<SeedRow> =
        planRows(iso) + timeRows(iso) + recordRows(iso)

    /** 计划类：存钱 / 购物 / 待办 / 旅行 / 阅读 / 学习 / 倒计时 / 正数日。 */
    private fun planRows(iso: (Long) -> String): List<SeedRow> = listOf(
        SeedRow(
            "savings", "旅行基金",
            """{"targetAmount":"20000","currentAmount":"8500","deadline":"${iso(60)}",""" +
                """"details":{"rows":[["第一季度",4000],["第二季度",4500]]},"note":"每月 15 号发工资后转入"}"""
        ),
        SeedRow(
            "shopping_cart", "换装备清单",
            """{"budget":"3000","spent":"1200","category":"日用,数码",""" +
                """"items_detail":{"rows":[["机械键盘",399,1,false],["显示器支架",189,1,true],["收纳盒",45,2,true]]}}"""
        ),
        SeedRow(
            "checklist", "给妈妈订蛋糕",
            """{"deadline":"${iso(0)}","subtasks":{"items":[{"text":"选口味","done":true},{"text":"下单","done":false}]}}"""
        ),
        SeedRow("checklist", "取快递", """{"deadline":"${iso(1)}"}"""),
        SeedRow("checklist", "交电费", """{"deadline":"${iso(-1)}"}"""),
        SeedRow("checklist", "整理相册", "{}"),
        // MAP 底图钉点无演示样例：assets/demo 全是物品照，当京都底图属造假（宁可缺一格）；
        // 真机验证用自带图走真实流程（MapSection → 设底图 → 钉点）。
        SeedRow(
            "flight", "京都红叶行",
            """{"destination":"京都","startDate":"${iso(30)}","endDate":"${iso(37)}","budget":"20000",""" +
                """"booked":"8000","companions":"林晚, 陈默",""" +
                """"itinerary":{"rows":[["D1","落地·伏见稻荷","地铁",80],["D2","岚山竹林","巴士",45],["D3","清水寺·返程","JR",120]]},""" +
                """"photos":"","route":""}"""
        ),
        SeedRow(
            "menu_book", "百年孤独",
            """{"totalPages":"360","currentPage":"128","rating":"4","tags":"魔幻现实主义,经典",""" +
                """"excerpt":"多年以后，面对行刑队……"}"""
        ),
        SeedRow(
            "menu_book", "三体",
            """{"totalPages":"302","currentPage":"302","rating":"5"}""",
            status = "COMPLETED", createdDaysAgo = 21
        ),
        SeedRow(
            "school", "Kotlin 进阶",
            """{"courseName":"Kotlin 协程与 Flow","totalLessons":"24","completedLessons":"9","duration":"45",""" +
                """"lessons":{"items":[{"text":"挂起函数","done":true},{"text":"Flow 基础","done":true},{"text":"状态流","done":true},""" +
                """{"text":"组合流","done":false},{"text":"异常处理","done":false},{"text":"实战重构","done":false}]},"rating":"4"}"""
        ),
        SeedRow("timer_off", "护照换发", """{"targetDate":"${iso(45)}","reminder":"false"}"""),
        SeedRow("trending_up", "戒烟正数日", """{"start_date":"${iso(-128)}","reminder":"false"}""")
    )

    /** 时间类：生日 / 纪念日（v2：两族行都带关系 / 提前量，展示模板能力面）。 */
    private fun timeRows(iso: (Long) -> String): List<SeedRow> = listOf(
        SeedRow(
            "cake", "妈妈生日",
            """{"date":"${iso(3)}","person":"妈妈","lunar":"false","reminder":"false",""" +
                """"relation":"家人","advanceDays":"3",""" +
                """"gifts":"{\"items\":[{\"text\":\"丝巾\",\"done\":false},{\"text\":\"按摩仪\",\"done\":true}]}"}"""
        ),
        SeedRow(
            "cake", "老周生日",
            """{"date":"${iso(90)}","person":"老周","lunar":"false","reminder":"false",""" +
                """"relation":"同事","advanceDays":"7",""" +
                """"gifts":"{\"items\":[{\"text\":\"茶具\",\"done\":false}]}"}"""
        ),
        SeedRow(
            "celebration", "领证纪念日",
            """{"date":"${iso(-1095)}","person":"小雨","photos":"","reminder":"false",""" +
                """"relation":"家人","advanceDays":"3","lunar":"false",""" +
                """"note":"每年这一天都要吃一顿好的"}"""
        )
    )

    /** 记录类：打卡 / 心情 / 日记 / 订阅 / 身体 / 物品维护 / 目标。 */
    private fun recordRows(iso: (Long) -> String): List<SeedRow> = listOf(
        SeedRow("calendar_month", "晨间打卡", "{}", createdDaysAgo = 0),
        SeedRow("calendar_month", "晨间打卡", "{}", createdDaysAgo = 1),
        SeedRow("calendar_month", "晨间打卡", "{}", createdDaysAgo = 2),
        SeedRow("calendar_month", "晨间打卡", "{}", createdDaysAgo = 3),
        SeedRow("calendar_month", "晨间打卡", "{}", createdDaysAgo = 4),
        SeedRow("mood", "心情", """{"mood":"开心","energy":"80","factors":"工作","note":"晨跑后神清气爽"}""", createdDaysAgo = 0),
        SeedRow("mood", "心情", """{"mood":"平静","energy":"60","factors":"家庭","note":"陪家人吃饭，很治愈"}""", createdDaysAgo = 1),
        SeedRow("mood", "心情", """{"mood":"疲惫","energy":"35","factors":"工作","note":"会议开到很晚"}""", createdDaysAgo = 2),
        SeedRow("mood", "心情", """{"mood":"焦虑","energy":"45","factors":"学习","note":"项目上线前夜，有点紧"}""", createdDaysAgo = 3),
        SeedRow("mood", "心情", """{"mood":"开心","energy":"75","factors":"健康","note":"周末爬山，浑身酸痛但值得"}""", createdDaysAgo = 4),
        SeedRow(
            "book", "日记",
            """{"weather":"晴","mood":"开心","content":"在阳台上读完了一章，风刚刚好。","location":"家"}""",
            createdDaysAgo = 1
        ),
        SeedRow(
            "book", "日记",
            """{"weather":"雨","mood":"平静","content":"下班路上的雨声让整座城市慢了下来。","location":"公司"}""",
            createdDaysAgo = 3
        ),
        SeedRow(
            "subscriptions", "云盘会员",
            """{"price":"30","billingCycle":"monthly","billingDay":"15","nextBilling":"${iso(9)}","url":"","reminder":"false"}"""
        ),
        SeedRow(
            "subscriptions", "视频会员",
            """{"price":"198","billingCycle":"yearly","billingDay":"6","nextBilling":"${iso(120)}","reminder":"false"}"""
        ),
        SeedRow(
            "fitness_center", "身体记录",
            """{"weight":"68.5","sleep":"7.5","height":"175","exercise":{"items":[{"text":"快走 30 分钟","done":true}]}}"""
        ),
        SeedRow("fitness_center", "身体记录", """{"weight":"68.3","sleep":"6.5","height":"175"}""", createdDaysAgo = 1),
        SeedRow("fitness_center", "身体记录", """{"weight":"68.4","sleep":"8","height":"175"}""", createdDaysAgo = 2),
        SeedRow("fitness_center", "身体记录", """{"weight":"68.2","sleep":"7","height":"175"}""", createdDaysAgo = 3),
        SeedRow("build", "净水器滤芯", """{"item":"净水器滤芯","boughtAt":"${iso(-85)}","cycle":"90","reminder":"false"}"""),
        SeedRow("build", "牙刷", """{"item":"牙刷","boughtAt":"${iso(-30)}","cycle":"30","reminder":"false"}"""),
        SeedRow("build", "空调滤网", """{"item":"空调滤网","boughtAt":"${iso(-45)}","cycle":"180","reminder":"false"}"""),
        SeedRow(
            BuiltinGoalTemplate.ICON, "今年读 12 本书",
            """{"target":"12","current":"5","initial":"0","unitText":"本","deadline":"${iso(80)}"}"""
        )
    )

    /**
     * 演示模式**关闭**时的清理：示例行物理删除、用户数据毕业、清「已播种」标记。
     *
     * 顺序不能反：先毕业（把 `meta` 置空）再删示例行。否则演示期间用户自建的记录
     * 会既留着行、又被互斥口径排除在外，用户从此再也看不到它们。
     */
    suspend fun clearAll(preferences: PreferencesManager, keepUserCreated: Boolean = true): DemoClearResult {
        // 先量数量再动数据：移除的是播种示例；用户自建的按询问结果「毕业保留」或「一并删除」。
        val removed = itemDao.countSeedItems()
        val kept = itemDao.countDemoCreatedItems(LIFE_DEMO_META)
        if (keepUserCreated) {
            itemDao.graduateDemoCreatedItems(LIFE_DEMO_META)
            clear()
        } else {
            // 演示期自建条目走过双写、有统计副本：先删副本再删主行（副本反查依赖条目行）
            fieldValueDao.deleteByItemMeta(LIFE_DEMO_META)
            itemDao.deleteAllByDemoMeta(LIFE_DEMO_META)
            // 条目一并硬删后修剪悬挂链接（演示条目可能关联过账单/物品）
            crossLinkDao.pruneDangling()
        }
        // 回收站里随原行进站的示例行一并清掉（备份是整库拷贝，留在站里同样不干净）
        recycleBinDao.clearDemoRows(LIFE_DEMO_META)
        // 示例图一并清掉（只删 demo_ 前缀，用户图片不受影响）
        DemoImageStore.clear(context)
        preferences.setLifeDemoSeeded(false)
        // 播种日期一并归零：关闭演示 = 干净状态，再开启时按「从未播种」重锚到当天。
        preferences.setLifeDemoSeedDay(0L)
        return DemoClearResult(removed = removed, kept = kept)
    }

    /** 演示期用户自建、需要决定归宿的条数（0 = 不必询问）。 */
    suspend fun countDemoCreated(preferences: PreferencesManager): Int {
        if (!preferences.demoMode.first()) return 0
        return itemDao.countDemoCreatedItems(LIFE_DEMO_META)
    }

    /**
     * **保证演示状态是最新的**：演示模式开启且版本落后 / **播种不是今天**时重播一次。
     * 调用方三处：应用启动 / 生活页 VM / 设置开关。
     *
     * 为什么要按日期重播：示例行的日期全部锚在**播种当天**（`iso(0)` = 播种日、打卡
     * `createdDaysAgo=0` = 播种日）。只按版本号判断的话，第二天打开首页「今天」就没有
     * 任何示例行 —— 三分类入口全是 0、今日安排空，用户会当成数据丢了或统计坏了。
     * 重播只删 `isSeedSample` 行，演示期自建的条目不受影响。
     */
    suspend fun ensureSeeded(preferences: PreferencesManager): Int {
        if (!preferences.demoMode.first()) return 0
        val today = LocalDate.now().toEpochDay()
        val upToDate = preferences.lifeDemoSeeded.first() &&
            preferences.lifeDemoSeedVersion.first() >= SEED_VERSION &&
            preferences.lifeDemoSeedDay.first() == today
        if (upToDate) return 0
        return reseed(preferences)
    }
}
