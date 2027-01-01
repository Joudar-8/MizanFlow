package com.mizanflow.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.LedgerRepository
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.domain.ledger.CurrencyTotals
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.math.BigDecimal

data class HomeAccountBalance(
    val accountId: String,
    val name: String,
    val currencyCode: String,
    val balance: BigDecimal
)

data class HomeCurrencySummary(
    val currencyCode: String,
    val totals: CurrencyTotals
)

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(
        val accounts: List<HomeAccountBalance>,
        val summaries: List<HomeCurrencySummary>
    ) : HomeUiState
    data object Error : HomeUiState
}

class HomeViewModel(
    ledgerRepository: LedgerRepository,
    accountRepository: AccountRepository
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = combine(
        ledgerRepository.observe(),
        accountRepository.observeActive()
    ) { ledgerResult, accounts ->
        ledgerResult.fold(
            onSuccess = { ledger ->
                HomeUiState.Ready(
                    accounts = accounts.mapNotNull { account ->
                        ledger.balancesByAccountId[account.id]?.let { balance ->
                            HomeAccountBalance(
                                accountId = account.id,
                                name = account.name,
                                currencyCode = account.currencyCode,
                                balance = balance
                            )
                        }
                    },
                    summaries = ledger.totalsByCurrency
                        .toSortedMap()
                        .map { (currency, totals) -> HomeCurrencySummary(currency, totals) }
                )
            },
            onFailure = { HomeUiState.Error }
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HomeUiState.Loading
    )
}
