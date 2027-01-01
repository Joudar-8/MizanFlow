package com.mizanflow.data

import androidx.room.Room
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
class RefundRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        FinanceDatabase::class.java
    ).allowMainThreadQueries().build()

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun supportsMultiplePartialRefundsUpToOriginalExpenseAmount() = runBlocking {
        seedAccounts()
        seedExpense()
        val repository = RefundRepository(database)

        repository.createRefund("expense-1", "same-currency-account", "30.00")
        repository.createRefund("expense-1", "source", "40")
        repository.createRefund("expense-1", "same-currency-account", "30")

        val refunds = database.transactionDao().findActiveRefundsForOriginal("expense-1")
        assertEquals(3, refunds.size)
        assertDecimal("100", refunds.fold(BigDecimal.ZERO) { total, row -> total.add(row.amount.toBigDecimal()) })
        val overRefund = runCatching { repository.createRefund("expense-1", "source", "0.01") }
        assertTrue(overRefund.isFailure)
        assertEquals(3, database.transactionDao().findActiveRefundsForOriginal("expense-1").size)
    }

    @Test
    fun rejectsRefundForNonExpenseOrTransferOwnedExpense() = runBlocking {
        seedAccounts()
        database.transactionDao().insert(expense().copy(id = "income-1", transactionType = TransactionType.INCOME))
        database.transactionDao().insert(expense().copy(id = "transfer-fee", transferId = "transfer-1"))

        val repository = RefundRepository(database)
        assertTrue(runCatching { repository.createRefund("income-1", "source", "1") }.isFailure)
        assertTrue(runCatching { repository.createRefund("transfer-fee", "source", "1") }.isFailure)
    }

    @Test
    fun rejectsExcludedExpenseAndArchivedOrWrongCurrencyRefundAccounts() = runBlocking {
        seedAccounts()
        database.transactionDao().insert(expense().copy(isExcludedFromTotals = true))
        database.accountDao().insert(AccountEntity("archived", "Archived", "Bank", "EUR", "0", isArchived = true))
        val repository = RefundRepository(database)

        assertTrue(runCatching { repository.createRefund("expense-1", "source", "1") }.isFailure)

        database.transactionDao().insert(expense().copy(id = "expense-2"))
        assertTrue(runCatching { repository.createRefund("expense-2", "archived", "1") }.isFailure)
        assertTrue(runCatching { repository.createRefund("expense-2", "usd", "1") }.isFailure)
    }

    @Test
    fun voidingRefundKeepsAuditRecordAndFreesRefundCapacity() = runBlocking {
        seedAccounts()
        seedExpense()
        val repository = RefundRepository(database)
        val refund = repository.createRefund("expense-1", "source", "60")

        assertTrue(repository.voidRefund(refund.id, "Duplicate refund"))
        val stored = database.transactionDao().findById(refund.id)!!
        assertTrue(stored.isVoided)
        assertEquals("Duplicate refund", stored.voidReason)
        assertTrue(database.transactionDao().findActiveRefundsForOriginal("expense-1").isEmpty())
        val transactions = TransactionRepository(database.transactionDao(), database.accountDao())
        assertFalse(transactions.delete("expense-1"))
        assertFalse(transactions.delete(refund.id))

        val replacement = repository.createRefund("expense-1", "source", "100")
        assertFalse(replacement.isVoided)
        assertEquals(1, database.transactionDao().findActiveRefundsForOriginal("expense-1").size)
    }

    @Test
    fun excludedRefundStillCountsAgainstOriginalRefundLimit() = runBlocking {
        seedAccounts()
        seedExpense()
        val repository = RefundRepository(database)
        val refund = repository.createRefund("expense-1", "source", "80")
        database.transactionDao().setExcluded(refund.id, true)

        assertTrue(runCatching { repository.createRefund("expense-1", "source", "21") }.isFailure)
    }



    @Test
    fun enforcesHufAndIqdRefundDecimalPrecision() = runBlocking {
        seedAccounts()
        database.accountDao().insert(AccountEntity("huf", "HUF account", "Bank", "HUF", "0"))
        database.accountDao().insert(AccountEntity("iqd", "IQD account", "Bank", "IQD", "0"))
        database.transactionDao().insert(
            TransactionEntity("expense-huf", "huf", TransactionType.EXPENSE, "10.00", "HUF", 2L)
        )
        database.transactionDao().insert(
            TransactionEntity("expense-iqd", "iqd", TransactionType.EXPENSE, "10.000", "IQD", 3L)
        )
        val repository = RefundRepository(database)

        repository.createRefund("expense-huf", "huf", "1.01")
        assertTrue(runCatching { repository.createRefund("expense-huf", "huf", "1.001") }.isFailure)

        repository.createRefund("expense-iqd", "iqd", "1.001")
        assertTrue(runCatching { repository.createRefund("expense-iqd", "iqd", "1.0001") }.isFailure)
    }

    @Test
    fun protectsOriginalExpenseAndRefundAuditRowsFromUnsafeMutation() = runBlocking {
        seedAccounts()
        seedExpense()
        val refundRepository = RefundRepository(database)
        val refund = refundRepository.createRefund("expense-1", "source", "20")
        val transactionRepository = TransactionRepository(database.transactionDao())

        assertFalse(transactionRepository.delete("expense-1"))
        assertFalse(transactionRepository.delete(refund.id))
        val original = database.transactionDao().findById("expense-1")!!
        val amountChange = runCatching {
            transactionRepository.edit(original.copy(amount = "90"))
        }
        assertTrue(amountChange.isFailure)
        val exclusion = runCatching {
            transactionRepository.setExcluded("expense-1", true)
        }
        assertTrue(exclusion.isFailure)

        transactionRepository.edit(original.copy(description = "Updated description"))
        assertEquals("Updated description", database.transactionDao().findById("expense-1")!!.description)
    }

    private suspend fun seedAccounts() {
        database.accountDao().insert(AccountEntity("source", "Source", "Bank", "EUR", "100"))
        database.accountDao().insert(AccountEntity("same-currency-account", "Other EUR", "Cash", "EUR", "0"))
        database.accountDao().insert(AccountEntity("usd", "USD account", "Bank", "USD", "0"))
    }

    private suspend fun seedExpense() {
        database.transactionDao().insert(expense())
    }

    private fun expense() = TransactionEntity(
        id = "expense-1",
        accountId = "source",
        transactionType = TransactionType.EXPENSE,
        amount = "100.00",
        currencyCode = "EUR",
        occurredAtEpochMillis = 1L,
        description = "Original purchase"
    )

    private fun assertDecimal(expected: String, actual: BigDecimal) {
        assertEquals(0, BigDecimal(expected).compareTo(actual))
    }
}
