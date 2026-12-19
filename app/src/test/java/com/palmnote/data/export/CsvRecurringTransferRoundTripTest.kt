package com.palmnote.data.export

import android.app.Application
import android.net.Uri
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.AppDatabase
import com.palmnote.data.db.entity.CategoryConfig
import com.palmnote.data.db.entity.RecurringTransfer
import com.palmnote.data.db.entity.Wallet
import com.palmnote.domain.model.RecurringFrequency
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.zip.ZipInputStream

/**
 * 周期转账规则与账户自定义图标/背景/分组经 CSV 交换包往返：
 * 1) 导出必须包含「周期转账」实体行，再导入字段逐项一致；
 * 2) 重复导入同一包幂等跳过；
 * 3) 账户 iconImage / backgroundImage / groupName 与分类 iconImage 不再被 rowTo* 丢弃。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class CsvRecurringTransferRoundTripTest {

    private lateinit var db: AppDatabase
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun preferences(): PreferencesManager = mockk(relaxed = true) {
        every { themeMode } returns flowOf("SYSTEM")
        every { defaultBillType } returns flowOf("EXPENSE")
        every { budgetReminderEnabled } returns flowOf(true)
        every { budgetNotifyEnabled } returns flowOf(true)
        every { budgetCardTrend } returns flowOf(false)
    }

    private fun exporterFor(database: AppDatabase) = CsvDataExporter(context, database, preferences())

    private fun ts(year: Int, month: Int, day: Int, hour: Int = 9): Long =
        LocalDateTime.of(year, month, day, hour, 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `周期转账与账户自定义图标列往返且重复导入幂等`() = runBlocking {
        val fromId = db.walletDao().insert(
            Wallet(
                name = "现金", type = Wallet.TYPE_CASH,
                iconImage = "/data/user/0/com.palmnote/files/wallet_icons/icon_from.jpg",
                backgroundImage = "/data/user/0/com.palmnote/files/wallet_backgrounds/bg_from.jpg",
                groupName = "日常"
            )
        )
        val toId = db.walletDao().insert(Wallet(name = "储蓄卡", type = Wallet.TYPE_BANK_CARD))
        val rule = RecurringTransfer(
            fromWalletId = fromId,
            toWalletId = toId,
            amount = 12_345,
            currency = "CNY",
            toWalletAmount = 12_345,
            toWalletCurrency = "CNY",
            feeAmount = 200,
            frequency = RecurringFrequency.WEEKLY,
            startAt = ts(2026, 12, 1),
            anchorDay = 1,
            nextRunAt = ts(2026, 12, 22),
            lastRunAt = ts(2026, 12, 15),
            lastError = RecurringTransfer.ERROR_INSUFFICIENT_BALANCE,
            note = "每周存钱",
            accountBookId = 1,
            isActive = false,
            createdAt = ts(2026, 12, 1),
            updatedAt = ts(2026, 12, 15)
        )
        db.recurringTransferDao().insert(rule)
        db.categoryConfigDao().insert(
            CategoryConfig(
                type = "BILL_EXPENSE", name = "咖啡",
                iconImage = "/data/user/0/com.palmnote/files/category_icons/icon_cat.jpg"
            )
        )

        val exportUri = Uri.parse("content://test/export-recurring.zip")
        val exported = ByteArrayOutputStream()
        shadowOf(context.contentResolver).registerOutputStream(exportUri, exported)
        exporterFor(db).exportToUri(exportUri).getOrThrow()

        // 交换包里确实有周期转账实体行
        val csv = zipEntryText(exported.toByteArray(), "记账.csv")
        assertTrue("记账.csv 应包含周期转账行", csv.contains("周期转账"))

        val fresh = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val first = importAll(fresh, exported.toByteArray())
            assertEquals(4, first.inserted) // 2 钱包 + 1 规则 + 1 分类

            val wallets = fresh.walletDao().getAllWallets().first().sortedBy { it.id }
            val cash = wallets.single { it.name == "现金" }
            assertEquals("/data/user/0/com.palmnote/files/wallet_icons/icon_from.jpg", cash.iconImage)
            assertEquals("/data/user/0/com.palmnote/files/wallet_backgrounds/bg_from.jpg", cash.backgroundImage)
            assertEquals("日常", cash.groupName)

            val categories = fresh.categoryConfigDao().getAllCategories().first()
            assertEquals(
                "/data/user/0/com.palmnote/files/category_icons/icon_cat.jpg",
                categories.single { it.name == "咖啡" }.iconImage
            )

            val imported = fresh.recurringTransferDao().observeAll().first().single()
            val importedCash = wallets.single { it.name == "现金" }
            val importedTo = wallets.single { it.name == "储蓄卡" }
            assertEquals(importedCash.id, imported.fromWalletId)
            assertEquals(importedTo.id, imported.toWalletId)
            assertEquals(12_345L, imported.amount)
            assertEquals("CNY", imported.currency)
            assertEquals(12_345L, imported.toWalletAmount)
            assertEquals("CNY", imported.toWalletCurrency)
            assertEquals(200L, imported.feeAmount)
            assertEquals(RecurringFrequency.WEEKLY, imported.frequency)
            assertEquals(rule.startAt, imported.startAt)
            assertEquals(1, imported.anchorDay)
            assertEquals(rule.nextRunAt, imported.nextRunAt)
            assertEquals(rule.lastRunAt, imported.lastRunAt)
            assertEquals(RecurringTransfer.ERROR_INSUFFICIENT_BALANCE, imported.lastError)
            assertEquals("每周存钱", imported.note)
            assertEquals(1L, imported.accountBookId)
            assertEquals(false, imported.isActive)
            assertEquals(rule.createdAt, imported.createdAt)
            assertEquals(rule.updatedAt, imported.updatedAt)

            // 重复导入同一包：全部按业务键跳过，不重复插规则
            val second = importAll(fresh, exported.toByteArray())
            assertEquals(0, second.inserted)
            assertEquals(4, second.skipped)
            assertEquals(1, fresh.recurringTransferDao().observeAll().first().size)
        } finally {
            fresh.close()
        }
    }

    private suspend fun importAll(fresh: AppDatabase, bytes: ByteArray): ImportReport {
        val importUri = Uri.parse("content://test/import-recurring.zip")
        shadowOf(context.contentResolver)
            .registerInputStream(importUri, ByteArrayInputStream(bytes))
        return exporterFor(fresh).importFromUri(importUri).getOrThrow()
    }

    private fun zipEntryText(bytes: ByteArray, name: String): String {
        ZipInputStream(bytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == name) return zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return ""
    }
}
