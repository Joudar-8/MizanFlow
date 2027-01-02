package com.mizanflow.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mizanflow.R
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.CategoryEntity
import com.mizanflow.data.local.CategoryType
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.StatementImportBatchEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import com.mizanflow.data.local.TransferPurpose
import java.text.DateFormat
import java.util.Date

@Composable
fun TransactionsScreen(viewModel: TransactionsViewModel, modifier: Modifier = Modifier) {
    val transactions by viewModel.items.collectAsState()
    val hiddenTransactions by viewModel.hiddenItems.collectAsState()
    val transfers by viewModel.transferItems.collectAsState()
    val hiddenTransfers by viewModel.hiddenTransferItems.collectAsState()
    val voidedTransfers by viewModel.voidedTransferItems.collectAsState()
    val accounts by viewModel.activeAccounts.collectAsState()
    val allAccountsForEditing by viewModel.allAccountsForEditing.collectAsState()
    val categories by viewModel.allCategories.collectAsState()
    val statementBatches by viewModel.statementImportBatches.collectAsState()
    var dialogKind by remember { mutableStateOf<String?>(null) }
    var showCashWithdrawalDialog by remember { mutableStateOf(false) }
    var showMoreActions by remember { mutableStateOf(false) }
    var showArchive by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var editTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showStatementImport by remember { mutableStateOf(false) }
    var showStatementHistory by remember { mutableStateOf(false) }
    var reverseStatementTarget by remember { mutableStateOf<StatementImportBatchEntity?>(null) }
    var reverseStatementReason by remember { mutableStateOf("") }
    var reverseStatementError by remember { mutableStateOf<String?>(null) }
    var reversingStatement by remember { mutableStateOf(false) }
    var bulkTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var voidTarget by remember { mutableStateOf<TransferEntity?>(null) }
    var voidError by remember { mutableStateOf<String?>(null) }
    var voiding by remember { mutableStateOf(false) }
    var refundTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var reverseRefundTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var refundError by remember { mutableStateOf<String?>(null) }
    var reverseRefundReason by remember { mutableStateOf("") }
    var showAdjustmentDialog by remember { mutableStateOf(false) }
    var reverseAdjustmentTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var reverseAdjustmentReason by remember { mutableStateOf("") }
    var adjustmentError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.activity_title), style = MaterialTheme.typography.headlineSmall)
                if (refundError != null && reverseRefundTarget == null) Text(refundError!!, color = MaterialTheme.colorScheme.error)
                if (adjustmentError != null && reverseAdjustmentTarget == null) Text(adjustmentError!!, color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { dialogKind = "INCOME" }, enabled = accounts.isNotEmpty()) { Text(stringResource(R.string.add_income)) }
                    Button(onClick = { dialogKind = "EXPENSE" }, enabled = accounts.isNotEmpty()) { Text(stringResource(R.string.add_expense)) }
                }
                OutlinedButton(onClick = { dialogKind = "TRANSFER" }, enabled = accounts.size >= 2) {
                    Text(stringResource(R.string.add_internal_transfer))
                }
                Box {
                    TextButton(onClick = { showMoreActions = !showMoreActions }) {
                        Text(stringResource(R.string.nav_more))
                    }
                    DropdownMenu(
                        expanded = showMoreActions,
                        onDismissRequest = { showMoreActions = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cash_withdrawal)) },
                            enabled = accounts.any { source -> !source.accountType.equals("Cash", ignoreCase = true) && accounts.any { cash -> cash.accountType.equals("Cash", ignoreCase = true) && cash.currencyCode == source.currencyCode } },
                            onClick = { showMoreActions = false; showCashWithdrawalDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.add_adjustment)) },
                            enabled = accounts.isNotEmpty(),
                            onClick = { showMoreActions = false; adjustmentError = null; showAdjustmentDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.manage_categories)) },
                            onClick = { showMoreActions = false; showCategoryManager = true }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.statement_import_title)) },
                            enabled = accounts.isNotEmpty(),
                            onClick = { showMoreActions = false; showStatementImport = true }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.statement_import_history)) },
                            onClick = { showMoreActions = false; showStatementHistory = !showStatementHistory }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (showArchive) R.string.hide_hidden_activity else R.string.show_hidden_activity)) },
                            onClick = { showMoreActions = false; showArchive = !showArchive }
                        )
                    }
                }
                if (showStatementHistory) {
                    Text(stringResource(R.string.statement_import_history), style = MaterialTheme.typography.titleMedium)
                    if (statementBatches.isEmpty()) {
                        Text(stringResource(R.string.statement_no_import_batches), style = MaterialTheme.typography.bodySmall)
                    }
                    statementBatches.forEach { batch ->
                        StatementImportBatchCard(
                            batch = batch,
                            accountName = allAccountsForEditing.firstOrNull { it.id == batch.accountId }?.name
                                ?: stringResource(R.string.unknown_account),
                            onReverse = {
                                reverseStatementTarget = batch
                                reverseStatementReason = ""
                                reverseStatementError = null
                            }
                        )
                    }
                }
                if (accounts.isEmpty()) Text(stringResource(R.string.transaction_need_account))
            }
        }
        if (showArchive) {
            item { Text(stringResource(R.string.hidden_transactions), style = MaterialTheme.typography.titleMedium) }
            if (hiddenTransactions.isEmpty()) item { Text(stringResource(R.string.no_hidden_transactions)) }
            items(hiddenTransactions, key = { "hidden-${it.id}" }) { item ->
                TransactionCard(
                    item = item,
                    accounts = allAccountsForEditing,
                    hidden = true,
                    onHide = { viewModel.restoreTransaction(item.id) },
                    onExclude = { viewModel.setExcluded(item.id, !item.isExcludedFromTotals) { refundError = it } },
                    onDelete = { deleteError = null; deleteTarget = item },
                    onEdit = { editTarget = item },
                    categories = categories,
                    onBulkCategory = { bulkTarget = item },
                    onRefund = { refundError = null; refundTarget = item },
                    onReverseRefund = { reverseRefundTarget = item; reverseRefundReason = ""; refundError = null },
                    onReverseAdjustment = { reverseAdjustmentTarget = item; reverseAdjustmentReason = ""; adjustmentError = null }
                )
            }
            item { Text(stringResource(R.string.hidden_transfers), style = MaterialTheme.typography.titleMedium) }
            if (hiddenTransfers.isEmpty()) item { Text(stringResource(R.string.no_hidden_transfers)) }
            items(hiddenTransfers, key = { "hidden-transfer-${it.id}" }) { item ->
                TransferCard(
                    item = item,
                    accounts = allAccountsForEditing,
                    hidden = true,
                    onVisibilityChange = { viewModel.hideTransfer(item.id, false) },
                    onVoid = { voidError = null; voidTarget = item }
                )
            }
            item { Text(stringResource(R.string.cancelled_transfers), style = MaterialTheme.typography.titleMedium) }
            if (voidedTransfers.isEmpty()) item { Text(stringResource(R.string.no_cancelled_transfers)) }
            items(voidedTransfers, key = { "voided-transfer-${it.id}" }) { item ->
                TransferCard(item = item, accounts = allAccountsForEditing, voided = true)
            }
        } else {
            item { Text(stringResource(R.string.recent_transactions), style = MaterialTheme.typography.titleMedium) }
            if (transactions.isEmpty()) item { Text(stringResource(R.string.no_transactions)) }
            items(transactions, key = { it.id }) { item ->
                TransactionCard(
                    item = item,
                    accounts = accounts,
                    hidden = false,
                    onHide = { viewModel.hideTransaction(item.id) },
                    onExclude = { viewModel.setExcluded(item.id, !item.isExcludedFromTotals) { refundError = it } },
                    onDelete = { deleteTarget = item },
                    onEdit = { editTarget = item },
                    categories = categories,
                    onBulkCategory = { bulkTarget = item },
                    onRefund = { refundError = null; refundTarget = item },
                    onReverseRefund = { reverseRefundTarget = item; reverseRefundReason = ""; refundError = null },
                    onReverseAdjustment = { reverseAdjustmentTarget = item; reverseAdjustmentReason = ""; adjustmentError = null }
                )
            }
            item { Text(stringResource(R.string.internal_transfers), style = MaterialTheme.typography.titleMedium) }
            if (transfers.isEmpty()) item { Text(stringResource(R.string.no_transfers)) }
            items(transfers, key = { "transfer-${it.id}" }) { item ->
                TransferCard(
                    item = item,
                    accounts = allAccountsForEditing,
                    hidden = false,
                    onVisibilityChange = { viewModel.hideTransfer(item.id, true) },
                    onVoid = { voidError = null; voidTarget = item }
                )
            }
        }
    }

    if (showStatementImport) {
        StatementImportDialog(viewModel, accounts) { showStatementImport = false }
    }


    reverseStatementTarget?.let { batch ->
        AlertDialog(
            onDismissRequest = { if (!reversingStatement) reverseStatementTarget = null },
            title = { Text(stringResource(R.string.statement_reverse_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.statement_reverse_warning))
                    OutlinedTextField(
                        value = reverseStatementReason,
                        onValueChange = { reverseStatementReason = it },
                        label = { Text(stringResource(R.string.statement_reverse_reason)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (reverseStatementError != null) {
                        Text(reverseStatementError!!, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !reversingStatement && reverseStatementReason.trim().length >= 3,
                    onClick = {
                        reversingStatement = true
                        reverseStatementError = null
                        viewModel.reverseStatementImport(
                            batchId = batch.id,
                            reason = reverseStatementReason,
                            onError = { reverseStatementError = it; reversingStatement = false },
                            onSuccess = {
                                reversingStatement = false
                                reverseStatementTarget = null
                            }
                        )
                    }
                ) { Text(stringResource(if (reversingStatement) R.string.saving else R.string.statement_reverse_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { reverseStatementTarget = null }, enabled = !reversingStatement) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    dialogKind?.let { kind ->
        TransactionEntryDialog(
            kind = kind,
            accounts = accounts,
            categories = categories.filter { !it.isArchived && it.type == (if (kind == "INCOME") CategoryType.INCOME else CategoryType.EXPENSE) },
            onDismiss = { dialogKind = null },
            onSave = { account, destination, amount, destinationAmount, rate, fee, description, merchantName, categoryId, onError, onSuccess ->
                if (kind == "TRANSFER") {
                    if (account == null || destination == null) onError("Choose source and destination accounts.")
                    else viewModel.addTransfer(account, destination, amount, destinationAmount, rate, fee, description, onError, onSuccess)
                } else {
                    if (account == null) onError("Choose an account.")
                    else viewModel.addIncomeOrExpense(
                        account,
                        if (kind == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE,
                        amount,
                        description,
                        merchantName,
                        categoryId,
                        onError,
                        onSuccess
                    )
                }
            }
        )
    }

    if (showCashWithdrawalDialog) {
        CashWithdrawalDialog(
            accounts = accounts,
            onDismiss = { showCashWithdrawalDialog = false },
            onSave = { source, cashAccount, amount, fee, description, onError, onSuccess ->
                if (source == null || cashAccount == null) onError("Choose a source account and a Cash account.")
                else viewModel.addCashWithdrawal(source, cashAccount, amount, fee, description, onError, onSuccess)
            }
        )
    }

    editTarget?.let { target ->
        val editableAccounts = allAccountsForEditing.filter {
            it.currencyCode == target.currencyCode &&
                (!it.isArchived || it.id == target.accountId)
        }
        TransactionEditDialog(
            transaction = target,
            accounts = editableAccounts,
            categories = categories.filter { it.type == (if (target.transactionType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE) && (!it.isArchived || it.id == target.categoryId) },
            onDismiss = { editTarget = null },
            onSave = { account, amount, description, merchantName, categoryId, onError, onSuccess ->
                if (account == null) onError("Choose an account.")
                else viewModel.editTransaction(target, account, amount, description, merchantName, categoryId, onError, onSuccess)
            }
        )
    }

    bulkTarget?.let { target ->
        BulkCategoryDialog(
            transaction = target,
            categories = categories.filter { !it.isArchived && it.type == (if (target.transactionType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE) },
            viewModel = viewModel,
            onDismiss = { bulkTarget = null }
        )
    }

    if (showCategoryManager) {
        CategoryManagementDialog(categories, viewModel) { showCategoryManager = false }
    }

    voidTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!voiding) { voidTarget = null; voidError = null } },
            title = { Text(stringResource(R.string.cancel_transfer_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.cancel_transfer_confirmation))
                    if (voidError != null) Text(voidError!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !voiding,
                    onClick = {
                        if (voiding) return@TextButton
                        voiding = true
                        viewModel.voidTransfer(
                            target.id,
                            onError = { voidError = it; voiding = false },
                            onSuccess = { voidTarget = null; voidError = null; voiding = false }
                        )
                    }
                ) { Text(stringResource(if (voiding) R.string.saving else R.string.cancel_transfer)) }
            },
            dismissButton = {
                TextButton(
                    enabled = !voiding,
                    onClick = { voidTarget = null; voidError = null }
                ) { Text(stringResource(R.string.keep_transfer)) }
            }
        )
    }

    refundTarget?.let { target ->
        RefundEntryDialog(
            original = target,
            accounts = accounts.filter { it.currencyCode == target.currencyCode },
            onDismiss = { refundTarget = null },
            onSave = { account, amount, description, onError, onSuccess ->
                if (account == null) onError("Choose an account for the refund.")
                else viewModel.addRefund(target.id, account, amount, description, onError, onSuccess)
            }
        )
    }

    if (showAdjustmentDialog) {
        AdjustmentEntryDialog(
            accounts = accounts,
            onDismiss = { showAdjustmentDialog = false },
            onSave = { account, amount, direction, reason, description, onError, onSuccess ->
                if (account == null) onError("Choose an account for the adjustment.")
                else viewModel.addAdjustment(account, amount, direction, reason, description, onError, onSuccess)
            }
        )
    }

    reverseAdjustmentTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reverseAdjustmentTarget = null; adjustmentError = null },
            title = { Text(stringResource(R.string.reverse_adjustment)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.adjustment_reverse_confirmation))
                    OutlinedTextField(
                        value = reverseAdjustmentReason,
                        onValueChange = { reverseAdjustmentReason = it },
                        label = { Text(stringResource(R.string.adjustment_reversal_reason)) },
                        singleLine = true
                    )
                    if (adjustmentError != null) Text(adjustmentError!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.voidAdjustment(
                        target.id,
                        reverseAdjustmentReason,
                        onError = { adjustmentError = it },
                        onSuccess = { reverseAdjustmentTarget = null; adjustmentError = null }
                    )
                }) { Text(stringResource(R.string.reverse_adjustment)) }
            },
            dismissButton = {
                TextButton(onClick = { reverseAdjustmentTarget = null; adjustmentError = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    reverseRefundTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reverseRefundTarget = null; refundError = null },
            title = { Text(stringResource(R.string.reverse_refund)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.refund_reverse_confirmation))
                    OutlinedTextField(
                        value = reverseRefundReason,
                        onValueChange = { reverseRefundReason = it },
                        label = { Text(stringResource(R.string.refund_reason)) },
                        singleLine = true
                    )
                    if (refundError != null) Text(refundError!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.voidRefund(
                        target.id,
                        reverseRefundReason,
                        onError = { refundError = it },
                        onSuccess = { reverseRefundTarget = null; refundError = null }
                    )
                }) { Text(stringResource(R.string.reverse_refund)) }
            },
            dismissButton = {
                TextButton(onClick = { reverseRefundTarget = null; refundError = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    deleteTarget?.let { target ->
        val isTransferFee = target.transferId != null
        AlertDialog(
            onDismissRequest = { deleteTarget = null; deleteError = null },
            title = { Text(stringResource(R.string.delete_transaction_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(if (isTransferFee) R.string.transfer_fee_delete_blocked else R.string.delete_transaction_confirmation))
                    if (deleteError != null) Text(deleteError!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!isTransferFee) {
                            viewModel.deleteTransaction(
                                target.id,
                                onError = { deleteError = it },
                                onSuccess = { deleteTarget = null; deleteError = null }
                            )
                        }
                    },
                    enabled = !isTransferFee && target.transactionType != TransactionType.REFUND && target.transactionType != TransactionType.ADJUSTMENT
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null; deleteError = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun TransactionCard(
    item: TransactionEntity,
    accounts: List<AccountEntity>,
    hidden: Boolean,
    onHide: () -> Unit,
    onExclude: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    categories: List<CategoryEntity>,
    onBulkCategory: () -> Unit,
    onRefund: () -> Unit,
    onReverseRefund: () -> Unit,
    onReverseAdjustment: () -> Unit
) {
    val account = accounts.firstOrNull { it.id == item.accountId }
    val isTransferFee = item.transferId != null
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                item.description?.takeIf { it.isNotBlank() } ?: when (item.transactionType) {
                    TransactionType.REFUND -> stringResource(R.string.refund)
                    TransactionType.ADJUSTMENT -> stringResource(R.string.adjustment)
                    else -> item.transactionType.name.replace('_', ' ')
                },
                style = MaterialTheme.typography.titleMedium
            )
            val typeLabel = when (item.transactionType) {
                TransactionType.REFUND -> stringResource(R.string.refund)
                TransactionType.ADJUSTMENT -> stringResource(R.string.adjustment)
                else -> item.transactionType.name.replace('_', ' ')
            }
            Text("$typeLabel · ${item.amount} ${item.currencyCode}")
            if (item.transactionType == TransactionType.ADJUSTMENT) {
                Text(
                    stringResource(
                        if (item.adjustmentDirection == com.mizanflow.data.local.AdjustmentDirection.CREDIT) R.string.adjustment_credit
                        else R.string.adjustment_debit
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                item.adjustmentReason?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            item.merchantName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            categories.firstOrNull { it.id == item.categoryId }?.let { Text(it.localizedName(), style = MaterialTheme.typography.bodySmall) }
            if (!item.merchantName.isNullOrBlank() && !isTransferFee) {
                TextButton(onClick = onBulkCategory) { Text(stringResource(R.string.apply_to_all_merchant_transactions)) }
            }
            Text(account?.name ?: stringResource(R.string.account_unavailable), style = MaterialTheme.typography.bodySmall)
            Text(DateFormat.getDateTimeInstance().format(Date(item.occurredAtEpochMillis)), style = MaterialTheme.typography.bodySmall)
            if (item.isVoided) Text(
                stringResource(if (item.transactionType == TransactionType.ADJUSTMENT) R.string.adjustment_reversed else R.string.refund_reversed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
            if (item.originalTransactionId != null) Text(stringResource(R.string.refund_linked_to_expense), style = MaterialTheme.typography.bodySmall)
            item.voidReason?.let {
                Text(stringResource(R.string.reversal_reason_display, it), style = MaterialTheme.typography.bodySmall)
            }
            if (item.isExcludedFromTotals) {
                Text(stringResource(R.string.excluded_from_totals), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit, enabled = !isTransferFee && (item.transactionType == TransactionType.INCOME || item.transactionType == TransactionType.EXPENSE)) {
                    Text(stringResource(R.string.edit))
                }
                TextButton(onClick = onHide) {
                    Text(stringResource(if (hidden) R.string.restore else R.string.hide))
                }
                TextButton(onClick = onExclude, enabled = !isTransferFee && item.transactionType != TransactionType.ADJUSTMENT) {
                    Text(stringResource(if (item.isExcludedFromTotals) R.string.include_in_totals else R.string.exclude_from_totals))
                }
                TextButton(onClick = onDelete, enabled = !isTransferFee && item.transactionType != TransactionType.REFUND && item.transactionType != TransactionType.ADJUSTMENT) {
                    Text(stringResource(R.string.delete))
                }
            }
            if (item.transactionType == TransactionType.EXPENSE && !item.isExcludedFromTotals && !item.isVoided && !isTransferFee) {
                TextButton(onClick = onRefund) { Text(stringResource(R.string.record_refund)) }
            }
            if (item.transactionType == TransactionType.REFUND && !item.isVoided && item.originalTransactionId != null) {
                TextButton(onClick = onReverseRefund) { Text(stringResource(R.string.reverse_refund)) }
            }
            if (item.transactionType == TransactionType.ADJUSTMENT && !item.isVoided && item.adjustmentDirection != null) {
                TextButton(onClick = onReverseAdjustment) { Text(stringResource(R.string.reverse_adjustment)) }
            }
            if (isTransferFee) {
                Text(stringResource(R.string.transfer_fee_delete_blocked), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun TransferCard(
    item: TransferEntity,
    accounts: List<AccountEntity>,
    hidden: Boolean = false,
    voided: Boolean = false,
    onVisibilityChange: () -> Unit = {},
    onVoid: () -> Unit = {}
) {
    val source = accounts.firstOrNull { it.id == item.sourceAccountId }?.name ?: "—"
    val destination = accounts.firstOrNull { it.id == item.destinationAccountId }?.name ?: "—"
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (item.purpose == TransferPurpose.CASH_WITHDRAWAL) {
                    stringResource(R.string.cash_withdrawal) + item.description?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                } else {
                    item.description?.takeIf { it.isNotBlank() } ?: stringResource(R.string.internal_transfer)
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text("${item.sourceAmount} ${item.sourceCurrencyCode} → ${item.destinationAmount} ${item.destinationCurrencyCode}")
            Text("$source → $destination", style = MaterialTheme.typography.bodySmall)
            if (item.feeAmount.toBigDecimalOrNull()?.signum() == 1) Text(stringResource(R.string.transfer_fee, item.feeAmount, item.feeCurrencyCode))
            Text(DateFormat.getDateTimeInstance().format(Date(item.occurredAtEpochMillis)), style = MaterialTheme.typography.bodySmall)
            if (voided) {
                Text(stringResource(R.string.transfer_cancelled), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onVisibilityChange) {
                        Text(stringResource(if (hidden) R.string.restore else R.string.hide))
                    }
                    TextButton(onClick = onVoid) {
                        Text(stringResource(R.string.cancel_transfer))
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionEntryDialog(
    kind: String,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (AccountEntity?, AccountEntity?, String, String, String, String, String?, String?, String?, (String) -> Unit, () -> Unit) -> Unit
) {
    var accountId by remember(kind, accounts) { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var destinationId by remember(kind, accounts) { mutableStateOf(accounts.getOrNull(1)?.id.orEmpty()) }
    var amount by remember(kind) { mutableStateOf("") }
    var destinationAmount by remember(kind) { mutableStateOf("") }
    var rate by remember(kind) { mutableStateOf("1") }
    var fee by remember(kind) { mutableStateOf("0") }
    var description by remember(kind) { mutableStateOf("") }
    var merchantName by remember(kind) { mutableStateOf("") }
    var categoryId by remember(kind) { mutableStateOf("") }
    var error by remember(kind) { mutableStateOf<String?>(null) }
    var saving by remember(kind) { mutableStateOf(false) }
    val source = accounts.firstOrNull { it.id == accountId }
    val destination = accounts.firstOrNull { it.id == destinationId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(when (kind) {
                "INCOME" -> stringResource(R.string.add_income)
                "EXPENSE" -> stringResource(R.string.add_expense)
                else -> stringResource(R.string.add_internal_transfer)
            })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                AccountPicker(stringResource(R.string.account_label), accountId, accounts, { accountId = it })
                if (kind == "TRANSFER") AccountPicker(stringResource(R.string.destination_account), destinationId, accounts.filter { it.id != accountId }, { destinationId = it })
                OutlinedTextField(amount, { amount = it }, label = { Text(if (kind == "TRANSFER") stringResource(R.string.amount_sent) else stringResource(R.string.amount)) }, singleLine = true)
                if (kind == "TRANSFER") {
                    OutlinedTextField(destinationAmount, { destinationAmount = it }, label = { Text(stringResource(R.string.amount_received)) }, singleLine = true)
                    OutlinedTextField(rate, { rate = it }, label = { Text(stringResource(R.string.exchange_rate)) }, singleLine = true)
                    OutlinedTextField(fee, { fee = it }, label = { Text(stringResource(R.string.transfer_fee_amount)) }, singleLine = true)
                    Text(stringResource(R.string.transfer_currency_note), style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.description_optional)) }, singleLine = true)
                if (kind != "TRANSFER") {
                    OutlinedTextField(merchantName, { merchantName = it }, label = { Text(stringResource(R.string.merchant_name_optional)) }, singleLine = true)
                    CategoryPicker(categories, categoryId, { categoryId = it }, stringResource(R.string.category_optional))
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (saving) return@Button
                error = null
                saving = true
                onSave(
                    source, destination, amount, destinationAmount, rate, fee, description,
                    merchantName.takeIf { kind != "TRANSFER" }, categoryId.takeIf { kind != "TRANSFER" && it.isNotBlank() },
                    { message -> error = message; saving = false },
                    { saving = false; onDismiss() }
                )
            }, enabled = !saving && source != null && (kind != "TRANSFER" || destination != null)) {
                Text(stringResource(if (saving) R.string.saving else R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) } }
    )
}


@Composable
private fun CashWithdrawalDialog(
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSave: (AccountEntity?, AccountEntity?, String, String, String?, (String) -> Unit, () -> Unit) -> Unit
) {
    val allCashAccounts = accounts.filter { it.accountType.equals("Cash", ignoreCase = true) }
    val sourceAccounts = accounts.filter { source -> !source.accountType.equals("Cash", ignoreCase = true) && allCashAccounts.any { it.currencyCode == source.currencyCode } }
    var sourceId by remember(accounts) { mutableStateOf(sourceAccounts.firstOrNull()?.id.orEmpty()) }
    var cashId by remember(accounts) {
        val firstSourceCurrency = sourceAccounts.firstOrNull()?.currencyCode
        mutableStateOf(allCashAccounts.firstOrNull { it.currencyCode == firstSourceCurrency }?.id.orEmpty())
    }
    var amount by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf("0") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val source = sourceAccounts.firstOrNull { it.id == sourceId }
    val cashAccounts = allCashAccounts.filter { source == null || it.currencyCode == source.currencyCode }
    val cashAccount = cashAccounts.firstOrNull { it.id == cashId }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.cash_withdrawal)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountPicker(stringResource(R.string.account_label), sourceId, sourceAccounts, { sourceId = it })
                AccountPicker(stringResource(R.string.cash_account), cashId, cashAccounts, { cashId = it })
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.withdrawal_amount)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = fee,
                    onValueChange = { fee = it },
                    label = { Text(stringResource(R.string.withdrawal_fee)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_optional)) },
                    singleLine = true
                )
                Text(stringResource(R.string.cash_withdrawal_note), style = MaterialTheme.typography.bodySmall)
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && source != null && cashAccount != null,
                onClick = {
                    if (saving) return@Button
                    saving = true
                    error = null
                    onSave(
                        source, cashAccount, amount, fee, description,
                        { message -> error = message; saving = false },
                        { saving = false; onDismiss() }
                    )
                }
            ) { Text(stringResource(if (saving) R.string.saving else R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun RefundEntryDialog(
    original: TransactionEntity,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSave: (AccountEntity?, String, String?, (String) -> Unit, () -> Unit) -> Unit
) {
    var accountId by remember(original.id, accounts) { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var amount by remember(original.id) { mutableStateOf("") }
    var description by remember(original.id) { mutableStateOf("") }
    var error by remember(original.id) { mutableStateOf<String?>(null) }
    var saving by remember(original.id) { mutableStateOf(false) }
    val account = accounts.firstOrNull { it.id == accountId }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.record_refund)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.refund_original_expense, original.amount, original.currencyCode))
                AccountPicker(stringResource(R.string.account_label), accountId, accounts, { accountId = it })
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.refund_amount)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_optional)) },
                    singleLine = true
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && account != null,
                onClick = {
                    if (saving) return@Button
                    saving = true
                    error = null
                    onSave(
                        account, amount, description,
                        { message -> error = message; saving = false },
                        { saving = false; onDismiss() }
                    )
                }
            ) { Text(stringResource(if (saving) R.string.saving else R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) }
        }
    )
}


@Composable
private fun AdjustmentEntryDialog(
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSave: (AccountEntity?, String, com.mizanflow.data.local.AdjustmentDirection, String, String?, (String) -> Unit, () -> Unit) -> Unit
) {
    var accountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var amount by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(com.mizanflow.data.local.AdjustmentDirection.CREDIT) }
    var reason by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val account = accounts.firstOrNull { it.id == accountId }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.add_adjustment)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountPicker(stringResource(R.string.account_label), accountId, accounts, { accountId = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (direction == com.mizanflow.data.local.AdjustmentDirection.CREDIT) {
                        Button(onClick = { direction = com.mizanflow.data.local.AdjustmentDirection.CREDIT }, enabled = !saving) {
                            Text(stringResource(R.string.adjustment_credit))
                        }
                    } else {
                        OutlinedButton(onClick = { direction = com.mizanflow.data.local.AdjustmentDirection.CREDIT }, enabled = !saving) {
                            Text(stringResource(R.string.adjustment_credit))
                        }
                    }
                    if (direction == com.mizanflow.data.local.AdjustmentDirection.DEBIT) {
                        Button(onClick = { direction = com.mizanflow.data.local.AdjustmentDirection.DEBIT }, enabled = !saving) {
                            Text(stringResource(R.string.adjustment_debit))
                        }
                    } else {
                        OutlinedButton(onClick = { direction = com.mizanflow.data.local.AdjustmentDirection.DEBIT }, enabled = !saving) {
                            Text(stringResource(R.string.adjustment_debit))
                        }
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.amount)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.adjustment_reason)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_optional)) },
                    singleLine = true
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && account != null && reason.trim().length >= 3,
                onClick = {
                    if (saving) return@Button
                    saving = true
                    error = null
                    onSave(
                        account, amount, direction, reason, description,
                        { message -> error = message; saving = false },
                        { saving = false; onDismiss() }
                    )
                }
            ) { Text(stringResource(if (saving) R.string.saving else R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun TransactionEditDialog(
    transaction: TransactionEntity,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (AccountEntity?, String, String?, String?, String?, (String) -> Unit, () -> Unit) -> Unit
) {
    var accountId by remember(transaction.id) { mutableStateOf(transaction.accountId) }
    var amount by remember(transaction.id) { mutableStateOf(transaction.amount) }
    var description by remember(transaction.id) { mutableStateOf(transaction.description.orEmpty()) }
    var merchantName by remember(transaction.id) { mutableStateOf(transaction.merchantName.orEmpty()) }
    var categoryId by remember(transaction.id) { mutableStateOf(transaction.categoryId.orEmpty()) }
    var error by remember(transaction.id) { mutableStateOf<String?>(null) }
    var saving by remember(transaction.id) { mutableStateOf(false) }
    val account = accounts.firstOrNull { it.id == accountId }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.edit_transaction)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountPicker(stringResource(R.string.account_label), accountId, accounts, { accountId = it })
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.amount)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_optional)) },
                    singleLine = true
                )
                OutlinedTextField(merchantName, { merchantName = it }, label = { Text(stringResource(R.string.merchant_name_optional)) }, singleLine = true)
                CategoryPicker(categories, categoryId, { categoryId = it }, stringResource(R.string.category_optional))
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && account != null,
                onClick = {
                    if (saving) return@Button
                    saving = true
                    error = null
                    onSave(
                        account, amount, description, merchantName, categoryId.takeIf { it.isNotBlank() },
                        { message -> error = message; saving = false },
                        { saving = false; onDismiss() }
                    )
                }
            ) { Text(stringResource(if (saving) R.string.saving else R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun BulkCategoryDialog(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    viewModel: TransactionsViewModel,
    onDismiss: () -> Unit
) {
    var categoryId by remember(transaction.id) { mutableStateOf(transaction.categoryId.orEmpty()) }
    var previewCount by remember(transaction.id) { mutableStateOf<Int?>(null) }
    var error by remember(transaction.id) { mutableStateOf<String?>(null) }
    var loading by remember(transaction.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val merchant = transaction.merchantName.orEmpty()

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text(stringResource(R.string.bulk_category_update)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(merchant, style = MaterialTheme.typography.titleMedium)
                CategoryPicker(categories, categoryId, { categoryId = it; previewCount = null }, stringResource(R.string.category_optional))
                if (previewCount != null) {
                    if (previewCount == 0) Text(stringResource(R.string.no_merchant_transactions))
                    else Text(stringResource(R.string.merchant_transactions_count, previewCount!!))
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    enabled = !loading && categoryId.isNotBlank(),
                    onClick = {
                        loading = true
                        error = null
                        scope.launch {
                            runCatching {
                                viewModel.previewMerchantRecategorization(merchant, transaction.transactionType, categoryId)
                            }.onSuccess { previewCount = it }
                                .onFailure { error = it.message ?: "Could not preview changes." }
                            loading = false
                        }
                    }
                ) { Text(stringResource(R.string.preview_changes)) }
                Button(
                    enabled = !loading && previewCount != null && previewCount!! > 0,
                    onClick = {
                        loading = true
                        viewModel.recategorizeMerchant(
                            merchant, transaction.transactionType, categoryId,
                            onError = { error = it; loading = false },
                            onSuccess = { onDismiss() }
                        )
                    }
                ) { Text(stringResource(R.string.save)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPicker(
    categories: List<CategoryEntity>,
    selectedId: String,
    onSelected: (String) -> Unit,
    label: String
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = categories.firstOrNull { it.id == selectedId }?.localizedName().orEmpty()
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("—") }, onClick = { onSelected(""); expanded = false })
            categories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.localizedName()) },
                    onClick = { onSelected(category.id); expanded = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountPicker(label: String, selectedId: String, accounts: List<AccountEntity>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.id == selectedId }?.let { "${it.name} · ${it.currencyCode}" }.orEmpty()
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(selected, {}, readOnly = true, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor())
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { account ->
                DropdownMenuItem(
                    text = { Text("${account.name} · ${account.currencyCode}") },
                    onClick = { onSelected(account.id); expanded = false }
                )
            }
        }
    }
}


@Composable
private fun StatementImportBatchCard(
    batch: StatementImportBatchEntity,
    accountName: String,
    onReverse: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(batch.sourceLabel ?: stringResource(R.string.statement_unknown_source), style = MaterialTheme.typography.titleSmall)
            Text(accountName, style = MaterialTheme.typography.bodyMedium)
            Text(DateFormat.getDateTimeInstance().format(Date(batch.createdAtEpochMillis)), style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(if (batch.status == "REVERSED") R.string.statement_status_reversed else R.string.statement_status_active),
                color = if (batch.status == "REVERSED") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium
            )
            if (batch.status == "REVERSED") {
                batch.reversalReason?.takeIf { it.isNotBlank() }?.let {
                    Text(stringResource(R.string.statement_reversal_reason_saved, it), style = MaterialTheme.typography.bodySmall)
                }
                batch.reversedAtEpochMillis?.let {
                    Text(DateFormat.getDateTimeInstance().format(Date(it)), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                OutlinedButton(onClick = onReverse) {
                    Text(stringResource(R.string.statement_reverse_batch))
                }
            }
        }
    }
}
