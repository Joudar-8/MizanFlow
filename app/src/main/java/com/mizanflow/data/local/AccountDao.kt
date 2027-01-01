package com.mizanflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY name COLLATE NOCASE")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isArchived = 1 ORDER BY name COLLATE NOCASE")
    fun observeArchivedAccounts(): Flow<List<AccountEntity>>

    /** Includes archived accounts so historical transactions retain their ledger balance. */
    @Query("SELECT * FROM accounts ORDER BY name COLLATE NOCASE")
    fun observeAllAccountsForLedger(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :accountId LIMIT 1")
    suspend fun findById(accountId: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET isArchived = 1 WHERE id = :accountId")
    suspend fun archive(accountId: String)

    @Query("UPDATE accounts SET isArchived = 0 WHERE id = :accountId")
    suspend fun restore(accountId: String)
}
