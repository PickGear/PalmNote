package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v25 → v26：账户新增信用卡专用列（信用额度 / 账单日 / 还款日）。
 * 存量账户一律 0（= 未设置），详情页对「已配置任意一项」的信用卡才展示额度与账期卡。
 */
val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `creditLimit` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `billingDay` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `repayDay` INTEGER NOT NULL DEFAULT 0")
    }
}
