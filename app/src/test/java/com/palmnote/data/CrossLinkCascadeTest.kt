package com.palmnote.data

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.entity.Asset
import com.palmnote.data.db.entity.Bill
import com.palmnote.data.db.entity.CrossLink
import com.palmnote.data.db.entity.LifeItem
import com.palmnote.domain.model.BillType
import com.palmnote.domain.model.EntityType
import com.palmnote.domain.model.LinkType
import com.palmnote.domain.repository.CrossLinkRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 跨模块链接的**删除级联**口径（audit-1110 实锤：删除路径此前零清理，链接全部悬挂）：
 * - **软删（进回收站）不清理**——主行暂离可恢复，链接保留才能恢复后继续生效；
 * - **彻底删（hardDelete）必清理**——指向/来自已删对象的链接整条修剪；
 * - 生活记录互链（ITEM↔ITEM）不受账单/物品删除波及。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class CrossLinkCascadeTest {

    private lateinit var db: AppDatabase
    private lateinit var crossLinkRepo: CrossLinkRepository
    private lateinit var billRepo: com.palmnote.data.repository.BillRepositoryImpl
    private lateinit var assetRepo: com.palmnote.data.repository.AssetRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        crossLinkRepo = com.palmnote.data.repository.CrossLinkRepositoryImpl(db.crossLinkDao())
        billRepo = com.palmnote.data.repository.BillRepositoryImpl(
            db.billDao(), db.walletDao(), db.billRecycleBinDao(), db,
            db.accountBookDao(), PreferencesManager(context, CoroutineScope(Dispatchers.IO))
        )
        assetRepo = com.palmnote.data.repository.AssetRepositoryImpl(
            db.assetDao(), db.assetRecycleBinDao(), db,
            com.palmnote.data.event.EventBusImpl(),
            PreferencesManager(context, CoroutineScope(Dispatchers.IO))
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun link(sourceType: EntityType, sourceId: Long, targetType: EntityType, targetId: Long) {
        crossLinkRepo.createLink(
            CrossLink(
                sourceType = sourceType, sourceId = sourceId,
                targetType = targetType, targetId = targetId,
                linkType = LinkType.RELATED_TO
            )
        )
    }

    private fun expenseBill(amount: Long) = Bill(
        amount = amount, type = BillType.EXPENSE, category = "数码",
        date = System.currentTimeMillis(),
        yearMonth = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"))
    )

    @Test
    fun `软删账单不清理链接，彻底删后修剪`() = runBlocking {
        val itemId = db.lifeItemDao().insertItem(LifeItem(templateId = 1, title = "购物计划"))
        val billId = db.billDao().insertBill(expenseBill(39900))
        link(EntityType.ITEM, itemId, EntityType.BILL, billId)
        assertEquals(1, crossLinkRepo.getLinksBySource(EntityType.ITEM, itemId).first().size)

        // 软删（进回收站）：主行暂离可恢复，链接保留
        billRepo.deleteBill(billId)
        assertEquals(1, crossLinkRepo.getLinksBySource(EntityType.ITEM, itemId).first().size)

        // 彻底删：修剪悬挂
        val binId = db.billRecycleBinDao().getAll().first().first().id
        billRepo.hardDeleteBill(binId)
        assertEquals(0, crossLinkRepo.getLinksBySource(EntityType.ITEM, itemId).first().size)
    }

    @Test
    fun `彻底删物品后修剪悬挂，生活互链不受波及`() = runBlocking {
        val itemId = db.lifeItemDao().insertItem(LifeItem(templateId = 1, title = "物品维护"))
        val otherItemId = db.lifeItemDao().insertItem(LifeItem(templateId = 1, title = "相关记录"))
        val assetId = db.assetDao().insertAsset(Asset(name = "咖啡机", category = "数码"))
        link(EntityType.ITEM, itemId, EntityType.ASSET, assetId)
        link(EntityType.ITEM, itemId, EntityType.ITEM, otherItemId)
        assertEquals(2, crossLinkRepo.getLinksBySource(EntityType.ITEM, itemId).first().size)

        assetRepo.deleteAsset(assetId)
        assertEquals(2, crossLinkRepo.getLinksBySource(EntityType.ITEM, itemId).first().size) // 软删保留

        val binId = db.assetRecycleBinDao().getAll().first().first().id
        assetRepo.hardDeleteAsset(binId)
        // ASSET 链接被修剪；ITEM↔ITEM 互链完好
        val remaining = db.crossLinkDao().getLinksBySource(EntityType.ITEM, itemId).first()
        assertEquals(1, remaining.size)
        assertEquals(EntityType.ITEM, remaining[0].targetType)
    }
}
