package com.mizanflow.domain.reports

import java.math.BigDecimal
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

enum class ReportTransactionType { INCOME, EXPENSE, REFUND, ADJUSTMENT, INTERNAL_TRANSFER }
enum class ReportCategoryType { INCOME, EXPENSE }

data class ReportTransaction(
    val id: String,
    val type: ReportTransactionType,
    val amount: BigDecimal,
    val currencyCode: String,
    val occurredAtEpochMillis: Long,
    val categoryId: String? = null,
    val originalTransactionId: String? = null,
    val isExcluded: Boolean = false,
    val isVoided: Boolean = false
)

data class ReportCategory(val id: String, val name: String, val type: ReportCategoryType, val nameKey: String? = null)

data class MonthlyCurrencyTotals(
    val income: BigDecimal = BigDecimal.ZERO,
    val expenses: BigDecimal = BigDecimal.ZERO,
    val refunds: BigDecimal = BigDecimal.ZERO
) {
    val netExpenses: BigDecimal get() = expenses.subtract(refunds)
}

data class MonthlyCategorySpend(
    val categoryId: String?,
    val categoryName: String,
    val categoryNameKey: String?,
    val currencyCode: String,
    val expenses: BigDecimal,
    val refunds: BigDecimal
) {
    val netSpend: BigDecimal get() = expenses.subtract(refunds)
}

data class MonthlyReport(
    val month: YearMonth,
    val totalsByCurrency: Map<String, MonthlyCurrencyTotals>,
    val categorySpend: List<MonthlyCategorySpend>
)

object MonthlyReportEngine {
    fun calculate(
        month: YearMonth,
        zoneId: ZoneId,
        transactions: List<ReportTransaction>,
        categories: List<ReportCategory>
    ): MonthlyReport {
        val start = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val transactionsById = transactions.associateBy { it.id }
        val categoryById = categories.associateBy { it.id }
        val totals = mutableMapOf<String, MonthlyCurrencyTotals>()
        data class CategoryKey(val id: String?, val currency: String)
        data class MutableSpend(var expenses: BigDecimal = BigDecimal.ZERO, var refunds: BigDecimal = BigDecimal.ZERO)
        val spend = mutableMapOf<CategoryKey, MutableSpend>()

        transactions.forEach { transaction ->
            require(transaction.id.isNotBlank()) { "Transaction ID cannot be blank." }
            require(transaction.amount.signum() > 0) { "Transaction amounts must be positive." }
            require(transaction.currencyCode.length == 3 && transaction.currencyCode.all { it in 'A'..'Z' }) {
                "Invalid transaction currency: ${transaction.currencyCode}"
            }
            if (transaction.isExcluded || transaction.isVoided ||
                transaction.occurredAtEpochMillis < start || transaction.occurredAtEpochMillis >= end
            ) return@forEach

            when (transaction.type) {
                ReportTransactionType.INCOME -> {
                    val current = totals[transaction.currencyCode] ?: MonthlyCurrencyTotals()
                    totals[transaction.currencyCode] = current.copy(income = current.income.add(transaction.amount))
                }
                ReportTransactionType.EXPENSE -> {
                    val current = totals[transaction.currencyCode] ?: MonthlyCurrencyTotals()
                    totals[transaction.currencyCode] = current.copy(expenses = current.expenses.add(transaction.amount))
                    val key = CategoryKey(transaction.categoryId, transaction.currencyCode)
                    val bucket = spend.getOrPut(key) { MutableSpend() }
                    bucket.expenses = bucket.expenses.add(transaction.amount)
                }
                ReportTransactionType.REFUND -> {
                    val current = totals[transaction.currencyCode] ?: MonthlyCurrencyTotals()
                    totals[transaction.currencyCode] = current.copy(refunds = current.refunds.add(transaction.amount))
                    val original = transaction.originalTransactionId?.let(transactionsById::get)
                    val categoryId = original?.categoryId
                    val key = CategoryKey(categoryId, transaction.currencyCode)
                    val bucket = spend.getOrPut(key) { MutableSpend() }
                    bucket.refunds = bucket.refunds.add(transaction.amount)
                }
                ReportTransactionType.ADJUSTMENT, ReportTransactionType.INTERNAL_TRANSFER -> Unit
            }
        }

        val categorySpend = spend.map { (key, value) ->
            val category = key.id?.let(categoryById::get)
            MonthlyCategorySpend(
                categoryId = key.id,
                categoryName = category?.name ?: "Uncategorised",
                categoryNameKey = category?.nameKey,
                currencyCode = key.currency,
                expenses = value.expenses,
                refunds = value.refunds
            )
        }.sortedWith(compareByDescending<MonthlyCategorySpend> { it.netSpend }.thenBy { it.categoryName })

        return MonthlyReport(month, totals.toSortedMap(), categorySpend)
    }
}
