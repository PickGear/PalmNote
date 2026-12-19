package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v24 → v25：账户新增分组列，存量账户全部落入默认组（空串 = 日常账户）。 */
val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `groupName` TEXT NOT NULL DEFAULT ''")
    }
}
