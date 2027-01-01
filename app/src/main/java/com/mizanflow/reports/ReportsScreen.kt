package com.mizanflow.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mizanflow.R
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReportsScreen(viewModel: ReportsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    when (val current = state) {
        ReportsUiState.Loading -> Column(modifier.fillMaxSize().padding(24.dp)) { CircularProgressIndicator() }
        is ReportsUiState.Error -> Column(modifier.fillMaxSize().padding(24.dp)) { Text(current.message, color = MaterialTheme.colorScheme.error) }
        is ReportsUiState.Ready -> {
            val report = current.report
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
                            Icon(Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.previous_month))
                        }
                        Text(
                            report.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        IconButton(onClick = viewModel::nextMonth) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.next_month))
                        }
                    }
                }
                if (report.totalsByCurrency.isEmpty()) {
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
                if (report.categorySpend.isNotEmpty()) {
                    item { Text(stringResource(R.string.report_by_category), style = MaterialTheme.typography.titleLarge) }
                    items(report.categorySpend, key = { "${it.categoryId ?: "uncategorised"}-${it.currencyCode}" }) { item ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(if (item.categoryId == null) stringResource(R.string.uncategorised) else categoryDisplayName(item.categoryName, item.categoryNameKey), style = MaterialTheme.typography.titleSmall)
                                    Text(formatAmount(item.netSpend, item.currencyCode), style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    stringResource(R.string.report_category_detail,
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
        }
    }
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

private fun formatAmount(amount: BigDecimal, currency: String): String =
    "${amount.stripTrailingZeros().toPlainString()} $currency"
