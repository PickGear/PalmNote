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

/** v23 → v24：钱包新增自定义背景图列，存量钱包默认空串且余额不变。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration23To24Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `钱包新增背景图列并保留存量数据`() {
        val dbName = "migration-23-to-24"
        helper.createDatabase(dbName, 23).use { db ->
            db.execSQL(
                "INSERT INTO wallets (name, type, color, bankName, cardNumber, " +
                    "initialBalance, currentBalance, currency, isDefault, isEnabled, " +
                    "sortOrder, description, createdAt, updatedAt) VALUES " +
                    "('现金', 'CASH', '#FF9800', '', '', 0, 12345, 'CNY', 1, 1, 0, '', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(dbName, 24, true, MIGRATION_23_24).use { db ->
            db.query("SELECT name, currentBalance, backgroundImage FROM wallets").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("现金", c.getString(0))
                assertEquals(12345L, c.getLong(1))
                assertEquals("", c.getString(2))
            }
        }
    }
}
