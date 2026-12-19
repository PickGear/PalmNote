package com.palmnote.data.db.dao

import androidx.room.*
import com.palmnote.data.db.entity.RecurringTransfer
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringTransferDao {
    @Query("SELECT * FROM recurring_transfers ORDER BY isActive DESC, nextRunAt ASC, id DESC")
    fun observeAll(): Flow<List<RecurringTransfer>>

    @Query("SELECT * FROM recurring_transfers WHERE id = :id")
    suspend fun getById(id: Long): RecurringTransfer?

    @Query("SELECT * FROM recurring_transfers WHERE isActive = 1 AND nextRunAt <= :now ORDER BY nextRunAt ASC, id ASC")
    suspend fun getDueRules(now: Long): List<RecurringTransfer>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RecurringTransfer): Long

    @Update
    suspend fun update(rule: RecurringTransfer)

    @Query("DELETE FROM recurring_transfers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_transfers")
    suspend fun deleteAll()
}
