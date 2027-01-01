package com.mizanflow.data

import com.mizanflow.data.local.TransactionDao
import com.mizanflow.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {
    /** Normal activity feed: hidden records are omitted. */
    fun observe(): Flow<List<TransactionEntity>> = dao.observeVisibleTransactions()

    /** Explicit archive view for restoring hidden records. */
    fun observeHidden(): Flow<List<TransactionEntity>> = dao.observeHiddenTransactions()

    suspend fun add(transaction: TransactionEntity) = dao.insert(transaction)
    suspend fun edit(transaction: TransactionEntity) = dao.update(transaction)
    suspend fun setHidden(id: String, hidden: Boolean) = dao.setHidden(id, hidden)
    suspend fun setExcluded(id: String, excluded: Boolean) = dao.setExcluded(id, excluded)
    suspend fun delete(id: String) = dao.delete(id)
}
