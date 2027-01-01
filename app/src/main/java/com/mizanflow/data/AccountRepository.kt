package com.mizanflow.data

import com.mizanflow.data.local.AccountDao
import com.mizanflow.data.local.AccountEntity
import kotlinx.coroutines.flow.Flow

class AccountRepository(private val dao: AccountDao) {
    fun observeActive(): Flow<List<AccountEntity>> = dao.observeActiveAccounts()
    fun observeArchived(): Flow<List<AccountEntity>> = dao.observeArchivedAccounts()\n    fun observeAll(): Flow<List<AccountEntity>> = dao.observeAllAccountsForLedger()
    suspend fun add(account: AccountEntity) = dao.insert(account)
    suspend fun edit(account: AccountEntity) = dao.update(account)
    suspend fun archive(id: String) = dao.archive(id)
    suspend fun restore(id: String) = dao.restore(id)
}
