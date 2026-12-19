package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v28 → v29：转账账单新增手续费字段（与转出账户同币种，最小单位），存量账单按免手续费处理。 */
val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `bills` ADD COLUMN `feeAmount` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `bills_recycle_bin` ADD COLUMN `feeAmount` INTEGER NOT NULL DEFAULT 0")
    }
}
