package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v26 → v27：账户新增独立的图标颜色与自定义图标图片路径。
 * 存量账户的图标颜色沿用原账户主题色，保证升级后外观不变；图标图片默认空。
 */
val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `iconColor` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `iconImage` TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE `wallets` SET `iconColor` = `color` WHERE `iconColor` = ''")
    }
}
