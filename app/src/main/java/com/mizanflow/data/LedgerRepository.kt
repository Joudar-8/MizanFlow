package com.mizanflow.data

import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.domain.ledger.LedgerResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Observes all persisted financial inputs needed by the ledger.
 * Result is surfaced as a value so malformed legacy data can be shown as an error
 * rather than terminating the screen's collection coroutine.
 */
class LedgerRepository(private val database: FinanceDatabase) {
    fun observe(): Flow<Result<LedgerResult>> = combine(
        database.accountDao().observeAllAccountsForLedger(),
        database.transactionDao().observeTransactions(),
        database.transferDao().observeTransfersForLedger()
    ) { accounts, transactions, transfers ->
        Triple(accounts, transactions, transfers)
    }.map { (accounts, transactions, transfers) ->
        runCatching { LedgerDataMapper.calculate(accounts, transactions, transfers) }
    }
}
