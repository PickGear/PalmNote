package com.palmnote.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.entity.Asset
import com.palmnote.data.event.EventBusImpl
import com.palmnote.domain.model.AssetStatus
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
 * 清出日期可选：三种清出都必须把调用方传入的日期写进对应的日期列，
 * 而不是写死当前时间。补录一笔过去发生的清出时，日期错成今天会让时间线统计全错。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class AssetClearDateRoomTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: AssetRepositoryImpl
    private val pastDate = 1_700_000_000_000L // 过去某天 00:00 UTC

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = AssetRepositoryImpl(
            db.assetDao(), db.assetRecycleBinDao(), db,
            EventBusImpl(), demoOffPrefs()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertAsset(): Long = db.assetDao().insertAsset(
        Asset(name = "相机", category = "数码")
    )

    @Test
    fun `退役用的是传入日期而非今天`() = runBlocking {
        val id = insertAsset()
        repo.retireAsset(id, "闲置", pastDate)
        val asset = db.assetDao().getAssetById(id)!!
        assertEquals(AssetStatus.REMOVED, asset.status)
        assertEquals(pastDate, asset.retireDate)
    }

    @Test
    fun `丢失用的是传入日期而非今天`() = runBlocking {
        val id = insertAsset()
        repo.markAssetLost(id, "忘了带", pastDate)
        val asset = db.assetDao().getAssetById(id)!!
        assertEquals(AssetStatus.REMOVED, asset.status)
        assertEquals(pastDate, asset.lostDate)
    }

    @Test
    fun `售出用的是传入日期而非今天`() = runBlocking {
        val id = insertAsset()
        repo.sellAsset(id, 10000L, "闲鱼", "张三", pastDate)
        val asset = db.assetDao().getAssetById(id)!!
        assertEquals(AssetStatus.REMOVED, asset.status)
        assertEquals(pastDate, asset.soldDate)
    }

    @Test
    fun `不传日期时回落到当前时间`() = runBlocking {
        val id = insertAsset()
        val before = System.currentTimeMillis()
        repo.retireAsset(id, "闲置", null)
        val after = System.currentTimeMillis()
        val retireDate = db.assetDao().getAssetById(id)!!.retireDate!!
        // 用 JUnit 的 assertTrue：Kotlin 的 assert() 依赖 JVM -ea，Gradle 跑测试默认不启用，
        // 断言会被静默跳过，等于没写。
        assertTrue("未传日期应落在调用前后之间，实际 $retireDate", retireDate in before..after)
    }
}
