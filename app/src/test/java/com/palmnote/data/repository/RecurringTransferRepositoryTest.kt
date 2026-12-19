package com.palmnote.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.entity.RecurringTransfer
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.RecurringFrequency
import com.palmnote.domain.util.RecurringTransferSchedule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 周期转账规则编辑回归：只改频率必须按新周期重算 nextRunAt；
 * 不改频率的编辑（金额/备注）不能无故搬动已排好的下一次执行时间。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class RecurringTransferRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: RecurringTransferRepositoryImpl
    private var fromId = 0L
    private var toId = 0L

    @Before
    fun setUp() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RecurringTransferRepositoryImpl(
            db.recurringTransferDao(), db.walletDao(), db.billDao(), db
        )
        fromId = db.walletDao().insert(Wallet(name = "现金", currentBalance = 100_000, initialBalance = 100_000))
        toId = db.walletDao().insert(Wallet(name = "储蓄卡", currentBalance = 0, initialBalance = 0))
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 10): Long =
        LocalDateTime.of(year, month, day, hour, 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `修改频率后按新周期重算下一次执行时间`() = runBlocking {
        val startAt = millisOf(2026, 1, 15)
        val oldNext = millisOf(2027, 2, 15)
        val id = repo.create(
            RecurringTransfer(
                fromWalletId = fromId,
                toWalletId = toId,
                amount = 10_000,
                currency = "CNY",
                toWalletAmount = 10_000,
                toWalletCurrency = "CNY",
                frequency = RecurringFrequency.MONTHLY,
                startAt = startAt,
                anchorDay = 15,
                nextRunAt = oldNext
            )
        )
        val current = db.recurringTransferDao().getById(id)!!
        val now = System.currentTimeMillis()

        repo.update(current.copy(frequency = RecurringFrequency.WEEKLY))

        val updated = db.recurringTransferDao().getById(id)!!
        assertEquals(RecurringFrequency.WEEKLY, updated.frequency)
        assertTrue("改周度后应排到未来", updated.nextRunAt > now)
        assertTrue("不能继续等原来 2027 年的月度日期", updated.nextRunAt < oldNext)
        val maxNext = RecurringTransferSchedule.firstAfter(
            from = startAt,
            frequency = RecurringFrequency.WEEKLY,
            anchorDay = 15,
            after = now
        )
        assertEquals("重算结果必须与调度器周度推进一致", maxNext, updated.nextRunAt)
    }

    @Test
    fun `仅修改金额不改频率时保留原下次执行时间`() = runBlocking {
        val startAt = millisOf(2026, 1, 15)
        val oldNext = millisOf(2027, 2, 15)
        val id = repo.create(
            RecurringTransfer(
                fromWalletId = fromId,
                toWalletId = toId,
                amount = 10_000,
                currency = "CNY",
                toWalletAmount = 10_000,
                toWalletCurrency = "CNY",
                frequency = RecurringFrequency.MONTHLY,
                startAt = startAt,
                anchorDay = 15,
                nextRunAt = oldNext
            )
        )
        val current = db.recurringTransferDao().getById(id)!!

        repo.update(current.copy(amount = 20_000, note = "改了备注"))

        val updated = db.recurringTransferDao().getById(id)!!
        assertEquals(20_000L, updated.amount)
        assertEquals(oldNext, updated.nextRunAt)
    }
}
