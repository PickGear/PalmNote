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

/** v24 → v25：账户新增分组列，存量账户落默认组（空串）且余额不变。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration24To25Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `账户新增分组列并保留存量数据`() {
        val dbName = "migration-24-to-25"
        helper.createDatabase(dbName, 24).use { db ->
            db.execSQL(
                "INSERT INTO wallets (name, type, color, bankName, cardNumber, " +
                    "initialBalance, currentBalance, currency, isDefault, isEnabled, " +
                    "sortOrder, description, backgroundImage, createdAt, updatedAt) VALUES " +
                    "('招商银行储蓄卡', 'BANK_CARD', '#2196F3', '招商银行', '8821', " +
                    "100000, 2880050, 'CNY', 1, 1, 0, '主储蓄', '', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(dbName, 25, true, MIGRATION_24_25).use { db ->
            db.query(
                "SELECT name, currentBalance, backgroundImage, groupName FROM wallets"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("招商银行储蓄卡", c.getString(0))
                assertEquals(2880050L, c.getLong(1))
                assertEquals("", c.getString(2))
                assertEquals("", c.getString(3))
            }
        }
    }
}
