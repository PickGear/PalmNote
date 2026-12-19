package com.palmnote.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.palmnote.data.db.entity.ExchangeRate
import kotlinx.coroutines.flow.Flow

@Dao
interface ExchangeRateDao {

    @Query("SELECT * FROM exchange_rates ORDER BY currency ASC, effectiveOn DESC")
    fun getAll(): Flow<List<ExchangeRate>>

    @Query("SELECT * FROM exchange_rates WHERE currency = :currency ORDER BY effectiveOn DESC LIMIT 1")
    suspend fun latest(currency: String): ExchangeRate?

    @Query("SELECT * FROM exchange_rates WHERE currency = :currency ORDER BY effectiveOn DESC LIMIT 1")
    fun latestFlow(currency: String): Flow<ExchangeRate?>

    /** 账单日当日或之前最近一条；没有则返回 null（缺汇率必须显式处理，不做 1:1 兜底）。 */
    @Query("SELECT * FROM exchange_rates WHERE currency = :currency AND effectiveOn <= :day ORDER BY effectiveOn DESC LIMIT 1")
    suspend fun effectiveOnOrBefore(currency: String, day: Long): ExchangeRate?

    @Query("SELECT * FROM exchange_rates WHERE currency = :currency ORDER BY effectiveOn DESC")
    suspend fun history(currency: String): List<ExchangeRate>

    @Query("SELECT * FROM exchange_rates")
    suspend fun getAllOnce(): List<ExchangeRate>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rate: ExchangeRate)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rates: List<ExchangeRate>)

    @Query("DELETE FROM exchange_rates WHERE currency = :currency AND effectiveOn = :day")
    suspend fun delete(currency: String, day: Long)

    @Query("DELETE FROM exchange_rates")
    suspend fun clearAll()

    @Query("DELETE FROM exchange_rates WHERE source = :source")
    suspend fun deleteBySource(source: String)
}
