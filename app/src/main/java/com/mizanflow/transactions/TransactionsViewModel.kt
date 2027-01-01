package com.mizanflow.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.TransactionRepository
import com.mizanflow.data.TransferRepository
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class TransactionsViewModel(
    private val transactions: TransactionRepository,
    private val transfers: TransferRepository,
    accounts: AccountRepository
) : ViewModel() {
    val items: StateFlow<List<TransactionEntity>> =
        transactions.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val hiddenItems: StateFlow<List<TransactionEntity>> =
        transactions.observeHidden().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val transferItems: StateFlow<List<TransferEntity>> =
        transfers.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeAccounts: StateFlow<List<AccountEntity>> =
        accounts.observeActive().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun hideTransaction(id: String) = viewModelScope.launch { transactions.setHidden(id, true) }
    fun restoreTransaction(id: String) = viewModelScope.launch { transactions.setHidden(id, false) }
    fun setExcluded(id: String, excluded: Boolean) = viewModelScope.launch {
        transactions.setExcluded(id, excluded)
    }

    /**
     * Transfer fees are represented by deterministic IDs and are owned by their
     * parent transfer. They must not be deleted independently.
     */
    fun deleteTransaction(id: String, onError: (String) -> Unit = {}) {
        if (id.startsWith("transfer-fee-")) {
            onError("Transfer fees are linked to their transfer and cannot be deleted separately.")
            return
        }
        viewModelScope.launch {
            runCatching { transactions.delete(id) }
                .onFailure { onError("Could not delete the transaction.") }
        }
    }

    fun addIncomeOrExpense(
        account: AccountEntity, type: TransactionType, amount: String, description: String?,
        onError: (String) -> Unit,
        onSuccess: () -> Unit = {}
    ) {
        if (type != TransactionType.INCOME && type != TransactionType.EXPENSE) {
            onError("Choose income or expense.")
            return
        }
        TransactionInputValidator.validateAmount(amount, account.currencyCode)?.let { onError(it); return }
        viewModelScope.launch {
            runCatching {
                transactions.add(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        accountId = account.id,
                        transactionType = type,
                        amount = amount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
                        currencyCode = account.currencyCode,
                        occurredAtEpochMillis = System.currentTimeMillis(),
                        description = description?.trim()?.takeIf(String::isNotEmpty)
                    )
                )
            }.onSuccess { onSuccess() }
                .onFailure { onError("Could not save the transaction.") }
        }
    }

    fun addTransfer(
        source: AccountEntity, destination: AccountEntity,
        sourceAmount: String, destinationAmount: String, exchangeRate: String,
        feeAmount: String, description: String?, onError: (String) -> Unit,
        onSuccess: () -> Unit = {}
    ) {
        TransactionInputValidator.validateTransfer(
            source.id, destination.id, sourceAmount, destinationAmount,
            source.currencyCode, destination.currencyCode, exchangeRate,
            feeAmount, source.currencyCode
        )?.let { onError(it); return }
        val rate = exchangeRate.trim().toBigDecimal().stripTrailingZeros().toPlainString()
        val transfer = TransferEntity(
            id = UUID.randomUUID().toString(),
            sourceAccountId = source.id,
            destinationAccountId = destination.id,
            sourceAmount = sourceAmount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
            destinationAmount = destinationAmount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
            sourceCurrencyCode = source.currencyCode,
            destinationCurrencyCode = destination.currencyCode,
            exchangeRate = rate,
            feeAmount = feeAmount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
            feeCurrencyCode = source.currencyCode,
            occurredAtEpochMillis = System.currentTimeMillis(),
            description = description?.trim()?.takeIf(String::isNotEmpty)
        )
        viewModelScope.launch {
            runCatching { transfers.create(transfer) }
                .onSuccess { onSuccess() }
                .onFailure { onError("Could not save the transfer. No partial transfer was saved.") }
        }
    }
}
