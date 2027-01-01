package com.mizanflow.data

import com.mizanflow.data.local.CategoryType
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferPurpose
import com.mizanflow.domain.reports.MonthlyReport
import com.mizanflow.domain.reports.MonthlyReportEngine
import com.mizanflow.domain.reports.ReportBudget
import com.mizanflow.domain.reports.ReportCategory
import com.mizanflow.domain.reports.ReportCategoryType
import com.mizanflow.domain.reports.ReportTransaction
import com.mizanflow.domain.reports.ReportTransactionType
import com.mizanflow.domain.reports.ReportTransfer
import com.mizanflow.domain.reports.ReportTransferPurpose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import java.time.ZoneId

class MonthlyReportRepository(private val database: FinanceDatabase) {
    fun observe(months: Flow<YearMonth>, zoneId: ZoneId = ZoneId.systemDefault()): Flow<MonthlyReport> =
        combine(
            months,
            database.transactionDao().observeTransactions(),
            database.categoryDao().observeAll(),
            database.budgetDao().observeAll(),
            database.accountDao().observeActiveAccounts()
        ) { month, transactions, categories, budgets, accounts ->
            ReportInputs(month, transactions, categories, budgets, accounts, emptyList())
        }.combine(database.transferDao().observeTransfersForLedger()) { inputs, transfers ->
            inputs.copy(transfers = transfers)
        }.map { inputs ->
            val reportTransactions = inputs.transactions.map { item ->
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
            val reportCategories = inputs.categories.map { category ->
                ReportCategory(
                    id = category.id,
                    name = category.name,
                    type = if (category.type == CategoryType.INCOME) ReportCategoryType.INCOME else ReportCategoryType.EXPENSE,
                    nameKey = category.nameKey,
                    isArchived = category.isArchived
                )
            }
            val reportBudgets = inputs.budgets.filter { it.monthKey == inputs.month.toString() }.map { budget ->
                ReportBudget(
                    id = budget.id,
                    categoryId = budget.categoryId,
                    currencyCode = budget.currencyCode,
                    limitAmount = budget.limitAmount.toBigDecimalOrNull()
                        ?: throw IllegalArgumentException("Invalid limit in budget ${budget.id}.")
                )
            }
            MonthlyReportEngine.calculate(
                month = inputs.month,
                zoneId = zoneId,
                transactions = reportTransactions,
                categories = reportCategories,
                budgets = reportBudgets,
                availableCurrencies = inputs.accounts.map { it.currencyCode },
                transfers = inputs.transfers.map { transfer ->
                    ReportTransfer(
                        id = transfer.id,
                        purpose = if (transfer.purpose == TransferPurpose.CASH_WITHDRAWAL) {
                            ReportTransferPurpose.CASH_WITHDRAWAL
                        } else ReportTransferPurpose.INTERNAL_TRANSFER,
                        sourceAmount = transfer.sourceAmount.toBigDecimalOrNull()
                            ?: throw IllegalArgumentException("Invalid source amount in transfer " + transfer.id + "."),
                        sourceCurrencyCode = transfer.sourceCurrencyCode,
                        occurredAtEpochMillis = transfer.occurredAtEpochMillis,
                        isVoided = transfer.isVoided
                    )
                }
            )
        }

    private data class ReportInputs(
        val month: YearMonth,
        val transactions: List<com.mizanflow.data.local.TransactionEntity>,
        val categories: List<com.mizanflow.data.local.CategoryEntity>,
        val budgets: List<com.mizanflow.data.local.BudgetEntity>,
        val accounts: List<com.mizanflow.data.local.AccountEntity>,
        val transfers: List<com.mizanflow.data.local.TransferEntity>
    )
}
