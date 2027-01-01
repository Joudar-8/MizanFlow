package com.mizanflow.accounts

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mizanflow.R
import com.mizanflow.data.local.AccountEntity

private val accountTypes = listOf("Bank", "Cash", "Credit Card", "Debit Card", "Savings", "E-wallet", "Other")
private val currencies = listOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")

@Composable
fun AccountsScreen(viewModel: AccountsViewModel, modifier: Modifier = Modifier, onViewCards: () -> Unit = {}) {
    val accounts by viewModel.activeAccounts.collectAsState()
    val archived by viewModel.archivedAccounts.collectAsState()
    val balances by viewModel.balancesByAccountId.collectAsState()
    var editing by remember { mutableStateOf<AccountEntity?>(null) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.accounts_title), style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onViewCards) { Text(stringResource(R.string.nav_cards)) }
                    Button(onClick = { editing = null; error = null; showForm = true }) {
                        Text(stringResource(R.string.add_account))
                    }
                }
            }
        }

        if (accounts.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.accounts_empty_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            items(accounts, key = { "active-${it.id}" }) { account ->
                AccountCard(
                    account = account,
                    currentBalance = balances?.get(account.id),
                    onEdit = { editing = account; error = null; showForm = true },
                    onArchive = { viewModel.archive(account.id) }
                )
            }
        }

        item {
            OutlinedButton(onClick = { showArchived = !showArchived }) {
                Text(if (showArchived) stringResource(R.string.hide_archived) else stringResource(R.string.show_archived))
            }
        }

        if (showArchived) {
            if (archived.isEmpty()) {
                item { Text(stringResource(R.string.no_archived_accounts)) }
            } else {
                items(archived, key = { "archived-${it.id}" }) { account ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(account.name, style = MaterialTheme.typography.titleMedium)
                                Text("${account.accountType} · ${account.currencyCode}")
                                Text(
                                    balances?.get(account.id)?.let { stringResource(R.string.current_balance, it.stripTrailingZeros().toPlainString(), account.currencyCode) }
                                        ?: stringResource(R.string.balance_unavailable),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            TextButton(onClick = { viewModel.restore(account.id) }) {
                                Text(stringResource(R.string.restore))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        AccountFormDialog(
            initial = editing,
            error = error,
            onDismiss = { showForm = false },
            onSave = { name, type, currency, balance ->
                val validationError = AccountInputValidator.validate(name, type, currency, balance, editing?.currencyCode)
                if (validationError != null) {
                    error = validationError
                } else {
                    viewModel.save(editing, name, type, currency, balance,
                        onError = { error = it },
                        onSuccess = { showForm = false }
                    )
                }
            }
        )
    }
}

@Composable
private fun AccountCard(
    account: AccountEntity,
    currentBalance: java.math.BigDecimal?,
    onEdit: () -> Unit,
    onArchive: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(account.name, style = MaterialTheme.typography.titleMedium)
            Text("${account.accountType} · ${account.currencyCode}")
            Text(
                currentBalance?.let { stringResource(R.string.current_balance, it.stripTrailingZeros().toPlainString(), account.currencyCode) }
                    ?: stringResource(R.string.balance_unavailable),
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
                TextButton(onClick = onArchive) { Text(stringResource(R.string.archive)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountFormDialog(
    initial: AccountEntity?,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var type by remember(initial) { mutableStateOf(initial?.accountType ?: accountTypes.first()) }
    var currency by remember(initial) { mutableStateOf(initial?.currencyCode ?: "EUR") }
    var balance by remember(initial) { mutableStateOf(initial?.openingBalance ?: "0.00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) stringResource(R.string.add_account) else stringResource(R.string.edit_account)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(stringResource(R.string.account_name)) },
                    singleLine = true
                )
                SimpleDropdown(
                    label = stringResource(R.string.account_type),
                    selected = type,
                    options = accountTypes,
                    onSelected = { type = it }
                )
                SimpleDropdown(
                    label = stringResource(R.string.currency),
                    selected = currency,
                    options = currencies,
                    onSelected = { currency = it }
                )
                OutlinedTextField(
                    value = balance, onValueChange = { balance = it },
                    label = { Text(stringResource(R.string.opening_balance_label)) },
                    singleLine = true
                )
                if (error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, type, currency, balance) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = { onSelected(option); expanded = false }
                )
            }
        }
    }
}
