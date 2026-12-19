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

/** v27 → v28：账户新增多选用途标签列，旧用途描述迁入新列。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration27To28Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `旧用途描述迁入多选标签并保留空白描述`() {
        val dbName = "migration-27-to-28"
        helper.createDatabase(dbName, 27).use { db ->
            db.execSQL(
                "INSERT INTO wallets (name, type, color, bankName, cardNumber, " +
                    "initialBalance, currentBalance, currency, isDefault, isEnabled, " +
                    "sortOrder, description, backgroundImage, groupName, iconColor, iconImage, " +
                    "createdAt, updatedAt) VALUES " +
                    "('招行', 'CREDIT', '#1E5BB8', '招商银行', '', 0, 0, 'CNY', 0, 1, 0, " +
                    "'日常支付', '', '日常账户', '#FFFFFF', '', 1, 1)"
            )
            db.execSQL(
                "INSERT INTO wallets (name, type, color, bankName, cardNumber, " +
                    "initialBalance, currentBalance, currency, isDefault, isEnabled, " +
                    "sortOrder, description, backgroundImage, groupName, iconColor, iconImage, " +
                    "createdAt, updatedAt) VALUES " +
                    "('现金', 'CASH', '#E0A93B', '', '', 0, 0, 'CNY', 0, 1, 1, " +
                    "'', '', '日常账户', '#E0A93B', '', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(dbName, 28, true, MIGRATION_27_28).use { db ->
            db.query("SELECT name, description, usageTags FROM wallets ORDER BY sortOrder").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("招行", c.getString(0))
                assertEquals("日常支付", c.getString(1))
                assertEquals("日常支付", c.getString(2))
                assertTrue(c.moveToNext())
                assertEquals("现金", c.getString(0))
                assertEquals("", c.getString(2))
            }
        }
    }
}
