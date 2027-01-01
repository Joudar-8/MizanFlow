package com.mizanflow.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.BankCardRepository
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.BankCardEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class BankCardsViewModel(
    private val repository: BankCardRepository,
    accounts: Flow<List<AccountEntity>>
) : ViewModel() {
    val allAccounts: StateFlow<List<AccountEntity>> =
        accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeAccounts: StateFlow<List<AccountEntity>> =
        allAccounts.map { list -> list.filterNot { it.isArchived } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeCards: StateFlow<List<BankCardEntity>> =
        repository.observeActive().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val archivedCards: StateFlow<List<BankCardEntity>> =
        repository.observeArchived().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(
        existing: BankCardEntity?, accountId: String, displayName: String, bankName: String?,
        cardForm: String, usageType: String, network: String, currencyCode: String,
        lastFour: String, expiryMonth: String, expiryYear: String, onError: (String) -> Unit,
        onSuccess: () -> Unit = {}
    ) {
        BankCardInputValidator.validate(displayName, cardForm, usageType, network, currencyCode, lastFour, expiryMonth, expiryYear)
            ?.let { onError(it); return }

        val linkedAccount = allAccounts.value.firstOrNull { it.id == accountId }
        if (linkedAccount == null) {
            onError("Choose an existing account for this card.")
            return
        }
        BankCardInputValidator.validateLinkedAccountCurrency(currencyCode, linkedAccount.currencyCode)?.let {
            onError(it)
            return
        }
        if (linkedAccount.isArchived && existing?.accountId != accountId) {
            onError("A new card must be linked to an active account.")
            return
        }

        val card = BankCardEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            accountId = accountId,
            displayName = displayName.trim(),
            bankName = bankName?.trim()?.takeIf(String::isNotEmpty),
            cardForm = cardForm,
            usageType = usageType,
            network = network,
            currencyCode = currencyCode,
            lastFour = lastFour,
            expiryMonth = expiryMonth.toIntOrNull(),
            expiryYear = expiryYear.toIntOrNull(),
            status = existing?.status ?: "ACTIVE",
            isArchived = existing?.isArchived ?: false
        )
        viewModelScope.launch {
            runCatching { if (existing == null) repository.add(card) else repository.edit(card) }
                .onSuccess { onSuccess() }
                .onFailure { onError("Could not save this card. Check that its linked account still exists.") }
        }
    }

    fun archive(id: String) { viewModelScope.launch { repository.archive(id) } }
    fun restore(id: String) { viewModelScope.launch { repository.restore(id) } }
}
