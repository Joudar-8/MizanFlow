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
                                    Text(item.categoryName, style = MaterialTheme.typography.titleSmall)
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

private fun formatAmount(amount: BigDecimal, currency: String): String =
    "${amount.stripTrailingZeros().toPlainString()} $currency"
