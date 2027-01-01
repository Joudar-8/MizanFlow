package com.mizanflow.domain.reports

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class MonthlyReportEngineTest {
    private val month = YearMonth.of(2026, 12)
    private val zone = ZoneId.of("Europe/Bratislava")
    private fun at(day: Int, hour: Int = 12): Long =
        ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()
    private fun tx(
        id: String,
        type: ReportTransactionType,
        amount: String,
        day: Int,
        currency: String = "EUR",
        category: String? = null,
        original: String? = null,
        excluded: Boolean = false,
        voided: Boolean = false
    ) = ReportTransaction(id, type, BigDecimal(amount), currency, at(day), category, original, excluded, voided)

    @Test
    fun reportsIncomeExpensesAndRefundsSeparatelyAndNetByCurrency() {
        val report = MonthlyReportEngine.calculate(
            month, zone,
            listOf(
                tx("salary", ReportTransactionType.INCOME, "2000", 1),
                tx("food", ReportTransactionType.EXPENSE, "120", 4, category = "groceries"),
                tx("refund", ReportTransactionType.REFUND, "20", 20, original = "food"),
                tx("usd", ReportTransactionType.EXPENSE, "10", 5, "USD")
            ),
            listOf(ReportCategory("groceries", "Groceries", ReportCategoryType.EXPENSE))
        )
        val eur = report.totalsByCurrency.getValue("EUR")
        assertDecimal("2000", eur.income)
        assertDecimal("120", eur.expenses)
        assertDecimal("20", eur.refunds)
        assertDecimal("100", eur.netExpenses)
        assertDecimal("10", report.totalsByCurrency.getValue("USD").netExpenses)
        val groceries = report.categorySpend.single { it.categoryId == "groceries" }
        assertDecimal("100", groceries.netSpend)
    }

    @Test
    fun budgetProgressUsesNetCategorySpendAfterRefunds() {
        val report = MonthlyReportEngine.calculate(
            month,
            zone,
            listOf(
                tx("food", ReportTransactionType.EXPENSE, "120", 4, category = "groceries"),
                tx("refund", ReportTransactionType.REFUND, "20", 20, original = "food")
            ),
            listOf(ReportCategory("groceries", "Groceries", ReportCategoryType.EXPENSE)),
            budgets = listOf(ReportBudget("budget-1", "groceries", "EUR", BigDecimal("90"))),
            availableCurrencies = listOf("EUR", "USD", "EUR")
        )
        val budget = report.budgets.single()
        assertDecimal("100", budget.spentAmount)
        assertDecimal("-10", budget.remainingAmount)
        assertEquals(listOf("EUR", "USD"), report.availableCurrencies)
        assertEquals(listOf("groceries"), report.availableExpenseCategories.map { it.id })
    }

    @Test
    fun excludedAndVoidedRowsAreIgnoredButHiddenRowsRemainEligible() {
        val report = MonthlyReportEngine.calculate(
            month, zone,
            listOf(
                tx("visible", ReportTransactionType.EXPENSE, "10", 2),
                tx("excluded", ReportTransactionType.EXPENSE, "50", 3, excluded = true),
                tx("voided", ReportTransactionType.REFUND, "30", 4, original = "visible", voided = true)
            ),
            emptyList()
        )
        assertDecimal("10", report.totalsByCurrency.getValue("EUR").expenses)
        assertDecimal("0", report.totalsByCurrency.getValue("EUR").refunds)
    }

    @Test
    fun refundReceivedThisMonthUsesOriginalExpenseCategoryEvenWhenExpenseWasEarlier() {
        val original = ReportTransaction(
            "old-expense", ReportTransactionType.EXPENSE, BigDecimal("80"), "EUR",
            ZonedDateTime.of(2026, 11, 20, 12, 0, 0, 0, zone).toInstant().toEpochMilli(),
            categoryId = "housing"
        )
        val refund = tx("new-refund", ReportTransactionType.REFUND, "30", 3, original = "old-expense")
        val report = MonthlyReportEngine.calculate(
            month, zone,
            listOf(original, refund),
            listOf(ReportCategory("housing", "Housing", ReportCategoryType.EXPENSE))
        )
        assertDecimal("0", report.totalsByCurrency.getValue("EUR").expenses)
        assertDecimal("30", report.totalsByCurrency.getValue("EUR").refunds)
        assertDecimal("-30", report.categorySpend.single().netSpend)
        assertEquals("housing", report.categorySpend.single().categoryId)
    }

    @Test
    fun adjustmentsAndTransfersDoNotBecomeIncomeOrExpenses() {
        val report = MonthlyReportEngine.calculate(
            month, zone,
            listOf(
                tx("adjustment", ReportTransactionType.ADJUSTMENT, "40", 3),
                tx("internal", ReportTransactionType.INTERNAL_TRANSFER, "70", 3)
            ),
            emptyList()
        )
        assertEquals(emptyMap<String, MonthlyCurrencyTotals>(), report.totalsByCurrency)
    }

    @Test
    fun transactionsOutsideSelectedLocalMonthAreNotIncluded() {
        val before = ZonedDateTime.of(2026, 11, 30, 23, 59, 0, 0, zone).toInstant().toEpochMilli()
        val after = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        val report = MonthlyReportEngine.calculate(
            month, zone,
            listOf(
                ReportTransaction("before", ReportTransactionType.EXPENSE, BigDecimal("5"), "EUR", before),
                ReportTransaction("after", ReportTransactionType.EXPENSE, BigDecimal("7"), "EUR", after)
            ),
            emptyList()
        )
        assertEquals(emptyMap<String, MonthlyCurrencyTotals>(), report.totalsByCurrency)
    }

    @Test
    fun cashWithdrawalsAreReportedSeparatelyAndNeverAddedToExpenses() {
        val report = MonthlyReportEngine.calculate(
            month = month,
            zoneId = zone,
            transactions = emptyList(),
            categories = emptyList(),
            transfers = listOf(
                ReportTransfer("cash-1", ReportTransferPurpose.CASH_WITHDRAWAL, BigDecimal("80"), "EUR", at(5)),
                ReportTransfer("internal-1", ReportTransferPurpose.INTERNAL_TRANSFER, BigDecimal("25"), "EUR", at(6)),
                ReportTransfer("voided-cash", ReportTransferPurpose.CASH_WITHDRAWAL, BigDecimal("15"), "EUR", at(7), isVoided = true),
                ReportTransfer(
                    "outside-month", ReportTransferPurpose.CASH_WITHDRAWAL, BigDecimal("40"), "EUR",
                    ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
                )
            )
        )

        assertEquals(emptyMap<String, MonthlyCurrencyTotals>(), report.totalsByCurrency)
        assertDecimal("80", report.cashWithdrawalsByCurrency.getValue("EUR"))
    }

    private fun assertDecimal(expected: String, actual: BigDecimal) {
        assertEquals(0, BigDecimal(expected).compareTo(actual))
    }
}
