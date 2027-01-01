package com.mizanflow.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.MonthlyReportRepository
import com.mizanflow.data.BudgetRepository
import com.mizanflow.domain.reports.MonthlyReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

sealed interface ReportsUiState {
    data object Loading : ReportsUiState
    data class Ready(val report: MonthlyReport) : ReportsUiState
    data class Error(val message: String) : ReportsUiState
}

class ReportsViewModel(
    repository: MonthlyReportRepository,
    private val budgets: BudgetRepository
) : ViewModel() {
    private val selectedMonth = MutableStateFlow(YearMonth.now())
    val uiState: StateFlow<ReportsUiState> = repository.observe(selectedMonth)
        .map<MonthlyReport, ReportsUiState> { ReportsUiState.Ready(it) }
        .catch { emit(ReportsUiState.Error(it.message ?: "Could not load this report.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState.Loading)

    fun saveBudget(
        categoryId: String,
        currencyCode: String,
        amount: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching { budgets.save(selectedMonth.value.toString(), categoryId, currencyCode, amount) }
                .onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not save this budget.") }
        }
    }

    fun deleteBudget(id: String, onError: (String) -> Unit = {}, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching { budgets.delete(id) }
                .onSuccess { deleted -> if (deleted) onSuccess() else onError("This budget no longer exists.") }
                .onFailure { onError(it.message ?: "Could not delete this budget.") }
        }
    }

    fun previousMonth() { selectedMonth.value = selectedMonth.value.minusMonths(1) }
    fun nextMonth() {
        val current = YearMonth.now()
        if (selectedMonth.value < current) selectedMonth.value = selectedMonth.value.plusMonths(1)
    }
}
