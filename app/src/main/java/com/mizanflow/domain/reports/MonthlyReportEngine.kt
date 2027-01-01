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

data class ReportCategory(val id: String, val name: String, val type: ReportCategoryType, val nameKey: String? = null, val isArchived: Boolean = false)

data class ReportBudget(val id: String, val categoryId: String, val currencyCode: String, val limitAmount: BigDecimal)

data class MonthlyBudgetProgress(
    val budgetId: String,
    val categoryId: String,
    val categoryName: String,
    val categoryNameKey: String?,
    val currencyCode: String,
    val limitAmount: BigDecimal,
    val spentAmount: BigDecimal,
    val remainingAmount: BigDecimal
)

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
    val categorySpend: List<MonthlyCategorySpend>,
    val budgets: List<MonthlyBudgetProgress> = emptyList(),
    val availableExpenseCategories: List<ReportCategory> = emptyList(),
    val availableCurrencies: List<String> = emptyList()
)

object MonthlyReportEngine {
    fun calculate(
        month: YearMonth,
        zoneId: ZoneId,
        transactions: List<ReportTransaction>,
        categories: List<ReportCategory>,
        budgets: List<ReportBudget> = emptyList(),
        availableCurrencies: List<String> = emptyList()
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

        val budgetProgress = budgets.map { budget ->
            val category = requireNotNull(categoryById[budget.categoryId]) {
                "Budget ${budget.id} references an unknown category."
            }
            require(category.type == ReportCategoryType.EXPENSE) {
                "Budgets can only reference expense categories."
            }
            require(budget.limitAmount.signum() > 0) { "Budget limits must be positive." }
            val bucket = spend[CategoryKey(budget.categoryId, budget.currencyCode)]
            val spent = (bucket?.expenses ?: BigDecimal.ZERO).subtract(bucket?.refunds ?: BigDecimal.ZERO)
            MonthlyBudgetProgress(
                budgetId = budget.id,
                categoryId = category.id,
                categoryName = category.name,
                categoryNameKey = category.nameKey,
                currencyCode = budget.currencyCode,
                limitAmount = budget.limitAmount,
                spentAmount = spent,
                remainingAmount = budget.limitAmount.subtract(spent)
            )
        }.sortedWith(compareBy<MonthlyBudgetProgress> { it.currencyCode }.thenBy { it.categoryName })

        return MonthlyReport(
            month = month,
            totalsByCurrency = totals.toSortedMap(),
            categorySpend = categorySpend,
            budgets = budgetProgress,
            availableExpenseCategories = categories.filter { it.type == ReportCategoryType.EXPENSE && !it.isArchived }
                .sortedBy { it.name },
            availableCurrencies = availableCurrencies.distinct().sorted()
        )
    }
}
