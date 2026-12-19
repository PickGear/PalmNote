package com.palmnote.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.palmnote.domain.model.RecurringFrequency

/**
 * 周期转账规则。
 *
 * 金额口径与 [Bill] 的转账快照一致：转出金额 [amount] 与手续费 [feeAmount] 使用转出账户币种 [currency]，
 * 到账金额 [toWalletAmount] 使用转入账户币种 [toWalletCurrency]（创建规则时锁定，不随汇率波动）。
 * [startAt] 只用于保留时间点与锚定日 [anchorDay]（每月/每年遇到短月时回退到月末）。
 */
@Entity(tableName = "recurring_transfers")
data class RecurringTransfer(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fromWalletId: Long,
    val toWalletId: Long,
    val amount: Long,
    val currency: String,
    val toWalletAmount: Long,
    val toWalletCurrency: String,
    val feeAmount: Long = 0,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val startAt: Long,
    val anchorDay: Int,
    val nextRunAt: Long,
    val lastRunAt: Long? = null,
    /** 空串 = 正常；INSUFFICIENT_BALANCE = 转出账户余额不足；WALLET_MISSING = 转出/转入账户不可用。 */
    val lastError: String = "",
    val note: String = "",
    val accountBookId: Long = 1,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val ERROR_INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE"
        const val ERROR_WALLET_MISSING = "WALLET_MISSING"
    }
}
