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

    /** Includes hidden transfers: hiding changes activity visibility, never account balances. */
    @Query("SELECT * FROM internal_transfers WHERE isVoided = 0 ORDER BY occurredAtEpochMillis DESC")
    fun observeTransfersForLedger(): Flow<List<TransferEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transfer: TransferEntity)

    @Query("UPDATE internal_transfers SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    @Query("UPDATE internal_transfers SET isVoided = 1 WHERE id = :id")
    suspend fun markVoided(id: String)
}
