package com.mizanflow.data

import com.mizanflow.data.local.TransactionDao
import com.mizanflow.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {
    fun observe(): Flow<List<TransactionEntity>> = dao.observeTransactions()
    suspend fun add(transaction: TransactionEntity) = dao.insert(transaction)
}
