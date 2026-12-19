package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v29 → v30：新增周期转账规则表（周期自动生成转账账单并同步调整双边余额）。 */
val MIGRATION_29_30 = object : Migration(29, 30) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `recurring_transfers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `fromWalletId` INTEGER NOT NULL,
                `toWalletId` INTEGER NOT NULL,
                `amount` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `toWalletAmount` INTEGER NOT NULL,
                `toWalletCurrency` TEXT NOT NULL,
                `feeAmount` INTEGER NOT NULL,
                `frequency` TEXT NOT NULL,
                `startAt` INTEGER NOT NULL,
                `anchorDay` INTEGER NOT NULL,
                `nextRunAt` INTEGER NOT NULL,
                `lastRunAt` INTEGER,
                `lastError` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `accountBookId` INTEGER NOT NULL,
                `isActive` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
