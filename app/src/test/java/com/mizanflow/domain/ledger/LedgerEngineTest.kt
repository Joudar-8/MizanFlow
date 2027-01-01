package com.mizanflow.domain.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal

class LedgerEngineTest {
    private fun amount(value: String) = BigDecimal(value)
    private fun account(id: String, currency: String = "EUR", opening: String = "0") =
        LedgerAccount(id, currency, amount(opening))

    @Test
    fun incomeAndExpenseChangeBalanceAndAreReportedSeparately() {
        val result = LedgerEngine.calculate(
            listOf(account("cash", opening = "100")),
            listOf(
                LedgerTransaction("i", "cash", TransactionKind.INCOME, amount("50"), "EUR"),
                LedgerTransaction("e", "cash", TransactionKind.EXPENSE, amount("20"), "EUR")
            ),
            emptyList()
        )

        assertDecimal("130", result.balancesByAccountId.getValue("cash"))
        assertDecimal("50", result.totalsByCurrency.getValue("EUR").income)
        assertDecimal("20", result.totalsByCurrency.getValue("EUR").expenses)
        assertDecimal("20", result.totalsByCurrency.getValue("EUR").netExpenses)
    }

    @Test
    fun refundCreditsAccountAndReducesNetExpensesWithoutBecomingIncome() {
        val result = LedgerEngine.calculate(
            listOf(account("card", opening = "10")),
            listOf(LedgerTransaction("r", "card", TransactionKind.REFUND, amount("4"), "EUR")),
            emptyList()
        )

        assertDecimal("14", result.balancesByAccountId.getValue("card"))
        val totals = result.totalsByCurrency.getValue("EUR")
        assertDecimal("0", totals.income)
        assertDecimal("4", totals.refunds)
        assertDecimal("-4", totals.netExpenses)
    }

    @Test
    fun hiddenTransferStillChangesBothAccountBalances() {
        val result = LedgerEngine.calculate(
            listOf(account("a", opening = "100"), account("b", opening = "5")),
            emptyList(),
            listOf(LedgerTransfer("t", "a", "b", amount("30"), amount("30"), "EUR", "EUR", isHidden = true))
        )

        assertDecimal("70", result.balancesByAccountId.getValue("a"))
        assertDecimal("35", result.balancesByAccountId.getValue("b"))
        assertEquals(emptyMap<String, CurrencyTotals>(), result.totalsByCurrency)
    }

    @Test
    fun crossCurrencyTransferKeepsEachAccountInItsOwnCurrency() {
        val result = LedgerEngine.calculate(
            listOf(account("eur", "EUR", "100"), account("iqd", "IQD", "1000")),
            emptyList(),
            listOf(LedgerTransfer("fx", "eur", "iqd", amount("10"), amount("15000"), "EUR", "IQD"))
        )

        assertDecimal("90", result.balancesByAccountId.getValue("eur"))
        assertDecimal("16000", result.balancesByAccountId.getValue("iqd"))
    }

    @Test
    fun voidedTransferHasNoBalanceEffect() {
        val result = LedgerEngine.calculate(
            listOf(account("a", opening = "100"), account("b", opening = "5")),
            emptyList(),
            listOf(LedgerTransfer("t", "a", "b", amount("30"), amount("30"), "EUR", "EUR", isVoided = true))
        )

        assertDecimal("100", result.balancesByAccountId.getValue("a"))
        assertDecimal("5", result.balancesByAccountId.getValue("b"))
    }

    @Test
    fun excludedTransactionDoesNotAffectBalanceOrTotals() {
        val result = LedgerEngine.calculate(
            listOf(account("a", opening = "100")),
            listOf(LedgerTransaction("x", "a", TransactionKind.EXPENSE, amount("25"), "EUR", true)),
            emptyList()
        )

        assertDecimal("100", result.balancesByAccountId.getValue("a"))
        assertEquals(emptyMap<String, CurrencyTotals>(), result.totalsByCurrency)
    }

