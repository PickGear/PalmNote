package com.palmnote.domain.repository

import com.palmnote.data.db.dao.CategoryCount
import com.palmnote.domain.model.AssetStatus
import com.palmnote.data.db.entity.Asset
import kotlinx.coroutines.flow.Flow

interface AssetRepository {
    fun getAllAssets(): Flow<List<Asset>>
    suspend fun getAssetById(id: Long): Asset?
    fun getAssetByIdFlow(id: Long): Flow<Asset?>
    fun getAssetsByCategory(category: String): Flow<List<Asset>>
    fun getAssetsByStatus(status: String): Flow<List<Asset>>
    fun getAssetsByAcquisitionType(type: String): Flow<List<Asset>>
    fun searchAssets(query: String): Flow<List<Asset>>
    fun getTotalAssetCount(): Flow<Int>
    fun getAssetCountByStatus(status: AssetStatus): Flow<Int>
    fun getTotalAssetValue(): Flow<Long?>
    fun getHeldAssetValue(): Flow<Long?>
    fun getTotalSoldValue(): Flow<Long?>
    fun getCategoryDistribution(): Flow<List<CategoryCount>>
    fun getAssetsWithValidWarranty(): Flow<List<Asset>>
    fun getAssetsWithExpiredWarranty(): Flow<List<Asset>>
    fun getHeldAssetsWithExpiry(): Flow<List<Asset>>
    fun getAllAssetsSortedByStatus(): Flow<List<Asset>>
    suspend fun insertAsset(asset: Asset): Long
    suspend fun updateAsset(asset: Asset)
    suspend fun deleteAsset(id: Long)
    suspend fun setUseCount(assetId: Long, count: Int)
    suspend fun awayAsset(id: Long, tags: String, reason: String)
    /** [date] = 清出日期（UTC 零点毫秒），可过去可未来（如约定交货日）；null 时用当前时间。 */
    suspend fun retireAsset(id: Long, reason: String, date: Long? = null)
    suspend fun markAssetLost(id: Long, reason: String, date: Long? = null)
    suspend fun sellAsset(id: Long, soldPrice: Long, soldChannel: String, soldToWhom: String, date: Long? = null)
    suspend fun reactivateAsset(id: Long)
    suspend fun completeMaintenance(id: Long, date: Long, nextDate: Long?, notes: String)
    suspend fun linkBill(id: Long, billId: Long)
    suspend fun search(query: String): List<Asset>
    suspend fun updateCategoryNameInAssets(oldName: String, newName: String)
    suspend fun countByCategory(category: String): Int

    /** 删除某分类下全部物品，逐条进回收站（事务内先查后删），可恢复。 */
    suspend fun deleteByCategory(category: String)
    suspend fun restoreAsset(id: Long)
    suspend fun hardDeleteAsset(id: Long)
}
