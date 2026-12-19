package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v30 → v31：账本（account_books）与分类（category_configs）支持用户自定义上传图标图片。
 * 新列 `iconImage` 存本地文件路径，默认空串 = 沿用内置矢量图标。
 */
val MIGRATION_30_31 = object : Migration(30, 31) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `account_books` ADD COLUMN `iconImage` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `category_configs` ADD COLUMN `iconImage` TEXT NOT NULL DEFAULT ''")
    }
}
