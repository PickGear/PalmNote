package com.palmnote.domain.repository

import com.palmnote.data.db.entity.RecurringTransfer
import kotlinx.coroutines.flow.Flow

interface RecurringTransferRepository {
    fun observeAll(): Flow<List<RecurringTransfer>>

    suspend fun getById(id: Long): RecurringTransfer?

    suspend fun create(rule: RecurringTransfer): Long

    suspend fun update(rule: RecurringTransfer)

    /** 开关规则；重新启用时把已经错过的周期推进到未来，避免一次补记多笔。 */
    suspend fun setActive(id: Long, active: Boolean)

    /** 跳过下一次执行（顺延到下一个周期）并清除异常状态。 */
    suspend fun skipNext(id: Long)

    suspend fun delete(id: Long)

    /** 立即执行所有到期规则，返回本次生成的转账笔数。 */
    suspend fun processDue(now: Long = System.currentTimeMillis()): Int
}
