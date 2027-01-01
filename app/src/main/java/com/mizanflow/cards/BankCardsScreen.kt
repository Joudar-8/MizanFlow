package com.mizanflow.cards

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mizanflow.R
import com.mizanflow.data.local.BankCardEntity

private val cardForms = listOf("PHYSICAL", "VIRTUAL")
private val usageTypes = listOf("DEBIT", "CREDIT", "PREPAID")
private val networks = listOf("VISA", "MASTERCARD", "OTHER")

@Composable
fun BankCardsScreen(viewModel: BankCardsViewModel, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    BackHandler(onBack = onBack)
    val cards by viewModel.activeCards.collectAsState()
    val archived by viewModel.archivedCards.collectAsState()
    val accounts by viewModel.activeAccounts.collectAsState()
    val allAccounts by viewModel.allAccounts.collectAsState()
    var editing by remember { mutableStateOf<BankCardEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back_to_accounts))
                    }
                    Text(stringResource(R.string.cards_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 10.dp))
                }
                Button(onClick = { editing = null; error = null; showForm = true }, enabled = accounts.isNotEmpty()) {
                    Text(stringResource(R.string.add_card))
                }
            }
        }
        if (accounts.isEmpty() && cards.isEmpty()) {
            item { Text(stringResource(R.string.cards_need_account)) }
        } else if (cards.isEmpty()) {
            item { Text(stringResource(R.string.cards_empty)) }
        } else {
            items(cards, key = { it.id }) { card ->
                val accountName = allAccounts.firstOrNull { it.id == card.accountId }?.name ?: stringResource(R.string.account_unavailable)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(card.displayName, style = MaterialTheme.typography.titleMedium)
                        Text("${card.network} · ${card.usageType} · ${card.cardForm}")
                        Text("${card.currencyCode} •••• ${card.lastFour}")
                        Text(stringResource(R.string.linked_account, accountName))
                        card.bankName?.let { Text(it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editing = card; error = null; showForm = true }) { Text(stringResource(R.string.edit)) }
                            TextButton(onClick = { viewModel.archive(card.id) }) { Text(stringResource(R.string.archive)) }
                        }
                    }
                }
            }
        }
        item { OutlinedButton(onClick = { showArchived = !showArchived }) { Text(if (showArchived) stringResource(R.string.hide_archived_cards) else stringResource(R.string.show_archived_cards)) } }
        if (showArchived) {
            items(archived, key = { "archived-${it.id}" }) { card ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text(card.displayName); Text("${card.network} •••• ${card.lastFour}") }
                        TextButton(onClick = { viewModel.restore(card.id) }) { Text(stringResource(R.string.restore)) }
                    }
                }
            }
        }
    }

    if (showForm) {
        CardFormDialog(
            initial = editing,
            accounts = allAccounts.filter { !it.isArchived || it.id == editing?.accountId },
            error = error,
            onDismiss = { showForm = false },
            onSave = { accountId, name, bank, form, usage, network, currency, lastFour, month, year ->
                val validation = BankCardInputValidator.validate(name, form, usage, network, currency, lastFour, month, year)
                if (validation != null) error = validation
                else { viewModel.save(editing, accountId, name, bank, form, usage, network, currency, lastFour, month, year,
                        onError = { error = it },
                        onSuccess = { showForm = false }
                    ) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardFormDialog(
    initial: BankCardEntity?,
    accounts: List<com.mizanflow.data.local.AccountEntity>,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String, String) -> Unit
) {
    var accountId by remember(initial, accounts) { mutableStateOf(initial?.accountId ?: accounts.firstOrNull()?.id.orEmpty()) }
    var name by remember(initial) { mutableStateOf(initial?.displayName.orEmpty()) }
    var bank by remember(initial) { mutableStateOf(initial?.bankName.orEmpty()) }
    var form by remember(initial) { mutableStateOf(initial?.cardForm ?: cardForms.first()) }
    var usage by remember(initial) { mutableStateOf(initial?.usageType ?: usageTypes.first()) }
    var network by remember(initial) { mutableStateOf(initial?.network ?: networks.first()) }
    val selectedCurrency = accounts.firstOrNull { it.id == accountId }?.currencyCode ?: initial?.currencyCode ?: "EUR"
    var lastFour by remember(initial) { mutableStateOf(initial?.lastFour.orEmpty()) }
    var month by remember(initial) { mutableStateOf(initial?.expiryMonth?.toString().orEmpty()) }
    var year by remember(initial) { mutableStateOf(initial?.expiryYear?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) stringResource(R.string.add_card) else stringResource(R.string.edit_card)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                CardDropdown(stringResource(R.string.linked_account_label), accountId, accounts.map { it.id to it.name }, { accountId = it })
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.card_name)) }, singleLine = true)
                OutlinedTextField(bank, { bank = it }, label = { Text(stringResource(R.string.bank_name_optional)) }, singleLine = true)
                CardDropdown(stringResource(R.string.card_form), form, cardForms.map { it to it }, { form = it })
                CardDropdown(stringResource(R.string.card_usage), usage, usageTypes.map { it to it }, { usage = it })
                CardDropdown(stringResource(R.string.card_network), network, networks.map { it to it }, { network = it })
                Text("${stringResource(R.string.currency)}: $selectedCurrency")
                OutlinedTextField(lastFour, { lastFour = it.filter(Char::isDigit).take(4) }, label = { Text(stringResource(R.string.last_four_digits)) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(month, { month = it.filter(Char::isDigit).take(2) }, label = { Text(stringResource(R.string.expiry_month)) }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text(stringResource(R.string.expiry_year)) }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Text(stringResource(R.string.card_security_note), style = MaterialTheme.typography.bodySmall)
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { Button(onClick = { onSave(accountId, name, bank, form, usage, network, selectedCurrency, lastFour, month, year) }, enabled = accounts.isNotEmpty()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardDropdown(label: String, selected: String, options: List<Pair<String, String>>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val shown = options.firstOrNull { it.first == selected }?.second ?: selected
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(shown, {}, readOnly = true, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor())
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, labelText) ->
                DropdownMenuItem(text = { Text(labelText) }, onClick = { onSelected(value); expanded = false })
            }
        }
    }
}
