package com.mizanflow.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mizanflow.data.MonthlyReportRepository
import com.mizanflow.data.BudgetRepository
import com.mizanflow.data.BudgetRepository
import com.mizanflow.data.local.FinanceDatabase

class ReportsViewModelFactory(private val database: FinanceDatabase) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ReportsViewModel::class.java)) {
            return ReportsViewModel(MonthlyReportRepository(database), BudgetRepository(database)) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
