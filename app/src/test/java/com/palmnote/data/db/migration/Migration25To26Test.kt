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

/** v25 → v26：账户新增信用卡字段（信用额度/账单日/还款日），存量账户默认 0 且其余数据不变。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration25To26Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `账户新增信用卡三列并保留存量数据`() {
        val dbName = "migration-25-to-26"
        helper.createDatabase(dbName, 25).use { db ->
            db.execSQL(
                "INSERT INTO wallets (name, type, color, bankName, cardNumber, " +
                    "initialBalance, currentBalance, currency, isDefault, isEnabled, " +
                    "sortOrder, description, backgroundImage, groupName, createdAt, updatedAt) VALUES " +
                    "('招商银行信用卡', 'CREDIT_CARD', '#FF6B6B', '招商银行', '1234', " +
                    "0, 252410, 'CNY', 0, 1, 0, '', '', 'CREDIT', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(dbName, 26, true, MIGRATION_25_26).use { db ->
            db.query(
                "SELECT name, currentBalance, creditLimit, billingDay, repayDay, groupName FROM wallets"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("招商银行信用卡", c.getString(0))
                assertEquals(252410L, c.getLong(1))
                assertEquals(0L, c.getLong(2))
                assertEquals(0, c.getInt(3))
                assertEquals(0, c.getInt(4))
                assertEquals("CREDIT", c.getString(5))
            }
        }
    }
}
