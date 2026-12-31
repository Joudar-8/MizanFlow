package com.mizanflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BankCardDao {
    @Query("SELECT * FROM bank_cards WHERE isArchived = 0 ORDER BY displayName COLLATE NOCASE")
    fun observeActiveCards(): Flow<List<BankCardEntity>>

    @Query("SELECT * FROM bank_cards WHERE isArchived = 1 ORDER BY displayName COLLATE NOCASE")
    fun observeArchivedCards(): Flow<List<BankCardEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(card: BankCardEntity)

    @Update
    suspend fun update(card: BankCardEntity)

    @Query("UPDATE bank_cards SET isArchived = 1 WHERE id = :cardId")
    suspend fun archive(cardId: String)

    @Query("UPDATE bank_cards SET isArchived = 0 WHERE id = :cardId")
    suspend fun restore(cardId: String)
}
