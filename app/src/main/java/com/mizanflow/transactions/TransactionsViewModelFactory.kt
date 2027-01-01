package com.mizanflow.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.AdjustmentRepository
import com.mizanflow.data.RefundRepository
import com.mizanflow.data.StatementImportRepository
import com.mizanflow.data.TransactionRepository
import com.mizanflow.data.TransferRepository
import com.mizanflow.data.local.CategoryRepository
import com.mizanflow.data.local.FinanceDatabase

class TransactionsViewModelFactory(
    private val database: FinanceDatabase,
    private val accounts: AccountRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TransactionsViewModel::class.java)) {
            return TransactionsViewModel(
                TransactionRepository(database.transactionDao(), database.accountDao()),
                TransferRepository(database),
                accounts,
                CategoryRepository(database.categoryDao(), database.transactionDao()),
                RefundRepository(database),
                AdjustmentRepository(database),
                StatementImportRepository(database)
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
