package com.mizanflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM internal_transfers WHERE isVoided = 0 AND isHidden = 0 ORDER BY occurredAtEpochMillis DESC")
    fun observeTransfers(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM internal_transfers WHERE isVoided = 0 AND isHidden = 1 ORDER BY occurredAtEpochMillis DESC")
    fun observeHiddenTransfers(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM internal_transfers WHERE isVoided = 1 ORDER BY occurredAtEpochMillis DESC")
    fun observeVoidedTransfers(): Flow<List<TransferEntity>>

    /** Includes hidden transfers: hiding changes activity visibility, never account balances. */
    @Query("SELECT * FROM internal_transfers WHERE isVoided = 0 ORDER BY occurredAtEpochMillis DESC")
    fun observeTransfersForLedger(): Flow<List<TransferEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transfer: TransferEntity)

    @Query("UPDATE internal_transfers SET isHidden = :hidden WHERE id = :id AND isVoided = 0")
    suspend fun setHidden(id: String, hidden: Boolean): Int

    @Query("UPDATE internal_transfers SET isVoided = 1 WHERE id = :id AND isVoided = 0")
    suspend fun markVoided(id: String): Int
}
