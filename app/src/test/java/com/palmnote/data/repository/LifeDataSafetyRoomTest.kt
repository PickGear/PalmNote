package com.palmnote.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.dao.LIFE_DEMO_META
import com.palmnote.data.db.entity.LifeItem
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.event.EventBusImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 生活页写路径安全验收：真实 [LifeItemRepositoryImpl] / [LifeTemplateRepositoryImpl]
 * 跑在 in-memory Room 上。
 *
 * 钉住的都是「主表与统计副本（field_values）不许分叉」的口径：
 * - 插入即双写（后续 VM 收口依赖这个前提）；
 * - 删模板级联必须同事务清掉统计副本与站内快照，不留孤儿行；
 * - 级联删除按既有口径放过示例条目（示例行本就没有统计副本）；
 * - 条目删除走回收站（快照入站 → 恢复重建副本 / 彻底删除），子任务整组进出。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class LifeDataSafetyRoomTest {

    private lateinit var db: AppDatabase
    private lateinit var itemRepo: LifeItemRepositoryImpl
    private lateinit var templateRepo: LifeTemplateRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        templateRepo = LifeTemplateRepositoryImpl(
            db.lifeTemplateDao(), db.lifeItemDao(), db.fieldValueDao(), db.lifeRecycleBinDao(), db, context
        )
        itemRepo = LifeItemRepositoryImpl(
            db.lifeItemDao(), db.fieldValueDao(), db, templateRepo,
            PreferencesManager(context, CoroutineScope(Dispatchers.IO)), EventBusImpl(),
            db.lifeRecycleBinDao(), context
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun template(config: String) = LifeTemplate(
        name = "测试模板",
        category = "record",
        icon = "fitness_center",
        color = "#0891B2",
        fieldsConfig = config,
        layoutType = "card",
        availableLayouts = """["card","list"]""",
        statusFlowConfig = "{}",
        linkConfig = "{}"
    )

    // ── 双写前提 ──

    @Test
    fun `insertItem writes the statistics copy in the same transaction`() = runBlocking {
        val templateId = templateRepo.insertTemplate(
            template("""[{"key":"duration","label":"时长","type":"DURATION"}]""")
        )
        itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "专注", fieldsData = """{"duration":1500}""")
        )
        assertEquals(1, db.fieldValueDao().countBy("duration").first())
    }

    // ── 删模板级联（S1）──

    @Test
    fun `deleteTemplateCascade removes the statistics copy with the items`() = runBlocking {
        val templateId = templateRepo.insertTemplate(
            template("""[{"key":"amount","label":"金额","type":"NUMBER"}]""")
        )
        itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "记录", fieldsData = """{"amount":42}""")
        )
        assertEquals(1, db.fieldValueDao().countBy("amount").first())

        templateRepo.deleteTemplateCascade(templateId)

        assertEquals(0, db.fieldValueDao().countBy("amount").first())
        assertTrue(
            db.lifeItemDao().getAllItemsIncludingHidden().first().none { it.templateId == templateId }
        )
        assertNull(db.lifeTemplateDao().getTemplateById(templateId))
    }

    @Test
    fun `deleteTemplateCascade keeps demo items and their (empty) copy untouched`() = runBlocking {
        val templateId = templateRepo.insertTemplate(
            template("""[{"key":"amount","label":"金额","type":"NUMBER"}]""")
        )
        // 示例行按既有口径由播种器直插、不写统计副本；级联删除不能误伤它。
        db.lifeItemDao().insertItem(
            LifeItem(
                templateId = templateId, title = "示例", fieldsData = """{"amount":1}""",
                meta = LIFE_DEMO_META, isSeedSample = true
            )
        )
        itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "真实", fieldsData = """{"amount":42}""")
        )

        templateRepo.deleteTemplateCascade(templateId)

        val remaining = db.lifeItemDao().getAllItemsIncludingHidden().first()
            .filter { it.templateId == templateId }
        assertEquals(1, remaining.size)
        assertEquals(LIFE_DEMO_META, remaining.single().meta)
        // 被删的是真实条目的副本；示例行本来就没有副本。
        assertEquals(0, db.fieldValueDao().countBy("amount").first())
        assertNull(db.lifeTemplateDao().getTemplateById(templateId))
    }

    // ── 回收站往返（S3）──

    private val numberConfig = """[{"key":"amount","label":"金额","type":"NUMBER"}]"""

    @Test
    fun `delete snapshots to recycle bin and restore rebuilds the statistics copy`() = runBlocking {
        val templateId = templateRepo.insertTemplate(template(numberConfig))
        val itemId = itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "记录", fieldsData = """{"amount":42}""")
        )

        itemRepo.delete(itemId)

        assertTrue(db.lifeItemDao().getAllItemsIncludingHidden().first().isEmpty())
        assertEquals(0, db.fieldValueDao().countBy("amount").first())
        val binRows = db.lifeRecycleBinDao().getTopLevel().first()
        assertEquals(1, binRows.size)
        assertEquals(itemId, binRows.single().originalId)

        itemRepo.restoreRecycled(binRows.single().id)

        val restored = db.lifeItemDao().getAllItemsIncludingHidden().first().single()
        assertEquals(itemId, restored.id)
        assertEquals("""{"amount":42}""", restored.fieldsData)
        assertEquals("恢复时按快照 fieldsData 重建统计副本", 1, db.fieldValueDao().countBy("amount").first())
        assertEquals(0, db.lifeRecycleBinDao().getTopLevel().first().size)
    }

    @Test
    fun `delete of a parent takes its subtasks to the bin and back as a group`() = runBlocking {
        val templateId = templateRepo.insertTemplate(template(numberConfig))
        val parentId = itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "父", fieldsData = "{}")
        )
        val childId = itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "子", fieldsData = "{}", parentId = parentId)
        )

        itemRepo.delete(parentId)

        val bin = db.lifeRecycleBinDao()
        assertEquals(1, bin.getTopLevel().first().size)
        val parentBinRow = bin.getTopLevel().first().single()
        assertEquals(1, bin.getChildrenOf(parentId, parentBinRow.deletedAt).size)
        assertTrue(db.lifeItemDao().getAllItemsIncludingHidden().first().none { it.id == childId })

        itemRepo.restoreRecycled(bin.getTopLevel().first().single().id)

        val items = db.lifeItemDao().getAllItemsIncludingHidden().first().map { it.id }
        assertEquals(listOf(parentId, childId), items.sorted())
        assertEquals(0, bin.getTopLevel().first().size)
    }

    @Test
    fun `hardDeleteRecycled removes the group without bringing rows back`() = runBlocking {
        val templateId = templateRepo.insertTemplate(template(numberConfig))
        val itemId = itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "记录", fieldsData = "{}")
        )
        itemRepo.delete(itemId)
        val binId = db.lifeRecycleBinDao().getTopLevel().first().single().id

        itemRepo.hardDeleteRecycled(binId)

        assertEquals(0, db.lifeRecycleBinDao().getTopLevel().first().size)
        assertTrue(db.lifeItemDao().getAllItemsIncludingHidden().first().isEmpty())
    }

    @Test
    fun `hardDeleteRecycled reclaims images of the whole group including subtasks`() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val imageDir = File(context.filesDir, "images").apply { mkdirs() }
        val parentImage = File(imageDir, "parent.jpg").apply { writeText("x") }
        val childImage = File(imageDir, "child.jpg").apply { writeText("x") }

        val templateId = templateRepo.insertTemplate(template(numberConfig))
        val parentId = itemRepo.insertItem(
            LifeItem(
                templateId = templateId,
                title = "父",
                fieldsData = """{"p":"${parentImage.absolutePath}"}"""
            )
        )
        itemRepo.insertItem(
            LifeItem(
                templateId = templateId,
                title = "子",
                parentId = parentId,
                fieldsData = """{"p":"${childImage.absolutePath}"}"""
            )
        )

        // 删父记录：父 + 子一起进回收站（同一批次）
        itemRepo.delete(parentId)
        val binId = db.lifeRecycleBinDao().getTopLevel().first().single().id
        itemRepo.hardDeleteRecycled(binId)

        // 整组都不可恢复了——两张图片都必须回收，只删父的会留下子任务图片永久滞留
        assertFalse("父记录的图片应被回收", parentImage.exists())
        assertFalse("子记录的图片也必须被回收（整组删除）", childImage.exists())
        assertEquals(0, db.lifeRecycleBinDao().getTopLevel().first().size)
    }

    @Test
    fun `deleteTemplateCascade also purges stale bin rows of that template`() = runBlocking {
        val templateId = templateRepo.insertTemplate(template(numberConfig))
        val itemId = itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "记录", fieldsData = "{}")
        )
        itemRepo.delete(itemId)
        assertEquals(1, db.lifeRecycleBinDao().getTopLevel().first().size)

        // 模板删除后快照永远恢复不回来，留在站里只会误导
        templateRepo.deleteTemplateCascade(templateId)

        assertEquals(0, db.lifeRecycleBinDao().getTopLevel().first().size)
        assertNull(db.lifeTemplateDao().getTemplateById(templateId))
    }

    @Test
    fun `restore skips rows whose id collides with a live row`() = runBlocking {
        val templateId = templateRepo.insertTemplate(template(numberConfig))
        val itemId = itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "旧记录", fieldsData = """{"amount":1}""")
        )
        itemRepo.delete(itemId)

        // 模拟 CSV 导入带同一显式 id 的另一条记录（活行）
        db.lifeItemDao().insertItem(
            LifeItem(id = itemId, templateId = templateId, title = "导入的新行", fieldsData = """{"amount":99}""")
        )

        val binId = db.lifeRecycleBinDao().getTopLevel().first().single().id
        itemRepo.restoreRecycled(binId)

        // 活行不被快照覆盖，快照留在站内
        val live = db.lifeItemDao().getAllItemsIncludingHidden().first().single()
        assertEquals("导入的新行", live.title)
        assertEquals("""{"amount":99}""", live.fieldsData)
        assertEquals(1, db.lifeRecycleBinDao().getTopLevel().first().size)
    }

    @Test
    fun `separately deleted child keeps its own bin entry across the parent's group operations`() = runBlocking {
        val templateId = templateRepo.insertTemplate(template(numberConfig))
        val parentId = itemRepo.insertItem(LifeItem(templateId = templateId, title = "父", fieldsData = "{}"))
        val childId = itemRepo.insertItem(
            LifeItem(templateId = templateId, title = "子", fieldsData = "{}", parentId = parentId)
        )

        // 先单独删子任务（自己的批次），再删父（新批次）
        itemRepo.delete(childId)
        itemRepo.delete(parentId)

        val bin = db.lifeRecycleBinDao()
        // 两次删除各自成顶层组：子任务不因父条目后来也被删而并进父的组
        val topLevel = bin.getTopLevel().first().map { it.originalId }.toSet()
        assertEquals(setOf(parentId, childId), topLevel)

        // 恢复父组：只带回父（同批次没有子任务），单独删掉的子任务保持删除状态
        itemRepo.restoreRecycled(bin.getTopLevel().first().single { it.originalId == parentId }.id)
        val liveIds = db.lifeItemDao().getAllItemsIncludingHidden().first().map { it.id }
        assertTrue(parentId in liveIds)
        assertTrue(childId !in liveIds)
        assertTrue(bin.getTopLevel().first().any { it.originalId == childId })

        // 彻底删除子任务只清它自己的快照
        itemRepo.hardDeleteRecycled(bin.getTopLevel().first().single { it.originalId == childId }.id)
        assertTrue(bin.getTopLevel().first().isEmpty())
    }
}
