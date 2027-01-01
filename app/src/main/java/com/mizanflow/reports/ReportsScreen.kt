package com.mizanflow.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mizanflow.R
import com.mizanflow.domain.reports.MonthlyBudgetProgress
import com.mizanflow.domain.reports.MonthlyReport
import java.math.BigDecimal
import java.math.RoundingMode
import androidx.compose.ui.platform.LocalConfiguration
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReportsScreen(viewModel: ReportsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<MonthlyBudgetProgress?>(null) }
    var deleteTargetBudget by remember { mutableStateOf<MonthlyBudgetProgress?>(null) }
    var deleteBudgetError by remember { mutableStateOf<String?>(null) }

    when (val current = state) {
        ReportsUiState.Loading -> Column(modifier.fillMaxSize().padding(24.dp)) { CircularProgressIndicator() }
        is ReportsUiState.Error -> Column(modifier.fillMaxSize().padding(24.dp)) {
            Text(current.message, color = MaterialTheme.colorScheme.error)
        }
        is ReportsUiState.Ready -> {
            val report = current.report
            val reportLocale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = viewModel::previousMonth) {
                            Icon(if (isRtl) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.previous_month))
                        }
                        Text(
                            report.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", reportLocale)),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        IconButton(onClick = viewModel::nextMonth) {
                            Icon(if (isRtl) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.next_month))
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            editingBudget = null
                            showBudgetDialog = true
                        },
                        enabled = report.availableExpenseCategories.isNotEmpty() && report.availableCurrencies.isNotEmpty()
                    ) { Text(stringResource(R.string.add_monthly_budget)) }
                }
                if (report.totalsByCurrency.isEmpty() && report.budgets.isEmpty() && report.cashWithdrawalsByCurrency.isEmpty()) {
                    item { Text(stringResource(R.string.month_report_empty), style = MaterialTheme.typography.bodyMedium) }
                }
                items(report.totalsByCurrency.toList(), key = { it.first }) { (currency, totals) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(currency, style = MaterialTheme.typography.titleMedium)
                            SummaryLine(stringResource(R.string.report_income), totals.income, currency)
                            SummaryLine(stringResource(R.string.report_expenses), totals.expenses, currency)
                            SummaryLine(stringResource(R.string.report_refunds), totals.refunds, currency)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.report_net_expenses), style = MaterialTheme.typography.titleSmall)
                                Text(formatAmount(totals.netExpenses, currency), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
                if (report.cashWithdrawalsByCurrency.isNotEmpty()) {
                    item { Text(stringResource(R.string.report_cash_withdrawals), style = MaterialTheme.typography.titleLarge) }
                    items(report.cashWithdrawalsByCurrency.toList(), key = { "cash-withdrawal-" + it.first }) { (currency, amount) ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(currency, style = MaterialTheme.typography.titleSmall)
                                SummaryLine(stringResource(R.string.report_cash_withdrawal_total), amount, currency)
                            }
                        }
                    }
                }
                if (report.budgets.isNotEmpty()) {
                    item { Text(stringResource(R.string.monthly_budgets), style = MaterialTheme.typography.titleLarge) }
                    items(report.budgets, key = { it.budgetId }) { budget ->
                        BudgetCard(
                            budget = budget,
                            onEdit = {
                                editingBudget = budget
                                showBudgetDialog = true
                            },
                            onDelete = { deleteTargetBudget = budget; deleteBudgetError = null }
                        )
                    }
                }
                if (report.categorySpend.isNotEmpty()) {
                    item { Text(stringResource(R.string.report_by_category), style = MaterialTheme.typography.titleLarge) }
                    items(report.categorySpend, key = { "${it.categoryId ?: "uncategorised"}-${it.currencyCode}" }) { item ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        if (item.categoryId == null) stringResource(R.string.uncategorised)
                                        else categoryDisplayName(item.categoryName, item.categoryNameKey),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(formatAmount(item.netSpend, item.currencyCode), style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    stringResource(
                                        R.string.report_category_detail,
                                        formatAmount(item.expenses, item.currencyCode),
                                        formatAmount(item.refunds, item.currencyCode)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            deleteTargetBudget?.let { target ->
                AlertDialog(
                    onDismissRequest = { deleteTargetBudget = null },
                    title = { Text(stringResource(R.string.delete_budget_title)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.delete_budget_confirmation))
                            if (deleteBudgetError != null) Text(deleteBudgetError!!, color = MaterialTheme.colorScheme.error)
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            viewModel.deleteBudget(
                                target.budgetId,
                                onError = { deleteBudgetError = it },
                                onSuccess = { deleteTargetBudget = null }
                            )
                        }) { Text(stringResource(R.string.delete)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { deleteTargetBudget = null }) { Text(stringResource(R.string.cancel)) }
                    }
                )
            }

            if (showBudgetDialog) {
                BudgetDialog(
                    report = report,
                    existing = editingBudget,
                    onDismiss = { showBudgetDialog = false; editingBudget = null },
                    onSave = { categoryId, currencyCode, amount, onError, onSuccess ->
                        viewModel.saveBudget(
                            categoryId = categoryId,
                            currencyCode = currencyCode,
                            amount = amount,
                            onError = onError,
                            onSuccess = {
                                onSuccess()
                                showBudgetDialog = false
                                editingBudget = null
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun BudgetCard(
    budget: MonthlyBudgetProgress,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val progress = if (budget.limitAmount.signum() > 0) {
        budget.spentAmount.max(BigDecimal.ZERO)
            .divide(budget.limitAmount, 4, RoundingMode.HALF_UP)
            .toFloat().coerceIn(0f, 1f)
    } else 0f
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(categoryDisplayName(budget.categoryName, budget.categoryNameKey), style = MaterialTheme.typography.titleSmall)
                Text(budget.currencyCode, style = MaterialTheme.typography.labelMedium)
            }
            Text(
                stringResource(
                    R.string.budget_spent_of_limit,
                    formatAmount(budget.spentAmount, budget.currencyCode),
                    formatAmount(budget.limitAmount, budget.currencyCode)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
            Text(
                if (budget.remainingAmount.signum() < 0) {
                    stringResource(R.string.budget_over_by, formatAmount(budget.remainingAmount.abs(), budget.currencyCode))
                } else {
                    stringResource(R.string.budget_remaining, formatAmount(budget.remainingAmount, budget.currencyCode))
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (budget.remainingAmount.signum() < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) }
            }
        }
    }
}

@Composable
private fun BudgetDialog(
    report: MonthlyReport,
    existing: MonthlyBudgetProgress?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, (String) -> Unit, () -> Unit) -> Unit
) {
    val categories = report.availableExpenseCategories
    val selectedCategory = categories.firstOrNull { it.id == existing?.categoryId }
        ?: categories.firstOrNull()
    var categoryId by remember(existing?.budgetId, report.month) {
        mutableStateOf(existing?.categoryId ?: selectedCategory?.id.orEmpty())
    }
    var currencyCode by remember(existing?.budgetId, report.month) {
        mutableStateOf(existing?.currencyCode ?: report.availableCurrencies.firstOrNull().orEmpty())
    }
    var amount by remember(existing?.budgetId, report.month) {
        mutableStateOf(existing?.limitAmount?.stripTrailingZeros()?.toPlainString().orEmpty())
    }
    var categoryExpanded by remember { mutableStateOf(false) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val category = categories.firstOrNull { it.id == categoryId }
    val categoryLabel = category?.let { categoryDisplayName(it.name, it.nameKey) }
        ?: existing?.categoryName?.let { categoryDisplayName(it, existing.categoryNameKey) }
        ?: stringResource(R.string.choose_expense_category)

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(if (existing == null) R.string.add_monthly_budget else R.string.edit_monthly_budget)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    TextButton(
                        onClick = { categoryExpanded = true },
                        enabled = existing == null && categories.isNotEmpty()
                    ) { Text(categoryLabel) }
                    DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        categories.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(categoryDisplayName(item.name, item.nameKey)) },
                                onClick = { categoryId = item.id; categoryExpanded = false }
                            )
                        }
                    }
                }
                Box {
                    TextButton(
                        onClick = { currencyExpanded = true },
                        enabled = existing == null && report.availableCurrencies.isNotEmpty()
                    ) { Text(currencyCode.ifBlank { stringResource(R.string.choose_budget_currency) }) }
                    DropdownMenu(expanded = currencyExpanded, onDismissRequest = { currencyExpanded = false }) {
                        report.availableCurrencies.forEach { item ->
                            DropdownMenuItem(text = { Text(item) }, onClick = { currencyCode = item; currencyExpanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; localError = null },
                    label = { Text(stringResource(R.string.budget_limit_amount)) },
                    singleLine = true,
                    enabled = !saving
                )
                if (localError != null) Text(localError!!, color = MaterialTheme.colorScheme.error)
                if (categories.isEmpty() && existing == null) {
                    Text(stringResource(R.string.no_expense_categories_for_budget))
                }
                if (report.availableCurrencies.isEmpty() && existing == null) {
                    Text(stringResource(R.string.no_accounts_for_budget_currency))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && categoryId.isNotBlank() && currencyCode.isNotBlank() && amount.isNotBlank(),
                onClick = {
                    saving = true
                    localError = null
                    onSave(
                        categoryId,
                        currencyCode,
                        amount,
                        { message -> localError = message; saving = false },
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
private fun SummaryLine(label: String, amount: BigDecimal, currency: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(formatAmount(amount, currency), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun categoryDisplayName(name: String, nameKey: String?): String = when (nameKey) {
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

@Composable
private fun formatAmount(amount: BigDecimal, currency: String): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return formatReportAmount(amount, currency, locale)
}
