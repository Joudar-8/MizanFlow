package com.mizanflow.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.LedgerRepository
import com.mizanflow.data.local.FinanceDatabase

class HomeViewModelFactory(
    private val database: FinanceDatabase
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(HomeViewModel::class.java))
        return HomeViewModel(
            ledgerRepository = LedgerRepository(database),
            accountRepository = AccountRepository(database.accountDao()),
            transactionDao = database.transactionDao()
        ) as T
    }
}
