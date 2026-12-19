package com.palmnote.data.db.migration

import android.app.Application
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.db.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v29 → v30：新增周期转账规则表 recurring_transfers，空表可写入并读回。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration29To30Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `迁移后周期转账表可正常读写`() {
        val dbName = "migration-29-to-30"
        helper.createDatabase(dbName, 29).use { /* 空库升级路径 */ }
        helper.runMigrationsAndValidate(dbName, 30, true, MIGRATION_29_30).use { db ->
            db.execSQL(
                "INSERT INTO recurring_transfers (fromWalletId, toWalletId, amount, currency, " +
                    "toWalletAmount, toWalletCurrency, feeAmount, frequency, startAt, anchorDay, " +
                    "nextRunAt, lastRunAt, lastError, note, accountBookId, isActive, createdAt, updatedAt) " +
                    "VALUES (1, 2, 1000, 'CNY', 1000, 'CNY', 50, 'MONTHLY', 100, 15, 200, NULL, '', " +
                    "'房租', 1, 1, 100, 100)"
            )
            db.query(
                "SELECT fromWalletId, toWalletId, amount, feeAmount, frequency, anchorDay, " +
                    "nextRunAt, isActive, note FROM recurring_transfers"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1L, c.getLong(0))
                assertEquals(2L, c.getLong(1))
                assertEquals(1000L, c.getLong(2))
                assertEquals(50L, c.getLong(3))
                assertEquals("MONTHLY", c.getString(4))
                assertEquals(15, c.getInt(5))
                assertEquals(200L, c.getLong(6))
                assertEquals(1, c.getInt(7))
                assertEquals("房租", c.getString(8))
            }
        }
    }
}
