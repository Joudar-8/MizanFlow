package com.mizanflow.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.LedgerRepository
import com.mizanflow.data.local.AccountEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.math.BigDecimal

class AccountsViewModel(
    private val repository: AccountRepository,
    ledgerRepository: LedgerRepository
) : ViewModel() {
    /** Null means the ledger could not be calculated; never substitute the opening balance. */
    val balancesByAccountId: StateFlow<Map<String, BigDecimal>?> =
        ledgerRepository.observe().map { result -> result.getOrNull()?.balancesByAccountId }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val activeAccounts: StateFlow<List<AccountEntity>> =
        repository.observeActive().stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )

    val archivedAccounts: StateFlow<List<AccountEntity>> =
        repository.observeArchived().stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )

    fun save(
        existing: AccountEntity?,
        name: String,
        accountType: String,
        currencyCode: String,
        openingBalance: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit = {}
    ) {
        AccountInputValidator.validate(
            name, accountType, currencyCode, openingBalance,
            originalCurrencyCode = existing?.currencyCode
        )?.let {
            onError(it)
            return
        }

        val normalized = AccountInputValidator.normalizeAmount(openingBalance)
        val account = if (existing == null) {
            AccountEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                accountType = accountType,
                currencyCode = currencyCode,
                openingBalance = normalized
            )
        } else {
            existing.copy(
                name = name.trim(),
                accountType = accountType,
                currencyCode = existing.currencyCode,
                openingBalance = normalized
            )
        }

        viewModelScope.launch {
            runCatching {
                if (existing == null) repository.add(account) else repository.edit(account)
            }.onSuccess { onSuccess() }.onFailure { onError("Could not save this account. Please try again.") }
        }
    }

    fun archive(id: String) {
        viewModelScope.launch { repository.archive(id) }
    }

    fun restore(id: String) {
        viewModelScope.launch { repository.restore(id) }
    }
}
