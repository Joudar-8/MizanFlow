package com.mizanflow.data

import androidx.room.withTransaction
import com.mizanflow.data.local.BudgetEntity
import com.mizanflow.data.local.CategoryType
import com.mizanflow.data.local.FinanceDatabase
import java.math.BigDecimal
import java.time.YearMonth
import java.util.UUID

/** Validates and stores monthly spending limits, keyed by month, expense category and currency. */
class BudgetRepository(private val database: FinanceDatabase) {
    suspend fun save(
        monthKey: String,
        categoryId: String,
        currencyCode: String,
        rawLimit: String
    ): BudgetEntity = database.withTransaction {
        val month = runCatching { YearMonth.parse(monthKey) }
            .getOrElse { throw IllegalArgumentException("Choose a valid budget month.") }
        require(month.toString() == monthKey) { "Budget month must use YYYY-MM format." }

        val category = requireNotNull(database.categoryDao().findById(categoryId)) {
            "Budget category was not found."
        }
        require(category.type == CategoryType.EXPENSE) { "Budgets can only be created for expense categories." }

        require(currencyCode in supportedCurrencies) { "Choose a supported currency." }
        val limit = rawLimit.trim().toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Enter a valid budget amount.")
        require(limit.signum() > 0) { "Budget amount must be greater than zero." }
        require(limit.stripTrailingZeros().scale() <= currencyScale(currencyCode)) {
            "Budget amount exceeds the currency decimal precision."
        }
        val canonical = limit.stripTrailingZeros().toPlainString()
        val now = System.currentTimeMillis()
        val existing = database.budgetDao().find(monthKey, categoryId, currencyCode)
        require(!category.isArchived || existing != null) {
            "Restore the expense category before creating a new budget for it."
        }
        if (existing == null) {
            BudgetEntity(
                id = UUID.randomUUID().toString(),
                monthKey = monthKey,
                categoryId = categoryId,
                currencyCode = currencyCode,
                limitAmount = canonical,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now
            ).also { database.budgetDao().insert(it) }
        } else {
            existing.copy(limitAmount = canonical, updatedAtEpochMillis = now)
                .also { database.budgetDao().update(it) }
        }
    }

    suspend fun delete(id: String): Boolean = database.budgetDao().deleteById(id) > 0

    private fun currencyScale(currency: String): Int = if (currency == "IQD") 3 else 2

    private companion object {
        val supportedCurrencies = setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")
    }
}
