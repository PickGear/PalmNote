package com.palmnote.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.palmnote.data.db.entity.FieldValue
import kotlinx.coroutines.flow.Flow

/** 分布聚合行：某选项字段每个取值的计数。 */
data class DistributionRow(val text: String, val cnt: Int)

/** 按天计数行（热力图 / 日历密度），day = 'yyyy-MM-dd'（本地时区）。 */
data class DailyCountRow(val day: String, val cnt: Int)

/** 模板 × 字段数值序列行（折线图），day = 'yyyy-MM-dd'。 */
data class SeriesRow(val day: String, val num: Double)

/** 单模板单字段的数值聚合（[FieldValueDao.numAggregateDemoAware] 直出）；无数据时 total/avg 为 null、cnt 为 0。 */
data class FieldNumAggregate(val total: Double?, val avg: Double?, val cnt: Int)

/**
 * 统计聚合 API（总纲 P4：通用聚合查询）。
 * 所有查询同时追踪 field_values 与 life_items 两张表，双写与条目变更都会触发失效。
 */
@Dao
interface FieldValueDao {

    // ---- 写入（双写路径） ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<FieldValue>)

    @Query("DELETE FROM field_values WHERE itemId = :itemId")
    suspend fun deleteByItem(itemId: Long)

    /** 演示清理用：演示期自建条目（meta 带演示标记）也走过双写，随主行一起清副本。 */
    @Query("DELETE FROM field_values WHERE itemId IN (SELECT id FROM life_items WHERE meta = :demoMeta)")
    suspend fun deleteByItemMeta(demoMeta: String)

    /**
     * 清理**孤儿统计副本**（主行已删、副本还在——示例行重播种/关闭演示的 clear 只删主行时产生）。
     * 聚合查询 INNER JOIN life_items 天然无视孤儿，但行会随每次重播种累积，清掉才干净。
     */
    @Query("DELETE FROM field_values WHERE itemId NOT IN (SELECT id FROM life_items)")
    suspend fun deleteOrphans(): Int

    /** 模板级联删除用：与 LifeItemDao.deleteItemsByTemplate 同一 meta 口径——
     *  演示期自建条目的主行会存活，它们的统计副本不能被先行删成孤儿。 */
    @Query(
        """DELETE FROM field_values WHERE itemId IN (
            SELECT id FROM life_items WHERE templateId = :templateId AND (meta IS NULL OR meta <> :demoMeta)
        )"""
    )
    suspend fun deleteByTemplate(templateId: Long, demoMeta: String = LIFE_DEMO_META)

    // ---- 数值聚合（NUMERIC 组） ----

    @Query("SELECT SUM(num) FROM field_values WHERE fieldKey = :fieldKey AND num IS NOT NULL")
    fun sumNum(fieldKey: String): Flow<Double?>

    @Query("SELECT AVG(num) FROM field_values WHERE fieldKey = :fieldKey AND num IS NOT NULL")
    fun avgNum(fieldKey: String): Flow<Double?>

    @Query("SELECT MIN(num) FROM field_values WHERE fieldKey = :fieldKey AND num IS NOT NULL")
    fun minNum(fieldKey: String): Flow<Double?>

    @Query("SELECT MAX(num) FROM field_values WHERE fieldKey = :fieldKey AND num IS NOT NULL")
    fun maxNum(fieldKey: String): Flow<Double?>

    @Query("SELECT COUNT(*) FROM field_values WHERE fieldKey = :fieldKey")
    fun countBy(fieldKey: String): Flow<Int>

    // ---- 数值聚合（demo-aware，统计页「字段统计」读方） ----

