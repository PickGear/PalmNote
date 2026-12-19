package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v27 → v28：账户新增可多选的用途标签列（逗号分隔存储）。
 * 旧版本的单个用途描述迁入新列，升级后原标签仍可显示与编辑。
 */
val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `usageTags` TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE `wallets` SET `usageTags` = `description` WHERE `usageTags` = '' AND `description` != ''")
    }
}
