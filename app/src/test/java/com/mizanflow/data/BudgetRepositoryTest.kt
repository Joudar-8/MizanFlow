package com.mizanflow.data

import androidx.room.Room
import com.mizanflow.data.local.BudgetEntity
import com.mizanflow.data.local.CategoryEntity
import com.mizanflow.data.local.CategoryType
import com.mizanflow.data.local.FinanceDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BudgetRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        FinanceDatabase::class.java
    ).allowMainThreadQueries().build()

    @After
    fun closeDatabase() { database.close() }

    @Test
    fun savesAndUpdatesOneBudgetPerMonthCategoryAndCurrency() = runBlocking {
        database.categoryDao().insert(category("food", CategoryType.EXPENSE))
        val repository = BudgetRepository(database)

        val first = repository.save("2027-01", "food", "EUR", "150.00")
        val updated = repository.save("2027-01", "food", "EUR", "175.50")

        assertEquals(first.id, updated.id)
        assertEquals("175.5", updated.limitAmount)
        assertEquals(1, database.budgetDao().observeAll().first().size)
    }

    @Test
    fun allowsDifferentCurrenciesAndMonthsForTheSameCategory() = runBlocking {
        database.categoryDao().insert(category("food", CategoryType.EXPENSE))
        val repository = BudgetRepository(database)

        repository.save("2027-01", "food", "EUR", "100")
        repository.save("2027-01", "food", "USD", "120")
        repository.save("2027-02", "food", "EUR", "110")

        assertEquals(3, database.budgetDao().observeAll().first().size)
    }

    @Test
    fun rejectsIncomeCategoriesArchivedNewCategoriesAndInvalidPrecision() = runBlocking {
        database.categoryDao().insert(category("salary", CategoryType.INCOME))
        database.categoryDao().insert(category("food", CategoryType.EXPENSE))
        database.categoryDao().insert(category("old-food", CategoryType.EXPENSE).copy(isArchived = true))
        val repository = BudgetRepository(database)

        assertTrue(runCatching { repository.save("2027-01", "salary", "EUR", "100") }.isFailure)
        assertTrue(runCatching { repository.save("2027-01", "old-food", "EUR", "100") }.isFailure)
        assertTrue(runCatching { repository.save("2027-01", "food", "EUR", "1.001") }.isFailure)
        assertTrue(runCatching { repository.save("2027-1", "food", "EUR", "100") }.isFailure)
        assertTrue(database.budgetDao().observeAll().first().isEmpty())
    }

    @Test
    fun existingBudgetCanStillBeUpdatedAfterItsCategoryIsArchived() = runBlocking {
        database.categoryDao().insert(category("food", CategoryType.EXPENSE))
        val repository = BudgetRepository(database)
        val original = repository.save("2027-01", "food", "EUR", "100")
        database.categoryDao().setArchived("food", true)

        val updated = repository.save("2027-01", "food", "EUR", "125")

        assertEquals(original.id, updated.id)
        assertEquals("125", updated.limitAmount)
    }

    private fun category(id: String, type: CategoryType) = CategoryEntity(
        id = id,
        type = type,
        name = id,
        createdAtEpochMillis = 1L
    )
}