    /**
     * 单模板单字段的 SUM/AVG/COUNT 一次取齐（统计页「字段统计」区块，P4 收口）。
     * - demo 互斥与 [LifeItemDao.getDayCountsBetweenDemoAware] 同一惯用法；
     * - 排除 ARCHIVED 与 [dailyCounts] 对齐（旧聚合查询不过滤 status，是新口径统一前的历史形状，勿仿）；
     * - 聚合在 SQL 完成，不把行扫进内存（验收矩阵「统计可达」）。
     */
    @Query(
        """
        SELECT SUM(fv.num) AS total, AVG(fv.num) AS avg, COUNT(*) AS cnt
        FROM field_values fv
        INNER JOIN life_items li ON fv.itemId = li.id
        WHERE fv.fieldKey = :fieldKey
          AND li.templateId = :templateId
          AND fv.num IS NOT NULL
          AND li.status != 'ARCHIVED'
          AND ((:includeDemo = 1 AND li.meta = :demoMeta) OR (:includeDemo = 0 AND (li.meta IS NULL OR li.meta <> :demoMeta)))
        """
    )
    fun numAggregateDemoAware(
        templateId: Long,
        fieldKey: String,
        includeDemo: Boolean,
        demoMeta: String
    ): Flow<FieldNumAggregate?>

    /** 某模板某字段的按天数值序列（折线图：每日趋势 / 与上期对比）。 */
    @Query("""
        SELECT date(COALESCE(li.dueDate, li.createdAt) / 1000, 'unixepoch', 'localtime') AS day,
               fv.num AS num
        FROM field_values fv
        INNER JOIN life_items li ON fv.itemId = li.id
        WHERE li.templateId = :templateId AND fv.fieldKey = :fieldKey AND fv.num IS NOT NULL
        ORDER BY day ASC
    """)
    fun seriesByTemplateField(templateId: Long, fieldKey: String): Flow<List<SeriesRow>>

    // ---- 分布（SELECT / MULTI_SELECT / TAG） ----

    @Query("""
        SELECT fv.text AS text, COUNT(*) AS cnt
        FROM field_values fv
        WHERE fv.fieldKey = :fieldKey AND fv.text IS NOT NULL AND fv.text != ''
        GROUP BY fv.text
        ORDER BY cnt DESC
    """)
    fun distribution(fieldKey: String): Flow<List<DistributionRow>>

    /** 某模板内的分布（影响因素 / 情绪结构区）。 */
    @Query("""
        SELECT fv.text AS text, COUNT(*) AS cnt
        FROM field_values fv
        INNER JOIN life_items li ON fv.itemId = li.id
        WHERE li.templateId = :templateId AND fv.fieldKey = :fieldKey
          AND fv.text IS NOT NULL AND fv.text != ''
        GROUP BY fv.text
        ORDER BY cnt DESC
    """)
    fun distributionByTemplate(templateId: Long, fieldKey: String): Flow<List<DistributionRow>>

    // ---- 按天密度（热力图 / 日历标记） ----

    @Query("""
        SELECT date(COALESCE(dueDate, createdAt) / 1000, 'unixepoch', 'localtime') AS day,
               COUNT(*) AS cnt
        FROM life_items
        WHERE status != 'ARCHIVED'
          AND COALESCE(dueDate, createdAt) >= :startMs
          AND COALESCE(dueDate, createdAt) < :endMs
        GROUP BY day
        ORDER BY day ASC
    """)
    fun dailyCounts(startMs: Long, endMs: Long): Flow<List<DailyCountRow>>

    // ---- STREAK（跨记录聚合，§3.5 F 组归 P4 的那一个） ----

    /** 某模板的活跃日（打卡日 = 条目执行日，缺省落库日），升序去重 'yyyy-MM-dd'。 */
    @Query("""
        SELECT DISTINCT date(COALESCE(dueDate, createdAt) / 1000, 'unixepoch', 'localtime') AS d
        FROM life_items
        WHERE templateId = :templateId AND status != 'ARCHIVED'
        ORDER BY d ASC
    """)
    fun activeDays(templateId: Long): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM field_values WHERE fieldKey = :fieldKey AND num = :num")
    fun countByNum(fieldKey: String, num: Double): Flow<Int>
}
