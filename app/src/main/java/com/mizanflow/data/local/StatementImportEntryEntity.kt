package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "statement_import_entries",
    indices = [
        Index("batchId"),
        Index("transactionId"),
        Index(value = ["accountId", "fingerprint"])
    ]
)
data class StatementImportEntryEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val accountId: String,
    val sourceRowNumber: Int,
    val fingerprint: String?,
    /** IMPORTED, DUPLICATE, INVALID, or SKIPPED. */
    val rowStatus: String,
    val transactionId: String? = null,
    val message: String? = null
)
