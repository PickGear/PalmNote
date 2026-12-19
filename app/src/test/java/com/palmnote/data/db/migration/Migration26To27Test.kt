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

/** v26 → v27：账户新增独立图标颜色与自定义图标路径，存量账户图标颜色沿用原背景色。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration26To27Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `账户新增独立图标颜色与图标路径并保留存量颜色`() {
        val dbName = "migration-26-to-27"
        helper.createDatabase(dbName, 26).use { db ->
            db.execSQL(
                "INSERT INTO wallets (name, type, color, bankName, cardNumber, " +
                    "initialBalance, currentBalance, currency, isDefault, isEnabled, " +
                    "sortOrder, description, backgroundImage, groupName, createdAt, updatedAt) VALUES " +
                    "('现金', 'CASH', '#E0A93B', '', '', 0, 10000, 'CNY', 1, 1, 0, '', '', '', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(dbName, 27, true, MIGRATION_26_27).use { db ->
            db.query("SELECT name, color, iconColor, iconImage FROM wallets").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("现金", c.getString(0))
                assertEquals("#E0A93B", c.getString(1))
                assertEquals("#E0A93B", c.getString(2))
                assertEquals("", c.getString(3))
            }
        }
    }
}
