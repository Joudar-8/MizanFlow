package com.mizanflow.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.AdjustmentRepository
import com.mizanflow.data.RefundRepository
import com.mizanflow.data.StatementImportRepository
import com.mizanflow.data.StatementImportCommitResult
import com.mizanflow.domain.statementimport.CsvStatementTable
import com.mizanflow.domain.statementimport.StatementColumnMapping
import com.mizanflow.domain.statementimport.StatementImportOptions
import com.mizanflow.domain.statementimport.StatementImportPreview
import com.mizanflow.data.TransactionRepository
import com.mizanflow.data.TransferRepository
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.AdjustmentDirection
import com.mizanflow.data.local.CategoryEntity
import com.mizanflow.data.local.CategoryRepository
import com.mizanflow.data.local.CategoryType
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.StatementImportBatchEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import com.mizanflow.data.local.TransferPurpose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class TransactionsViewModel(
    private val transactions: TransactionRepository,
    private val transfers: TransferRepository,
    accounts: AccountRepository,
    private val categoriesRepository: CategoryRepository,
    private val refunds: RefundRepository,
    private val adjustments: AdjustmentRepository,
    private val statementImports: StatementImportRepository
) : ViewModel() {
    val items: StateFlow<List<TransactionEntity>> =
        transactions.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val hiddenItems: StateFlow<List<TransactionEntity>> =
        transactions.observeHidden().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val transferItems: StateFlow<List<TransferEntity>> =
        transfers.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val hiddenTransferItems: StateFlow<List<TransferEntity>> =
        transfers.observeHidden().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val voidedTransferItems: StateFlow<List<TransferEntity>> =
        transfers.observeVoided().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeAccounts: StateFlow<List<AccountEntity>> =
        accounts.observeActive().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allAccountsForEditing: StateFlow<List<AccountEntity>> =
        combine(accounts.observeActive(), accounts.observeArchived()) { active, archived ->
            (active + archived).distinctBy { it.id }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val statementImportBatches: StateFlow<List<StatementImportBatchEntity>> =
        statementImports.observeBatches().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allCategories: StateFlow<List<CategoryEntity>> =
        categoriesRepository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { categoriesRepository.ensureDefaultCategories() }
    }


    fun previewStatementImport(
        accountId: String,
        table: CsvStatementTable,
        mapping: StatementColumnMapping,
        options: StatementImportOptions,
        onError: (String) -> Unit,
        onSuccess: (StatementImportPreview) -> Unit
    ) {
        viewModelScope.launch {
            runCatching { statementImports.preview(accountId, table, mapping, options) }
                .onSuccess(onSuccess)
                .onFailure { onError(it.message ?: "Could not preview this statement.") }
        }
    }

    fun commitStatementImport(
        accountId: String,
        preview: StatementImportPreview,
        selectedRowNumbers: Set<Int>,
        allowDuplicateRowNumbers: Set<Int>,
        sourceLabel: String?,
        onError: (String) -> Unit,
        onSuccess: (StatementImportCommitResult) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                statementImports.commit(
                    accountId = accountId,
                    preview = preview,
                    selectedRowNumbers = selectedRowNumbers,
                    allowDuplicateRowNumbers = allowDuplicateRowNumbers,
                    sourceLabel = sourceLabel
                )
            }.onSuccess(onSuccess)
                .onFailure { onError(it.message ?: "Could not import this statement.") }
        }
    }


    fun reverseStatementImport(
        batchId: String,
        reason: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching { statementImports.reverse(batchId, reason) }
                .onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not reverse this statement import.") }
        }
    }

    fun addCategory(type: CategoryType, name: String, onError: (String) -> Unit, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching { categoriesRepository.add(type, name) }
                .onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not add category.") }
        }
    }

    fun renameCategory(id: String, name: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { categoriesRepository.rename(id, name) }
                .onFailure { onError(it.message ?: "Could not rename category.") }
        }
    }

    fun archiveCategory(id: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { categoriesRepository.archive(id) }
                .onFailure { onError(it.message ?: "Could not archive category.") }
        }
    }

    fun restoreCategory(id: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { categoriesRepository.restore(id) }
                .onFailure { onError(it.message ?: "Could not restore category.") }
        }
    }

    fun assignCategory(transactionId: String, categoryId: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { categoriesRepository.assignToTransaction(transactionId, categoryId) }
                .onFailure { onError(it.message ?: "Could not assign category.") }
        }
    }

    suspend fun previewMerchantRecategorization(
        merchantName: String,
        transactionType: TransactionType,
        categoryId: String
    ): Int = categoriesRepository.previewMerchantRecategorization(merchantName, transactionType, categoryId)

    fun recategorizeMerchant(
        merchantName: String,
        transactionType: TransactionType,
        categoryId: String,
        onError: (String) -> Unit = {},
        onSuccess: (Int) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                categoriesRepository.recategorizeMerchant(merchantName, transactionType, categoryId)
            }.onSuccess(onSuccess)
                .onFailure { onError(it.message ?: "Could not update merchant transactions.") }
        }
    }

    fun hideTransaction(id: String) = viewModelScope.launch { transactions.setHidden(id, true) }
    fun restoreTransaction(id: String) = viewModelScope.launch { transactions.setHidden(id, false) }

    fun hideTransfer(id: String, hidden: Boolean, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { transfers.setHidden(id, hidden) }
                .onSuccess { updated -> if (!updated) onError("This transfer is no longer available.") }
                .onFailure { onError("Could not update transfer visibility.") }
        }
    }

    fun voidTransfer(id: String, onError: (String) -> Unit = {}, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching { transfers.void(id) }
                .onSuccess { updated ->
                    if (updated) onSuccess() else onError("This transfer has already been cancelled or no longer exists.")
                }
                .onFailure { onError("Could not cancel this transfer. No partial changes were saved.") }
        }
    }
    fun setExcluded(id: String, excluded: Boolean, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { transactions.setExcluded(id, excluded) }
            .onFailure { onError(it.message ?: "Could not update transaction totals status.") }
    }

    fun deleteTransaction(
        id: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching { transactions.delete(id) }
                .onSuccess { deleted ->
                    if (deleted) onSuccess()
                    else onError("This record is protected by a linked transfer or refund and cannot be deleted independently.")
                }
                .onFailure { onError("Could not delete the transaction.") }
        }
    }

    fun editTransaction(
        original: TransactionEntity,
        account: AccountEntity,
        amount: String,
        description: String?,
        merchantName: String?,
        categoryId: String?,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        if (original.transferId != null) {
            onError("Transfer fees cannot be edited independently.")
            return
        }
        if (original.transactionType != TransactionType.INCOME &&
            original.transactionType != TransactionType.EXPENSE
        ) {
            onError("Only income and expense transactions can be edited here.")
            return
        }
        TransactionEditValidator.validateAccountSelection(
            originalAccountId = original.accountId,
            originalCurrencyCode = original.currencyCode,
            selectedAccountId = account.id,
            selectedCurrencyCode = account.currencyCode,
            selectedAccountIsArchived = account.isArchived
        )?.let { onError(it); return }
        TransactionInputValidator.validateAmount(amount, account.currencyCode)?.let { onError(it); return }
        viewModelScope.launch {
            runCatching {
                categoriesRepository.validateCategoryForEdit(
                    transactionType = original.transactionType,
                    categoryId = categoryId,
                    originalCategoryId = original.categoryId
                )
                transactions.edit(
                    original.copy(
                        accountId = account.id,
                        amount = amount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
                        currencyCode = account.currencyCode,
                        description = description?.trim()?.takeIf(String::isNotEmpty),
                        merchantName = merchantName?.trim()?.takeIf(String::isNotEmpty),
                        categoryId = categoryId
                    )
                )
            }.onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not update the transaction.") }
        }
    }


    fun addRefund(
        originalTransactionId: String,
        refundAccount: AccountEntity,
        amount: String,
        description: String?,
        onError: (String) -> Unit,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                refunds.createRefund(
                    originalTransactionId = originalTransactionId,
                    refundAccountId = refundAccount.id,
                    rawAmount = amount,
                    description = description
                )
            }.onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not save the refund.") }
        }
    }

    fun voidRefund(
        refundId: String,
        reason: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching { refunds.voidRefund(refundId, reason) }
                .onSuccess { updated ->
                    if (updated) onSuccess() else onError("This refund was already reversed.")
                }
                .onFailure { onError(it.message ?: "Could not reverse the refund.") }
        }
    }


    fun addAdjustment(
        account: AccountEntity,
        amount: String,
        direction: AdjustmentDirection,
        reason: String,
        description: String?,
        onError: (String) -> Unit,
        onSuccess: () -> Unit = {}
    ) {
        TransactionInputValidator.validateAmount(amount, account.currencyCode)?.let { onError(it); return }
        viewModelScope.launch {
            runCatching {
                adjustments.create(account.id, amount, direction, reason, description)
            }.onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not save the adjustment.") }
        }
    }

    fun voidAdjustment(
        adjustmentId: String,
        reason: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching { adjustments.void(adjustmentId, reason) }
                .onSuccess { updated ->
                    if (updated) onSuccess() else onError("This adjustment was already reversed.")
                }
                .onFailure { onError(it.message ?: "Could not reverse the adjustment.") }
        }
    }

    fun addIncomeOrExpense(
        account: AccountEntity,
        type: TransactionType,
        amount: String,
        description: String?,
        merchantName: String?,
        categoryId: String?,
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
                categoriesRepository.validateCategory(type, categoryId)
                transactions.add(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        accountId = account.id,
                        transactionType = type,
                        amount = amount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
                        currencyCode = account.currencyCode,
                        occurredAtEpochMillis = System.currentTimeMillis(),
                        description = description?.trim()?.takeIf(String::isNotEmpty),
                        merchantName = merchantName?.trim()?.takeIf(String::isNotEmpty),
                        categoryId = categoryId
                    )
                )
            }.onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not save the transaction.") }
        }
    }

    fun addCashWithdrawal(
        source: AccountEntity,
        cashAccount: AccountEntity,
        amount: String,
        feeAmount: String,
        description: String?,
        onError: (String) -> Unit,
        onSuccess: () -> Unit = {}
    ) {
        if (source.accountType.equals("Cash", ignoreCase = true) || !cashAccount.accountType.equals("Cash", ignoreCase = true)) {
            onError("Choose a non-cash source account and a Cash destination account.")
            return
        }
        if (source.currencyCode != cashAccount.currencyCode) {
            onError("Cash withdrawal accounts must use the same currency.")
            return
        }
        TransactionInputValidator.validateTransfer(
            source.id, cashAccount.id, amount, amount,
            source.currencyCode, cashAccount.currencyCode, "1",
            feeAmount, source.currencyCode
        )?.let { onError(it); return }
        val transfer = TransferEntity(
            id = UUID.randomUUID().toString(),
            sourceAccountId = source.id,
            destinationAccountId = cashAccount.id,
            sourceAmount = amount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
            destinationAmount = amount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
            sourceCurrencyCode = source.currencyCode,
            destinationCurrencyCode = cashAccount.currencyCode,
            exchangeRate = "1",
            feeAmount = feeAmount.trim().toBigDecimal().stripTrailingZeros().toPlainString(),
            feeCurrencyCode = source.currencyCode,
            occurredAtEpochMillis = System.currentTimeMillis(),
            description = description?.trim()?.takeIf(String::isNotEmpty),
            purpose = TransferPurpose.CASH_WITHDRAWAL
        )
        viewModelScope.launch {
            runCatching { transfers.create(transfer) }
                .onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Could not save the cash withdrawal. No partial changes were saved.") }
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
