package com.mizanflow.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.local.AccountEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID

data class AccountsUiState(
    val activeAccounts: List<AccountEntity> = emptyList(),
    val archivedAccounts: List<AccountEntity> = emptyList(),
    val errorMessage: String? = null
)

class AccountsViewModel(private val repository: AccountRepository) : ViewModel() {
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
        onError: (String) -> Unit
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            onError("Enter an account name.")
            return
        }
        val amount = try {
            BigDecimal(openingBalance.trim())
        } catch (_: NumberFormatException) {
            onError("Enter a valid opening balance.")
            return
        }
        if (amount.scale() > 4) {
            onError("Use no more than 4 decimal places.")
            return
        }
        if (currencyCode !in setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")) {
            onError("Choose a supported currency.")
            return
        }

        val normalized = amount.stripTrailingZeros().toPlainString()
        val account = if (existing == null) {
            AccountEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                accountType = accountType,
                currencyCode = currencyCode,
                openingBalance = normalized
            )
        } else {
            existing.copy(
                name = cleanName,
                accountType = accountType,
                currencyCode = currencyCode,
                openingBalance = normalized
            )
        }

        viewModelScope.launch {
            runCatching {
                if (existing == null) repository.add(account) else repository.edit(account)
            }.onFailure { onError("Could not save this account. Please try again.") }
        }
    }

    fun archive(id: String) {
        viewModelScope.launch { repository.archive(id) }
    }

    fun restore(id: String) {
        viewModelScope.launch { repository.restore(id) }
    }
}
