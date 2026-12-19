package com.palmnote.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v21 → v22：多币种与汇率数据底座。
 *
 * - `bills` / `bills_recycle_bin` / `recurring_templates` 增加原币、账户入账、报表本位币
 *   三层金额字段与汇率快照；存量数据全部是 CNY，回填 walletAmount = baseAmount = amount，
 *   汇率 1、来源 LEGACY，历史数值逐项不变。
 * - 新增 `exchange_rates` 汇率表：`UNIQUE(currency, effectiveOn)`，汇率为十进制字符串。
 */
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createExchangeRates(db)
        addBillMoneyColumns(db, "bills")
        addBillMoneyColumns(db, "bills_recycle_bin")
        db.execSQL(
            "ALTER TABLE `recurring_templates` ADD COLUMN `currency` TEXT NOT NULL DEFAULT 'CNY'"
        )
        for (table in listOf("bills", "bills_recycle_bin")) {
            db.execSQL("UPDATE `$table` SET `walletAmount` = `amount`, `baseAmount` = `amount`")
            db.execSQL("UPDATE `$table` SET `walletCurrency` = `currency`, `baseCurrency` = `currency`")
        }
    }

    private fun createExchangeRates(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `exchange_rates` (
                `currency` TEXT NOT NULL,
                `rateToBase` TEXT NOT NULL,
                `effectiveOn` INTEGER NOT NULL,
                `source` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`currency`, `effectiveOn`)
            )
            """.trimIndent()
        )
    }

    private fun addBillMoneyColumns(db: SupportSQLiteDatabase, table: String) {
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `currency` TEXT NOT NULL DEFAULT 'CNY'")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `walletCurrency` TEXT NOT NULL DEFAULT 'CNY'")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `walletAmount` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `toWalletAmount` INTEGER")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `toWalletCurrency` TEXT")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `baseCurrency` TEXT NOT NULL DEFAULT 'CNY'")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `baseAmount` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `rateToWallet` TEXT NOT NULL DEFAULT '1'")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `rateWalletToBase` TEXT NOT NULL DEFAULT '1'")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `rateDate` INTEGER")
        db.execSQL("ALTER TABLE `$table` ADD COLUMN `rateSource` TEXT NOT NULL DEFAULT 'LEGACY'")
    }
}
