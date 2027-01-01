package com.mizanflow.data

import androidx.room.Room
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

@RunWith(RobolectricTestRunner::class)
class TransactionRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        FinanceDatabase::class.java
    ).allowMainThreadQueries().build()

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun transferOwnedFeeCannotBeExcludedThroughGenericTransactionControls() = runBlocking {
        database.transactionDao().insert(
            TransactionEntity(
                id = "transfer-fee-transfer-1",
                accountId = "bank",
                transactionType = TransactionType.EXPENSE,
                amount = "1.00",
                currencyCode = "EUR",
                occurredAtEpochMillis = 1L,
                transferId = "transfer-1"
            )
        )
        val repository = TransactionRepository(database.transactionDao())

        assertEquals(0, database.transactionDao().setExcluded("transfer-fee-transfer-1", true))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.setExcluded("transfer-fee-transfer-1", true) }
        }
        assertFalse(database.transactionDao().findById("transfer-fee-transfer-1")!!.isExcludedFromTotals)
    }

    @Test
    fun ordinaryExpenseCanStillBeExcludedAndReincluded() = runBlocking {
        database.transactionDao().insert(
            TransactionEntity(
                id = "expense-1",
                accountId = "bank",
                transactionType = TransactionType.EXPENSE,
                amount = "12.50",
                currencyCode = "EUR",
                occurredAtEpochMillis = 1L
            )
        )
        val repository = TransactionRepository(database.transactionDao())

        repository.setExcluded("expense-1", true)
        assertTrue(database.transactionDao().findById("expense-1")!!.isExcludedFromTotals)

        repository.setExcluded("expense-1", false)
        assertFalse(database.transactionDao().findById("expense-1")!!.isExcludedFromTotals)
    }
}
