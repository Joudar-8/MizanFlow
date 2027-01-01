package com.mizanflow.data

import androidx.room.Room
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.AdjustmentDirection
import com.mizanflow.data.local.FinanceDatabase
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
class AdjustmentRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        FinanceDatabase::class.java
    ).allowMainThreadQueries().build()

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun createsCreditAndDebitAdjustmentsWithRequiredAuditReasons() = runBlocking {
        seedAccounts()
        val repository = AdjustmentRepository(database)

        val credit = repository.create("eur", "25.50", AdjustmentDirection.CREDIT, "Opening balance correction")
        val debit = repository.create("eur", "5.25", AdjustmentDirection.DEBIT, "Correct cash count")

        assertEquals(TransactionType.ADJUSTMENT, credit.transactionType)
        assertEquals(AdjustmentDirection.CREDIT, credit.adjustmentDirection)
        assertEquals("Opening balance correction", credit.adjustmentReason)
        assertEquals(AdjustmentDirection.DEBIT, debit.adjustmentDirection)
        assertEquals("Correct cash count", debit.adjustmentReason)
    }

    @Test
    fun rejectsMissingReasonArchivedAccountAndExcessCurrencyPrecision() = runBlocking {
        seedAccounts()
        database.accountDao().insert(AccountEntity("archived", "Archived", "Bank", "EUR", "0", isArchived = true))
        val repository = AdjustmentRepository(database)

        assertTrue(runCatching {
            repository.create("eur", "1", AdjustmentDirection.CREDIT, "  ")
        }.isFailure)
        assertTrue(runCatching {
            repository.create("archived", "1", AdjustmentDirection.CREDIT, "Valid reason")
        }.isFailure)
        assertTrue(runCatching {
            repository.create("eur", "1.001", AdjustmentDirection.CREDIT, "Valid reason")
        }.isFailure)
        assertTrue(runCatching {
            repository.create("iqd", "1.0001", AdjustmentDirection.DEBIT, "Valid reason")
        }.isFailure)
    }

    @Test
    fun reversalKeepsAuditRecordAndRemovesItsLedgerEffect() = runBlocking {
        seedAccounts()
        val repository = AdjustmentRepository(database)
        val adjustment = repository.create("eur", "12", AdjustmentDirection.DEBIT, "Corrected duplicate entry")

        assertTrue(repository.void(adjustment.id, "Entered on the wrong account"))
        val stored = database.transactionDao().findById(adjustment.id)!!
        assertTrue(stored.isVoided)
        assertEquals("Entered on the wrong account", stored.voidReason)
        assertTrue(runCatching { repository.void(adjustment.id, "Second reversal") }.isFailure)
    }

    @Test
    fun genericTransactionActionsCannotDeleteOrExcludeAdjustments() = runBlocking {
        seedAccounts()
        val adjustment = AdjustmentRepository(database)
            .create("eur", "10", AdjustmentDirection.CREDIT, "Opening balance correction")
        val transactions = TransactionRepository(database.transactionDao())

        assertFalse(transactions.delete(adjustment.id))
        assertTrue(runCatching { transactions.setExcluded(adjustment.id, true) }.isFailure)
        assertTrue(runCatching {
            transactions.edit(adjustment.copy(amount = "20"))
        }.isFailure)
    }

    private suspend fun seedAccounts() {
        database.accountDao().insert(AccountEntity("eur", "EUR account", "Bank", "EUR", "100"))
        database.accountDao().insert(AccountEntity("iqd", "IQD account", "Bank", "IQD", "0"))
    }
}
