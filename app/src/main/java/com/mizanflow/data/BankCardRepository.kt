package com.mizanflow.data

import com.mizanflow.data.local.BankCardDao
import com.mizanflow.data.local.BankCardEntity
import kotlinx.coroutines.flow.Flow

class BankCardRepository(private val dao: BankCardDao) {
    fun observeActive(): Flow<List<BankCardEntity>> = dao.observeActiveCards()
    fun observeArchived(): Flow<List<BankCardEntity>> = dao.observeArchivedCards()
    suspend fun add(card: BankCardEntity) = dao.insert(card)
    suspend fun edit(card: BankCardEntity) = dao.update(card)
    suspend fun archive(id: String) = dao.archive(id)
    suspend fun restore(id: String) = dao.restore(id)
}
