package com.palmnote.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.entity.ExchangeRate
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 汇率锚点迁移（旧口径「相对本位币」→ 新口径「相对 CNY」）的边界验收：
 * 迁移过程中异常中断不能丢用户汇率；无 CNY 桥梁行时不能把旧口径表误标为已迁移；
 * 本位币本就是 CNY 时表不该被改动。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class ExchangeRateMigrationTest {

    private lateinit var db: AppDatabase
    private lateinit var prefs: PreferencesManager
    private lateinit var repo: ExchangeRateRepository
    private lateinit var migrated: MutableStateFlow<Boolean>
    private lateinit var baseCurrency: MutableStateFlow<String>

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        migrated = MutableStateFlow(false)
        baseCurrency = MutableStateFlow("USD")
        prefs = mockk {
            every { baseCurrency } returns this@ExchangeRateMigrationTest.baseCurrency
            every { exchangeRateAnchorMigrated } returns this@ExchangeRateMigrationTest.migrated
            coEvery { setExchangeRateAnchorMigrated(any()) } answers {
                this@ExchangeRateMigrationTest.migrated.value = firstArg<Boolean>()
            }
        }
        repo = ExchangeRateRepository(context, db.exchangeRateDao(), prefs, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun rate(currency: String, rate: String) = ExchangeRate(
        currency = currency,
        rateToAnchor = rate,
        effectiveOn = 20000L,
        source = ExchangeRate.SOURCE_MANUAL,
        updatedAt = 0L
    )

    @Test
    fun `旧表无非本位币 CNY 桥行时保留原表且不写迁移标记`() = runBlocking {
        // 旧口径、base=USD，表里只有 EUR（1 EUR = 0.9 USD），没有 CNY 桥梁行 → 无法反推锚点
        db.exchangeRateDao().upsert(rate("EUR", "0.9"))

        repo.migrateRatesToAnchorOnce()

        val rows = db.exchangeRateDao().getAllOnce()
        assertEquals("无法换算时必须保留原表", 1, rows.size)
        assertEquals("0.9", rows.first().rateToAnchor)
        assertFalse("旧口径表不能被误标为已迁移，否则后续当锚点汇率用会静默错账", migrated.value)
    }

    @Test
    fun `有 CNY 桥行时正常换算成锚点并写迁移标记`() = runBlocking {
        // base=USD：CNY 行 1 CNY = 0.14 USD，EUR 行 1 EUR = 0.9 USD
        // → EUR 锚点 = 0.9 / 0.14 = 6.428571428571 CNY
        db.exchangeRateDao().upsert(rate("CNY", "0.14"))
        db.exchangeRateDao().upsert(rate("EUR", "0.9"))

        repo.migrateRatesToAnchorOnce()

        val rows = db.exchangeRateDao().getAllOnce()
        assertTrue("迁移后写标记", migrated.value)
        assertEquals("CNY 锚点与旧本位币行都被滤掉，只留换算后的外币", 1, rows.size)
        assertEquals("EUR", rows.first().currency)
        assertEquals("6.428571428571", rows.first().rateToAnchor)
    }

    @Test
    fun `迁移成功后重跑不清空表`() = runBlocking {
        db.exchangeRateDao().upsert(rate("CNY", "0.14"))
        db.exchangeRateDao().upsert(rate("EUR", "0.9"))
        repo.migrateRatesToAnchorOnce()
        val afterFirst = db.exchangeRateDao().getAllOnce()
        assertEquals(1, afterFirst.size)

        // 模拟标记未落盘就崩溃、下次重跑：锚点表已无 CNY 行，重跑必须保留数据不清空
        migrated.value = false
        repo.migrateRatesToAnchorOnce()

        val afterSecond = db.exchangeRateDao().getAllOnce()
        assertEquals("重跑绝不二次清空", 1, afterSecond.size)
        assertEquals("6.428571428571", afterSecond.first().rateToAnchor)
    }

    @Test
    fun `本位币本就是 CNY 时不触碰表且写标记`() = runBlocking {
        baseCurrency.value = "CNY"
        db.exchangeRateDao().upsert(rate("USD", "7.2"))
        db.exchangeRateDao().upsert(rate("EUR", "7.8"))

        repo.migrateRatesToAnchorOnce()

        val rows = db.exchangeRateDao().getAllOnce()
        assertTrue(migrated.value)
        assertEquals("base=CNY 表已是锚点口径，两行原样保留", 2, rows.size)
        assertTrue(rows.any { it.currency == "USD" && it.rateToAnchor == "7.2" })
        assertTrue(rows.any { it.currency == "EUR" && it.rateToAnchor == "7.8" })
    }
}