    @Test
    fun currenciesAreNeverCombinedInTotals() {
        val result = LedgerEngine.calculate(
            listOf(account("eur", "EUR"), account("usd", "USD")),
            listOf(
                LedgerTransaction("e", "eur", TransactionKind.INCOME, amount("10"), "EUR"),
                LedgerTransaction("u", "usd", TransactionKind.INCOME, amount("20"), "USD")
            ),
            emptyList()
        )

        assertDecimal("10", result.totalsByCurrency.getValue("EUR").income)
        assertDecimal("20", result.totalsByCurrency.getValue("USD").income)
    }

    @Test
    fun transactionCurrencyMustMatchAccountCurrency() {
        assertThrows(IllegalArgumentException::class.java) {
            LedgerEngine.calculate(
                listOf(account("a", "EUR")),
                listOf(LedgerTransaction("x", "a", TransactionKind.EXPENSE, amount("1"), "USD")),
                emptyList()
            )
        }
    }

    @Test
    fun adjustmentRequiresExplicitDirectionInsteadOfGuessing() {
        assertThrows(IllegalArgumentException::class.java) {
            LedgerEngine.calculate(
                listOf(account("a")),
                listOf(LedgerTransaction("x", "a", TransactionKind.ADJUSTMENT, amount("1"), "EUR")),
                emptyList()
            )
        }
    }


    @Test
    fun explicitAdjustmentDirectionChangesBalanceWithoutChangingIncomeOrExpenseTotals() {
        val result = LedgerEngine.calculate(
            listOf(account("a", opening = "10")),
            listOf(
                LedgerTransaction(
                    "credit", "a", TransactionKind.ADJUSTMENT, amount("5"), "EUR",
                    adjustmentDirection = LedgerAdjustmentDirection.CREDIT
                ),
                LedgerTransaction(
                    "debit", "a", TransactionKind.ADJUSTMENT, amount("2"), "EUR",
                    adjustmentDirection = LedgerAdjustmentDirection.DEBIT
                )
            ),
            emptyList()
        )

        assertDecimal("13", result.balancesByAccountId.getValue("a"))
        assertEquals(emptyMap<String, CurrencyTotals>(), result.totalsByCurrency)
    }

    @Test
    fun ordinaryTransactionCannotBeInternalTransfer() {
        assertThrows(IllegalArgumentException::class.java) {
            LedgerEngine.calculate(
                listOf(account("a")),
                listOf(LedgerTransaction("x", "a", TransactionKind.INTERNAL_TRANSFER, amount("1"), "EUR")),
                emptyList()
            )
        }
    }



    @Test
    fun voidedAdjustmentDoesNotChangeBalance() {
        val result = LedgerEngine.calculate(
            listOf(account("a", opening = "20")),
            listOf(
                LedgerTransaction(
                    "voided-credit", "a", TransactionKind.ADJUSTMENT, amount("5"), "EUR",
                    isVoided = true,
                    adjustmentDirection = LedgerAdjustmentDirection.CREDIT
                )
            ),
            emptyList()
        )

        assertDecimal("20", result.balancesByAccountId.getValue("a"))
        assertEquals(emptyMap<String, CurrencyTotals>(), result.totalsByCurrency)
    }

    @Test
    fun voidedRefundHasNoBalanceOrTotalsEffect() {
        val result = LedgerEngine.calculate(
            listOf(account("card", opening = "20")),
            listOf(
                LedgerTransaction(
                    "refund", "card", TransactionKind.REFUND, amount("5"), "EUR",
                    isVoided = true
                )
            ),
            emptyList()
        )

        assertDecimal("20", result.balancesByAccountId.getValue("card"))
        assertEquals(emptyMap<String, CurrencyTotals>(), result.totalsByCurrency)
    }

    private fun assertDecimal(expected: String, actual: BigDecimal) {
        assertEquals(0, amount(expected).compareTo(actual))
    }
}
