package com.mizanflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface StatementImportEntryDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: StatementImportEntryEntity)

    @Query("SELECT * FROM statement_import_entries WHERE batchId = :batchId ORDER BY sourceRowNumber")
    suspend fun findForBatch(batchId: String): List<StatementImportEntryEntity>

    @Query("""
        SELECT fingerprint FROM statement_import_entries
        WHERE accountId = :accountId AND rowStatus = 'IMPORTED' AND fingerprint IS NOT NULL
    """)
    suspend fun findImportedFingerprints(accountId: String): List<String>

    @Query("""
        SELECT COUNT(*) FROM statement_import_entries
        WHERE batchId = :batchId AND rowStatus = 'IMPORTED'
    """)
    suspend fun countImportedForBatch(batchId: String): Int
}
