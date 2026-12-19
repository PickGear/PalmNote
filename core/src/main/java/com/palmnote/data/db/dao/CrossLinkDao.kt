package com.palmnote.data.db.dao

import androidx.room.*
import com.palmnote.data.db.entity.CrossLink
import com.palmnote.domain.model.EntityType
import com.palmnote.domain.model.LinkType
import kotlinx.coroutines.flow.Flow

@Dao
interface CrossLinkDao {
    @Query("SELECT * FROM cross_links WHERE sourceType = :sourceType AND sourceId = :sourceId ORDER BY createdAt DESC")
    fun getLinksBySource(sourceType: EntityType, sourceId: Long): Flow<List<CrossLink>>

    @Query("SELECT * FROM cross_links WHERE targetType = :targetType AND targetId = :targetId ORDER BY createdAt DESC")
    fun getLinksByTarget(targetType: EntityType, targetId: Long): Flow<List<CrossLink>>

    @Query("SELECT * FROM cross_links WHERE sourceType = :sourceType AND sourceId = :sourceId AND linkType = :linkType")
    suspend fun getLink(sourceType: EntityType, sourceId: Long, linkType: LinkType): CrossLink?

    @Query("SELECT * FROM cross_links WHERE sourceType = :sourceType AND sourceId = :sourceId AND targetType = :targetType AND targetId = :targetId AND linkType = :linkType")
    suspend fun getExactLink(sourceType: EntityType, sourceId: Long, targetType: EntityType, targetId: Long, linkType: LinkType): CrossLink?

    @Query("SELECT EXISTS(SELECT 1 FROM cross_links WHERE sourceType = :sourceType AND sourceId = :sourceId AND targetType = :targetType AND targetId = :targetId AND linkType = :linkType)")
    suspend fun linkExists(sourceType: EntityType, sourceId: Long, targetType: EntityType, targetId: Long, linkType: LinkType): Boolean

    @Query("SELECT * FROM cross_links WHERE linkType = :linkType AND ((sourceType = :typeA AND sourceId = :idA) OR (targetType = :typeA AND targetId = :idA))")
    suspend fun getLinksByEntityAndType(typeA: EntityType, idA: Long, linkType: LinkType): List<CrossLink>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLink(link: CrossLink): Long

    @Delete
    suspend fun deleteLink(link: CrossLink)

    @Query("DELETE FROM cross_links WHERE id = :id")
    suspend fun deleteLinkById(id: Long)

    @Query("DELETE FROM cross_links WHERE sourceType = :sourceType AND sourceId = :sourceId")
    suspend fun deleteLinksBySource(sourceType: EntityType, sourceId: Long)

    /**
     * 修剪**悬挂链接**：任一端（source/target）对应的 ITEM/BILL/ASSET 主行已不存在时整条删除。
     *
     * 必须在每个「永久删除」点之后调用（回收站彻底删 / 模板级联删 / 演示一并删 / 清数据模块）。
     * 软删（进回收站）**不调用**——主行暂离但可恢复，链接保留才能恢复后继续生效；
     * 展示层负责对暂离目标做「已删除」守卫。其余 EntityType（NOTE 等）无主表可查，不在修剪范围。
     */
    @Query(
        """
        DELETE FROM cross_links WHERE
            (sourceType = 'ITEM' AND sourceId NOT IN (SELECT id FROM life_items)) OR
            (targetType = 'ITEM' AND targetId NOT IN (SELECT id FROM life_items)) OR
            (sourceType = 'BILL' AND sourceId NOT IN (SELECT id FROM bills)) OR
            (targetType = 'BILL' AND targetId NOT IN (SELECT id FROM bills)) OR
            (sourceType = 'ASSET' AND sourceId NOT IN (SELECT id FROM assets)) OR
            (targetType = 'ASSET' AND targetId NOT IN (SELECT id FROM assets))
        """
    )
    suspend fun pruneDangling(): Int

    @Query("DELETE FROM cross_links")
    suspend fun deleteAll()
}
