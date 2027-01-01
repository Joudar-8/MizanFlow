package com.mizanflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id = :id AND transferId IS NULL")
    suspend fun setCategory(id: String, categoryId: String): Int

    @Query("UPDATE transactions SET isExcludedFromTotals = :excluded WHERE id = :id")
    suspend fun setExcluded(id: String, excluded: Boolean)

    @Query("UPDATE transactions SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id AND transferId IS NULL")
    suspend fun deleteIndependent(id: String): Int

    @Query("""
        SELECT COUNT(*) FROM transactions
        WHERE merchantName = :merchantName COLLATE NOCASE
          AND transactionType = :transactionType
          AND transferId IS NULL
    """)
    suspend fun countMerchantTransactions(merchantName: String, transactionType: TransactionType): Int

    @Query("""
        UPDATE transactions
        SET categoryId = :categoryId
        WHERE merchantName = :merchantName COLLATE NOCASE
          AND transactionType = :transactionType
          AND transferId IS NULL
    """)
    suspend fun recategorizeMerchant(
        merchantName: String,
        transactionType: TransactionType,
        categoryId: String
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity)
}
