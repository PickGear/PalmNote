package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v23 → v24：账户卡片支持自定义背景图片路径。 */
val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `backgroundImage` TEXT NOT NULL DEFAULT ''")
    }
}
