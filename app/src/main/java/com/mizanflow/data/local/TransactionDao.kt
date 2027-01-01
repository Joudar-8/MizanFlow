package com.mizanflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    /** All records, including hidden ones. The ledger must always observe this query. */
    @Query("SELECT * FROM transactions ORDER BY occurredAtEpochMillis DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isHidden = 0 ORDER BY occurredAtEpochMillis DESC")
    fun observeVisibleTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isHidden = 1 ORDER BY occurredAtEpochMillis DESC")
    fun observeHiddenTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE statementImportEntryId = :entryId LIMIT 1")
    suspend fun findByStatementImportEntryId(entryId: String): TransactionEntity?

    @Query("""
        SELECT COUNT(*) FROM transactions refunds
        WHERE refunds.transactionType = 'REFUND' AND refunds.isVoided = 0
          AND refunds.originalTransactionId IN (
              SELECT imported.id FROM transactions imported
              INNER JOIN statement_import_entries entries
                ON entries.transactionId = imported.id
              WHERE entries.batchId = :batchId AND entries.rowStatus = 'IMPORTED'
          )
    """)
    suspend fun countActiveRefundsForImportedBatch(batchId: String): Int

    @Query("""
        SELECT COUNT(*) FROM transactions imported
        INNER JOIN statement_import_entries entries ON entries.transactionId = imported.id
        WHERE entries.batchId = :batchId AND entries.rowStatus = 'IMPORTED'
    """)
    suspend fun countTransactionsForImportedBatch(batchId: String): Int

    @Query("""
        UPDATE transactions SET isVoided = 1, voidedAtEpochMillis = :voidedAt, voidReason = :reason
        WHERE statementImportEntryId IN (
            SELECT id FROM statement_import_entries
            WHERE batchId = :batchId AND rowStatus = 'IMPORTED'
        ) AND transactionType IN ('INCOME', 'EXPENSE') AND isVoided = 0
    """)
    suspend fun voidImportedBatchTransactions(batchId: String, voidedAt: Long, reason: String): Int

    /** Returns all linked refunds; callers aggregate decimal text in Kotlin/BigDecimal. */
    @Query("SELECT * FROM transactions WHERE originalTransactionId = :originalTransactionId AND transactionType = 'REFUND'")
    suspend fun findAllRefundsForOriginal(originalTransactionId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE originalTransactionId = :originalTransactionId AND transactionType = 'REFUND' AND isVoided = 0")
    suspend fun findActiveRefundsForOriginal(originalTransactionId: String): List<TransactionEntity>

    @Query("UPDATE transactions SET isVoided = 1, voidedAtEpochMillis = :voidedAt, voidReason = :reason WHERE id = :id AND transactionType = 'REFUND' AND isVoided = 0")
    suspend fun voidRefund(id: String, voidedAt: Long, reason: String): Int

    @Query("UPDATE transactions SET isVoided = 1, voidedAtEpochMillis = :voidedAt, voidReason = :reason WHERE id = :id AND transactionType = 'ADJUSTMENT' AND isVoided = 0")
    suspend fun voidAdjustment(id: String, voidedAt: Long, reason: String): Int

    /** Imported statement rows retain their original category data as part of the import audit. */
    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id = :id AND transferId IS NULL AND statementImportEntryId IS NULL")
    suspend fun setCategory(id: String, categoryId: String): Int

    /** Exclusion changes ledger totals, so imported rows must use their batch reversal workflow. */
    @Query("UPDATE transactions SET isExcludedFromTotals = :excluded WHERE id = :id AND transferId IS NULL AND statementImportEntryId IS NULL AND transactionType != 'ADJUSTMENT'")
    suspend fun setExcluded(id: String, excluded: Boolean): Int

    /** A linked fee can be excluded only after its owning transfer has been marked voided. */
    @Query("""
        UPDATE transactions SET isExcludedFromTotals = 1
        WHERE transferId = :transferId AND transactionType = 'EXPENSE'
          AND EXISTS (
              SELECT 1 FROM internal_transfers
              WHERE internal_transfers.id = :transferId AND internal_transfers.isVoided = 1
          )
    """)
    suspend fun excludeFeeForVoidedTransfer(transferId: String): Int

    /** Hiding is presentation-only and remains available for imported rows. */
    @Query("UPDATE transactions SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    /**
     * General edits are deliberately limited to ordinary, active, non-imported transactions.
     * Financially linked events are changed only by their owning repositories.
     */
    @Query("""
        UPDATE transactions SET
            accountId = :accountId,
            amount = :amount,
            currencyCode = :currencyCode,
            occurredAtEpochMillis = :occurredAtEpochMillis,
            description = :description,
            isExcludedFromTotals = :isExcludedFromTotals,
            isHidden = :isHidden,
            merchantName = :merchantName,
            categoryId = :categoryId
        WHERE id = :id
          AND transferId IS NULL
          AND statementImportEntryId IS NULL
          AND originalTransactionId IS NULL
          AND transactionType IN ('INCOME', 'EXPENSE')
          AND isVoided = 0
    """)
    suspend fun update(
        id: String,
        accountId: String,
        amount: String,
        currencyCode: String,
        occurredAtEpochMillis: Long,
        description: String?,
        isExcludedFromTotals: Boolean,
        isHidden: Boolean,
        merchantName: String?,
        categoryId: String?
    ): Int

    @Query("""
        DELETE FROM transactions
        WHERE id = :id AND transferId IS NULL AND statementImportEntryId IS NULL
          AND transactionType NOT IN ('REFUND', 'ADJUSTMENT')
          AND NOT EXISTS (
              SELECT 1 FROM transactions refunds
              WHERE refunds.originalTransactionId = transactions.id
                AND refunds.transactionType = 'REFUND'
          )
    """)
    suspend fun deleteIndependent(id: String): Int

    @Query("""
        SELECT COUNT(*) FROM transactions
        WHERE merchantName = :merchantName COLLATE NOCASE
          AND transactionType = :transactionType
          AND transferId IS NULL
          AND statementImportEntryId IS NULL
    """)
    suspend fun countMerchantTransactions(merchantName: String, transactionType: TransactionType): Int

    @Query("""
        UPDATE transactions
        SET categoryId = :categoryId
        WHERE merchantName = :merchantName COLLATE NOCASE
          AND transactionType = :transactionType
          AND transferId IS NULL
          AND statementImportEntryId IS NULL
    """)
    suspend fun recategorizeMerchant(
        merchantName: String,
        transactionType: TransactionType,
        categoryId: String
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity)
}
