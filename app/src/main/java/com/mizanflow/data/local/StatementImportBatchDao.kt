package com.mizanflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StatementImportBatchDao {
    @Query("SELECT * FROM statement_import_batches ORDER BY createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<StatementImportBatchEntity>>

    @Query("SELECT * FROM statement_import_batches WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): StatementImportBatchEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(batch: StatementImportBatchEntity)

    @Query("""
        UPDATE statement_import_batches
        SET status = 'REVERSED', reversedAtEpochMillis = :reversedAt, reversalReason = :reason
        WHERE id = :id AND status = 'ACTIVE'
    """)
    suspend fun markReversed(id: String, reversedAt: Long, reason: String): Int
}
