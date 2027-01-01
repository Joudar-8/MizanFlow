package com.mizanflow.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import com.mizanflow.data.local.CategoryEntity
import com.mizanflow.data.local.CategoryType

@Composable
fun CategoryManagementDialog(
    categories: List<CategoryEntity>,
    viewModel: TransactionsViewModel,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(CategoryType.EXPENSE) }
    var showArchived by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<CategoryEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val shown = categories.filter { it.type == selectedType && it.isArchived == showArchived }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_management)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selectedType = CategoryType.INCOME }) {
                        Text(stringResource(R.string.income_categories))
                    }
                    OutlinedButton(onClick = { selectedType = CategoryType.EXPENSE }) {
                        Text(stringResource(R.string.expense_categories))
                    }
                }
                OutlinedButton(onClick = { showArchived = !showArchived }) {
                    Text(stringResource(if (showArchived) R.string.hide_archived_categories else R.string.show_archived_categories))
                }
                if (!showArchived) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(stringResource(R.string.category_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = {
                        viewModel.addCategory(selectedType, newName, { error = it }) { newName = ""; error = null }
                    }, enabled = newName.isNotBlank()) {
                        Text(stringResource(R.string.add_category))
                    }
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(shown, key = { it.id }) { category ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(category.localizedName(), style = MaterialTheme.typography.bodyLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (showArchived) {
                                        TextButton(onClick = { viewModel.restoreCategory(category.id) }) {
                                            Text(stringResource(R.string.restore))
                                        }
                                    } else if (!category.isSystem) {
                                        TextButton(onClick = {
                                            renameTarget = category
                                            renameText = category.name
                                        }) { Text(stringResource(R.string.rename)) }
                                        TextButton(onClick = { viewModel.archiveCategory(category.id) }) {
                                            Text(stringResource(R.string.archive))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.save)) } }
    )

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(renameText, { renameText = it }, label = { Text(stringResource(R.string.category_name)) })
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameCategory(target.id, renameText) { error = it }
                    renameTarget = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
fun CategoryEntity.localizedName(): String = when (nameKey) {
    "category_salary" -> stringResource(R.string.category_salary)
    "category_business_income" -> stringResource(R.string.category_business_income)
    "category_freelance" -> stringResource(R.string.category_freelance)
    "category_investment_income" -> stringResource(R.string.category_investment_income)
    "category_rental_income" -> stringResource(R.string.category_rental_income)
    "category_gifts" -> stringResource(R.string.category_gifts)
    "category_other_income" -> stringResource(R.string.category_other_income)
    "category_housing" -> stringResource(R.string.category_housing)
    "category_utilities" -> stringResource(R.string.category_utilities)
    "category_groceries" -> stringResource(R.string.category_groceries)
    "category_dining" -> stringResource(R.string.category_dining)
    "category_transport" -> stringResource(R.string.category_transport)
    "category_fuel" -> stringResource(R.string.category_fuel)
    "category_healthcare" -> stringResource(R.string.category_healthcare)
    "category_education" -> stringResource(R.string.category_education)
    "category_shopping" -> stringResource(R.string.category_shopping)
    "category_entertainment" -> stringResource(R.string.category_entertainment)
    "category_subscriptions" -> stringResource(R.string.category_subscriptions)
    "category_travel" -> stringResource(R.string.category_travel)
    "category_insurance" -> stringResource(R.string.category_insurance)
    "category_personal_care" -> stringResource(R.string.category_personal_care)
    "category_gifts_donations" -> stringResource(R.string.category_gifts_donations)
    "category_fees_charges" -> stringResource(R.string.category_fees_charges)
    "category_other_expenses" -> stringResource(R.string.category_other_expenses)
    else -> name
}
