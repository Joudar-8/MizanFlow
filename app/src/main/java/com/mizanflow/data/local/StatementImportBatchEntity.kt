package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "statement_import_batches",
    indices = [Index("accountId"), Index("createdAtEpochMillis")]
)
data class StatementImportBatchEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val sourceLabel: String?,
    val createdAtEpochMillis: Long,
    /** ACTIVE or REVERSED. Reversal never deletes the batch or its entries. */
    val status: String,
    val reversedAtEpochMillis: Long? = null,
    val reversalReason: String? = null
)
