package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Amounts are stored as integer minor units with an explicit currency code.
 * Never use Float or Double for monetary calculations.
 */
@Entity(
    tableName = "transactions",
    indices = [Index("accountId"), Index("occurredAtEpochMillis")]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val transactionType: String,
    val amountMinor: Long,
    val currencyCode: String,
    val occurredAtEpochMillis: Long,
    val description: String? = null,
    val isExcludedFromTotals: Boolean = false
)
