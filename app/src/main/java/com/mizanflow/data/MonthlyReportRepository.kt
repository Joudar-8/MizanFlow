package com.mizanflow.data

import com.mizanflow.data.local.CategoryType
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionType
import com.mizanflow.domain.reports.MonthlyReport
import com.mizanflow.domain.reports.MonthlyReportEngine
import com.mizanflow.domain.reports.ReportCategory
import com.mizanflow.domain.reports.ReportCategoryType
import com.mizanflow.domain.reports.ReportTransaction
import com.mizanflow.domain.reports.ReportTransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import java.time.ZoneId
import java.math.BigDecimal

class MonthlyReportRepository(private val database: FinanceDatabase) {
    fun observe(months: Flow<YearMonth>, zoneId: ZoneId = ZoneId.systemDefault()): Flow<MonthlyReport> =
        combine(
            months,
            database.transactionDao().observeTransactions(),
            database.categoryDao().observeAll()
        ) { month, transactions, categories ->
            Triple(month, transactions, categories)
        }.map { (month, transactions, categories) ->
            val reportTransactions = transactions.map { item ->
                ReportTransaction(
                    id = item.id,
                    type = when (item.transactionType) {
                        TransactionType.INCOME -> ReportTransactionType.INCOME
                        TransactionType.EXPENSE -> ReportTransactionType.EXPENSE
                        TransactionType.REFUND -> ReportTransactionType.REFUND
                        TransactionType.ADJUSTMENT -> ReportTransactionType.ADJUSTMENT
                        TransactionType.INTERNAL_TRANSFER -> ReportTransactionType.INTERNAL_TRANSFER
                    },
                    amount = item.amount.toBigDecimalOrNull()
                        ?: throw IllegalArgumentException("Invalid amount in transaction ${item.id}."),
                    currencyCode = item.currencyCode,
                    occurredAtEpochMillis = item.occurredAtEpochMillis,
                    categoryId = item.categoryId,
                    originalTransactionId = item.originalTransactionId,
                    isExcluded = item.isExcludedFromTotals,
                    isVoided = item.isVoided
                )
            }
            val reportCategories = categories.map { category ->
                ReportCategory(
                    category.id,
                    category.name,
                    if (category.type == CategoryType.INCOME) ReportCategoryType.INCOME else ReportCategoryType.EXPENSE,
                    category.nameKey
                )
            }
            MonthlyReportEngine.calculate(month, zoneId, reportTransactions, reportCategories)
        }
}
