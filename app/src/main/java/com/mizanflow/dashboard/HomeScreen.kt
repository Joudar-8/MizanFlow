package com.mizanflow.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mizanflow.R
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onViewAccounts: () -> Unit,
    onViewActivity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()

    when (val current = state) {
        HomeUiState.Loading -> Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator()
        }
        HomeUiState.Error -> Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.dashboard_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.dashboard_load_error), style = MaterialTheme.typography.bodyMedium)
        }
        is HomeUiState.Ready -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.dashboard_title),
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            item {
                val balancesByCurrency = current.accounts
                    .groupBy { it.currencyCode }
                    .mapValues { (_, accounts) ->
                        accounts.fold(BigDecimal.ZERO) { total, account -> total.add(account.balance) }
                    }
                    .toSortedMap()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            stringResource(R.string.dashboard_total_balance),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (balancesByCurrency.isEmpty()) {
                            Text(
                                stringResource(R.string.dashboard_no_balances),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            balancesByCurrency.forEach { (currency, balance) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        currency,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        formatMoney(balance, currency),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.dashboard_accounts_heading),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (current.accounts.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(stringResource(R.string.dashboard_empty_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.dashboard_empty_body), style = MaterialTheme.typography.bodyMedium)
                            androidx.compose.material3.TextButton(onClick = onViewAccounts) {
                                Text(stringResource(R.string.view_accounts))
                            }
                        }
                    }
                }
            } else {
                items(current.accounts, key = { it.accountId }) { account ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(account.name, style = MaterialTheme.typography.titleMedium)
                                Text(account.currencyCode, style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                text = formatMoney(account.balance, account.currencyCode),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.recent_transactions),
                        style = MaterialTheme.typography.titleLarge
                    )
                    androidx.compose.material3.TextButton(onClick = onViewActivity) {
                        Text(stringResource(R.string.view_all_activity))
                    }
                }
            }

            if (current.recentActivity.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.no_transactions),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(current.recentActivity, key = { it.id }) { activity ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val typeLabel = when {
                                    activity.isTransferFee -> stringResource(R.string.transfer_fee_label)
                                    activity.type == com.mizanflow.data.local.TransactionType.INCOME -> stringResource(R.string.transaction_type_income)
                                    activity.type == com.mizanflow.data.local.TransactionType.EXPENSE -> stringResource(R.string.transaction_type_expense)
                                    activity.type == com.mizanflow.data.local.TransactionType.INTERNAL_TRANSFER -> stringResource(R.string.internal_transfer)
                                    activity.type == com.mizanflow.data.local.TransactionType.REFUND -> stringResource(R.string.transaction_type_refund)
                                    else -> stringResource(R.string.transaction_type_adjustment)
                                }
                                Text(
                                    text = activity.title.ifBlank { typeLabel },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = listOf(
                                        activity.accountName.ifBlank { stringResource(R.string.account_unavailable) },
                                        typeLabel,
                                        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                                            .format(Date(activity.occurredAtEpochMillis))
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (activity.isExcludedFromTotals) {
                                    Text(
                                        text = stringResource(R.string.excluded_from_totals),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            Text(
                                text = formatMoney(activity.amount, activity.currencyCode),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }

            if (current.summaries.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.dashboard_all_time_summary),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                items(current.summaries, key = { it.currencyCode }) { summary ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(summary.currencyCode, style = MaterialTheme.typography.titleMedium)
                            SummaryRow(
                                label = stringResource(R.string.dashboard_income),
                                value = formatMoney(summary.totals.income, summary.currencyCode)
                            )
                            SummaryRow(
                                label = stringResource(R.string.dashboard_expenses),
                                value = formatMoney(summary.totals.expenses, summary.currencyCode)
                            )
                            SummaryRow(
                                label = stringResource(R.string.dashboard_refunds),
                                value = formatMoney(summary.totals.refunds, summary.currencyCode)
                            )
                            SummaryRow(
                                label = stringResource(R.string.dashboard_net_expenses),
                                value = formatMoney(summary.totals.netExpenses, summary.currencyCode),
                                emphasize = true
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, emphasize: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium
        )
    }
}

private fun formatMoney(amount: BigDecimal, currencyCode: String): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.getDefault())
    formatter.currency = Currency.getInstance(currencyCode)
    formatter.minimumFractionDigits = formatter.currency?.defaultFractionDigits?.coerceAtLeast(0) ?: 2
    formatter.maximumFractionDigits = formatter.minimumFractionDigits
    return formatter.format(amount)
}
