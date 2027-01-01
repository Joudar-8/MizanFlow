package com.mizanflow.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.MonthlyReportRepository
import com.mizanflow.domain.reports.MonthlyReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

sealed interface ReportsUiState {
    data object Loading : ReportsUiState
    data class Ready(val report: MonthlyReport) : ReportsUiState
    data class Error(val message: String) : ReportsUiState
}

class ReportsViewModel(repository: MonthlyReportRepository) : ViewModel() {
    private val selectedMonth = MutableStateFlow(YearMonth.now())
    val uiState: StateFlow<ReportsUiState> = repository.observe(selectedMonth)
        .map<MonthlyReport, ReportsUiState> { ReportsUiState.Ready(it) }
        .catch { emit(ReportsUiState.Error(it.message ?: "Could not load this report.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState.Loading)

    fun previousMonth() { selectedMonth.value = selectedMonth.value.minusMonths(1) }
    fun nextMonth() {
        val current = YearMonth.now()
        if (selectedMonth.value < current) selectedMonth.value = selectedMonth.value.plusMonths(1)
    }
}
