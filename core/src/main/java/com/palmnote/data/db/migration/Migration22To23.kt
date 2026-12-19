package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v22 → v23：汇率表语义升级为固定锚点（CNY）汇率，列名 `rateToBase` → `rateToAnchor`。
 *
 * 旧数据按当前本位币存储，App 启动时由 `ExchangeRateRepository.migrateRatesToAnchorOnce()`
 * 根据当前本位币一次性换算到锚点语义（本位币为 CNY 时数值天然一致）。
 */
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `exchange_rates_new` (
                `currency` TEXT NOT NULL,
                `rateToAnchor` TEXT NOT NULL,
                `effectiveOn` INTEGER NOT NULL,
                `source` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`currency`, `effectiveOn`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "INSERT INTO `exchange_rates_new` (`currency`, `rateToAnchor`, `effectiveOn`, `source`, `updatedAt`) " +
                "SELECT `currency`, `rateToBase`, `effectiveOn`, `source`, `updatedAt` FROM `exchange_rates`"
        )
        db.execSQL("DROP TABLE `exchange_rates`")
        db.execSQL("ALTER TABLE `exchange_rates_new` RENAME TO `exchange_rates`")
    }
}
