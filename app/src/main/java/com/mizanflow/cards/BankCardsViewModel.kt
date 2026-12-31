package com.mizanflow.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.BankCardRepository
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.BankCardEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class BankCardsViewModel(
    private val repository: BankCardRepository,
    accounts: kotlinx.coroutines.flow.Flow<List<AccountEntity>>
) : ViewModel() {
    val activeCards: StateFlow<List<BankCardEntity>> =
        repository.observeActive().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val archivedCards: StateFlow<List<BankCardEntity>> =
        repository.observeArchived().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeAccounts: StateFlow<List<AccountEntity>> =
        accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(
        existing: BankCardEntity?, accountId: String, displayName: String, bankName: String?,
        cardForm: String, usageType: String, network: String, currencyCode: String,
        lastFour: String, expiryMonth: String, expiryYear: String, onError: (String) -> Unit
    ) {
        BankCardInputValidator.validate(displayName, cardForm, usageType, network, currencyCode, lastFour, expiryMonth, expiryYear)
            ?.let { onError(it); return }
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
                .onFailure { onError("Could not save this card. Check that its linked account still exists.") }
        }
    }

    fun archive(id: String) { viewModelScope.launch { repository.archive(id) } }
    fun restore(id: String) { viewModelScope.launch { repository.restore(id) } }
}
