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

/** v22 → v23：汇率列 `rateToBase` 改名为 `rateToAnchor`，存量行不丢。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration22To23Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `汇率表改名保留数据`() {
        val dbName = "migration-22-to-23"
        helper.createDatabase(dbName, 22).use { db ->
            db.execSQL(
                "INSERT INTO exchange_rates (currency, rateToBase, effectiveOn, source, updatedAt) " +
                    "VALUES ('USD', '7.2', 20000, 'MANUAL', 1)"
            )
        }
        helper.runMigrationsAndValidate(dbName, 23, true, MIGRATION_22_23).use { db ->
            db.query("SELECT currency, rateToAnchor, effectiveOn, source FROM exchange_rates").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("USD", c.getString(0))
                assertEquals("7.2", c.getString(1))
                assertEquals(20000L, c.getLong(2))
                assertEquals("MANUAL", c.getString(3))
            }
        }
    }
}
