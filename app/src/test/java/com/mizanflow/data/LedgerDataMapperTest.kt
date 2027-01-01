package com.mizanflow.data

import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.AdjustmentDirection
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal

class LedgerDataMapperTest {
    @Test
    fun mapsRoomAccountsTransactionsAndTransferFeesIntoLedger() {
        val result = LedgerDataMapper.calculate(
            accounts = listOf(
                AccountEntity("bank", "Main", "Bank", "EUR", "100.00"),
                AccountEntity("savings", "Savings", "Savings", "EUR", "20.00", isArchived = true)
            ),
            transactions = listOf(
                TransactionEntity("salary", "bank", TransactionType.INCOME, "50", "EUR", 1L),
                TransactionEntity("groceries", "bank", TransactionType.EXPENSE, "10", "EUR", 2L),
                TransactionEntity("fee", "bank", TransactionType.EXPENSE, "2", "EUR", 3L, "Transfer fee")
            ),
            transfers = listOf(
                TransferEntity(
                    id = "move",
                    sourceAccountId = "bank",
                    destinationAccountId = "savings",
                    sourceAmount = "25",
                    destinationAmount = "25",
                    sourceCurrencyCode = "EUR",
                    destinationCurrencyCode = "EUR",
                    exchangeRate = "1",
                    feeAmount = "2",
                    feeCurrencyCode = "EUR",
                    occurredAtEpochMillis = 3L,
                    isHidden = true
                )
            )
        )

        assertDecimal("113", result.balancesByAccountId.getValue("bank"))
        assertDecimal("45", result.balancesByAccountId.getValue("savings"))
        assertDecimal("50", result.totalsByCurrency.getValue("EUR").income)
        assertDecimal("12", result.totalsByCurrency.getValue("EUR").expenses)
    }

    @Test
    fun mapsExcludedTransferFeeAsExcludedTransactionAndDoesNotChargeItAgain() {
        val result = LedgerDataMapper.calculate(
            accounts = listOf(
                AccountEntity("a", "A", "Bank", "EUR", "100"),
                AccountEntity("b", "B", "Savings", "EUR", "0")
            ),
            transactions = listOf(
                TransactionEntity("transfer-fee-t", "a", TransactionType.EXPENSE, "3", "EUR", 1L, isExcludedFromTotals = true)
            ),
            transfers = listOf(
                TransferEntity("t", "a", "b", "10", "10", "EUR", "EUR", "1", "3", "EUR", 1L, isVoided = true)
            )
        )

        assertDecimal("100", result.balancesByAccountId.getValue("a"))
        assertDecimal("0", result.balancesByAccountId.getValue("b"))
        assertEquals(emptyMap<String, com.mizanflow.domain.ledger.CurrencyTotals>(), result.totalsByCurrency)
    }

    @Test
    fun invalidPersistedDecimalIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            LedgerDataMapper.calculate(
                accounts = listOf(AccountEntity("a", "A", "Bank", "EUR", "not-a-number")),
                transactions = emptyList(),
                transfers = emptyList()
            )
        }
    }


    @Test
    fun hiddenTransactionStillAffectsLedgerAndTotals() {
        val result = LedgerDataMapper.calculate(
            accounts = listOf(AccountEntity("a", "Main", "Bank", "EUR", "100")),
            transactions = listOf(
                TransactionEntity(
                    id = "hidden-expense",
                    accountId = "a",
                    transactionType = TransactionType.EXPENSE,
                    amount = "12.50",
                    currencyCode = "EUR",
                    occurredAtEpochMillis = 1L,
                    isHidden = true
                )
            ),
            transfers = emptyList()
        )

        assertDecimal("87.50", result.balancesByAccountId.getValue("a"))
        assertDecimal("12.50", result.totalsByCurrency.getValue("EUR").expenses)
    }


    @Test
    fun mapsAdjustmentDirectionWithoutCountingItAsIncomeOrExpense() {
        val result = LedgerDataMapper.calculate(
            accounts = listOf(AccountEntity("a", "Main", "Bank", "EUR", "100")),
            transactions = listOf(
                TransactionEntity(
                    id = "credit-adjustment",
                    accountId = "a",
                    transactionType = TransactionType.ADJUSTMENT,
                    amount = "7.50",
                    currencyCode = "EUR",
                    occurredAtEpochMillis = 1L,
                    adjustmentDirection = AdjustmentDirection.CREDIT,
                    adjustmentReason = "Corrected opening balance"
                ),
                TransactionEntity(
                    id = "debit-adjustment",
                    accountId = "a",
                    transactionType = TransactionType.ADJUSTMENT,
                    amount = "2.50",
                    currencyCode = "EUR",
                    occurredAtEpochMillis = 2L,
                    adjustmentDirection = AdjustmentDirection.DEBIT,
                    adjustmentReason = "Corrected cash count"
                )
            ),
            transfers = emptyList()
        )

        assertDecimal("105", result.balancesByAccountId.getValue("a"))
        assertEquals(emptyMap<String, com.mizanflow.domain.ledger.CurrencyTotals>(), result.totalsByCurrency)
    }

    private fun assertDecimal(expected: String, actual: BigDecimal) {
        assertEquals(0, BigDecimal(expected).compareTo(actual))
    }
}
