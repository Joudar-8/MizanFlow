package com.mizanflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mizanflow.accounts.AccountsScreen
import com.mizanflow.accounts.AccountsViewModel
import com.mizanflow.accounts.AccountsViewModelFactory
import com.mizanflow.cards.BankCardsScreen
import com.mizanflow.cards.BankCardsViewModel
import com.mizanflow.cards.BankCardsViewModelFactory
import com.mizanflow.data.BankCardRepository
import com.mizanflow.data.AccountRepository
import com.mizanflow.transactions.TransactionsScreen
import com.mizanflow.transactions.TransactionsViewModel
import com.mizanflow.transactions.TransactionsViewModelFactory

class MainActivity : ComponentActivity() {
    private val bankCardsViewModel: BankCardsViewModel by viewModels {
        val database = (application as FinanceApplication).database
        BankCardsViewModelFactory(BankCardRepository(database.bankCardDao()), AccountRepository(database.accountDao()))
    }

    private val transactionsViewModel: TransactionsViewModel by viewModels {
        val database = (application as FinanceApplication).database
        TransactionsViewModelFactory(database, AccountRepository(database.accountDao()))
    }

    private val accountsViewModel: AccountsViewModel by viewModels {
        val database = (application as FinanceApplication).database
        AccountsViewModelFactory(AccountRepository(database.accountDao()))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MizanFlowApp(accountsViewModel, bankCardsViewModel, transactionsViewModel) }
    }
}

private enum class AppDestination(
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    HOME(R.string.nav_home, Icons.Filled.Home),
    ACCOUNTS(R.string.nav_accounts, Icons.Filled.AccountBalanceWallet),
    ACTIVITY(R.string.nav_activity, Icons.Filled.ReceiptLong),
    CARDS(R.string.nav_cards, Icons.Filled.CreditCard),
    REPORTS(R.string.nav_reports, Icons.Filled.BarChart),
    MORE(R.string.nav_more, Icons.Filled.MoreHoriz)
}

@Composable
private fun MizanFlowApp(accountsViewModel: AccountsViewModel, bankCardsViewModel: BankCardsViewModel, transactionsViewModel: TransactionsViewModel) {
    var selectedDestination by rememberSaveable { mutableStateOf(AppDestination.HOME) }

    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        AppDestination.entries.filter { it != AppDestination.CARDS }.forEach { destination ->
                            NavigationBarItem(
                                selected = selectedDestination == destination,
                                onClick = { selectedDestination = destination },
                                icon = { androidx.compose.material3.Icon(destination.icon, contentDescription = null) },
                                label = { Text(stringResource(destination.labelRes)) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                when (selectedDestination) {
                    AppDestination.HOME -> HomeScreen(
                        contentPadding = innerPadding,
                        onViewAccounts = { selectedDestination = AppDestination.ACCOUNTS }
                    )
                    AppDestination.ACCOUNTS -> AccountsScreen(
                        viewModel = accountsViewModel,
                        modifier = Modifier.padding(innerPadding),
                        onViewCards = { selectedDestination = AppDestination.CARDS }
                    )
                    AppDestination.CARDS -> BankCardsScreen(bankCardsViewModel, Modifier.padding(innerPadding))
                    AppDestination.ACTIVITY -> TransactionsScreen(transactionsViewModel, Modifier.padding(innerPadding))
                    AppDestination.REPORTS -> EmptySectionScreen(
                        title = stringResource(R.string.reports_empty_title),
                        description = stringResource(R.string.reports_empty_body),
                        contentPadding = innerPadding
                    )
                    AppDestination.MORE -> EmptySectionScreen(
                        title = stringResource(R.string.nav_more),
                        description = stringResource(R.string.more_placeholder),
                        contentPadding = innerPadding
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    contentPadding: PaddingValues,
    onViewAccounts: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = stringResource(R.string.dashboard_title),
            style = MaterialTheme.typography.headlineMedium
        )
        Card {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.dashboard_empty_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = stringResource(R.string.dashboard_empty_body),
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onViewAccounts) {
                    Text(stringResource(R.string.view_accounts))
                }
            }
        }
    }
}

@Composable
private fun EmptySectionScreen(
    title: String,
    description: String,
    contentPadding: PaddingValues
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(
            text = description,
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
