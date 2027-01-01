package com.mizanflow.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index("accountId"),
        Index("occurredAtEpochMillis"),
        Index("transferId"),
        Index("categoryId"),
        Index("merchantName"),
        Index("originalTransactionId"),
        Index("statementImportEntryId")
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val transactionType: TransactionType,
    /**
     * Canonical decimal text (for example "0.10").
     * Parse with java.math.BigDecimal; do not use binary floating-point.
     */
    val amount: String,
    val currencyCode: String,
    val occurredAtEpochMillis: Long,
    val description: String? = null,
    /** Excluded records do not affect ledger balances or financial totals. */
    val isExcludedFromTotals: Boolean = false,
    /** Hidden records stay in the ledger but are omitted from the normal activity list. */
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
    /** Non-null only for expense rows generated and owned by an internal transfer. */
    val transferId: String? = null,
    /** Merchant identity is separate from the user-facing transaction description. */
    val merchantName: String? = null,
    /** Null is valid for legacy or uncategorized transactions. */
    val categoryId: String? = null,
    /** Required for REFUND rows; points to the original EXPENSE row. */
    val originalTransactionId: String? = null,
    /** Voided financial events remain stored for audit but no longer affect the ledger. */
    @ColumnInfo(defaultValue = "0") val isVoided: Boolean = false,
    val voidedAtEpochMillis: Long? = null,
    val voidReason: String? = null,
    /** Required for ADJUSTMENT rows; determines the balance direction. */
    val adjustmentDirection: AdjustmentDirection? = null,
    /** Required audit explanation for every balance adjustment. */
    val adjustmentReason: String? = null,
    /** Links an imported transaction to its immutable statement-import audit entry. */
    val statementImportEntryId: String? = null
)
