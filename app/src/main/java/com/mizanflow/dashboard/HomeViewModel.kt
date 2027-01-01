package com.mizanflow.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.LedgerRepository
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.TransactionDao
import com.mizanflow.data.local.TransactionType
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

data class HomeRecentActivity(
    val id: String,
    val title: String,
    val accountName: String,
    val amount: BigDecimal,
    val currencyCode: String,
    val occurredAtEpochMillis: Long,
    val type: TransactionType,
    val isTransferFee: Boolean,
    val isExcludedFromTotals: Boolean
)

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(
        val accounts: List<HomeAccountBalance>,
        val summaries: List<HomeCurrencySummary>,
        val recentActivity: List<HomeRecentActivity>
    ) : HomeUiState
    data object Error : HomeUiState
}

class HomeViewModel(
    ledgerRepository: LedgerRepository,
    accountRepository: AccountRepository,
    transactionDao: TransactionDao
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = combine(
        ledgerRepository.observe(),
        accountRepository.observeActive(),
        accountRepository.observeAll(),
        transactionDao.observeVisibleTransactions()
    ) { ledgerResult, accounts, allAccounts, transactions ->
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
                        .map { (currency, totals) -> HomeCurrencySummary(currency, totals) },
                    recentActivity = transactions.asSequence()
                        .filterNot { it.isVoided }
                        .take(5)
                        .map { transaction ->
                            HomeRecentActivity(
                                id = transaction.id,
                                title = transaction.description?.takeIf { it.isNotBlank() }
                                    ?: transaction.merchantName?.takeIf { it.isNotBlank() }
                                    ?: "",
                                accountName = allAccounts.firstOrNull { it.id == transaction.accountId }?.name.orEmpty(),
                                amount = transaction.amount.toBigDecimal(),
                                currencyCode = transaction.currencyCode,
                                occurredAtEpochMillis = transaction.occurredAtEpochMillis,
                                type = transaction.transactionType,
                                isTransferFee = transaction.transferId != null,
                                isExcludedFromTotals = transaction.isExcludedFromTotals
                            )
                        }.toList()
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
