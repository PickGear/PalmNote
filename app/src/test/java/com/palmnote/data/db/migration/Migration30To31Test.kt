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

/** v30 → v31：账本与分类新增 `iconImage`（自定义上传图标本地路径），旧数据默认空串。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration30To31Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun `旧账本与分类补齐 iconImage 空串默认值`() {
        val dbName = "migration-30-to-31"
        helper.createDatabase(dbName, 30).use { db ->
            db.execSQL(
                "INSERT INTO account_books (name, icon, color, description, bookType, " +
                    "sortOrder, isDefault, isAllBooks, isHidden, isDemo, createdAt, updatedAt) " +
                    "VALUES ('工作', 'Work', '#FF8C42', '工作相关收支', 'WORK', 0, 0, 0, 0, 0, 1, 1)"
            )
            db.execSQL(
                "INSERT INTO category_configs (type, name, icon, color, sortOrder, isDefault, " +
                    "isEnabled, parentId, description, createdAt, updatedAt) " +
                    "VALUES ('BILL_EXPENSE', '咖啡器具', 'Coffee', '#F26B4E', 0, 0, 1, NULL, '', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(dbName, 31, true, MIGRATION_30_31).use { db ->
            db.query("SELECT name, iconImage FROM account_books").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("工作", c.getString(0))
                assertEquals("", c.getString(1))
            }
            db.query("SELECT name, iconImage FROM category_configs").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("咖啡器具", c.getString(0))
                assertEquals("", c.getString(1))
            }
        }
    }
}
