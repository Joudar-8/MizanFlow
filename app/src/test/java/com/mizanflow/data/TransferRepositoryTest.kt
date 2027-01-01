package com.mizanflow.data

import androidx.room.Room
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransferEntity
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TransferRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        FinanceDatabase::class.java
    ).allowMainThreadQueries().build()

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun hidingTransferKeepsItInLedgerAndRestoringMakesItVisibleAgain() = runBlocking {
        seedAccounts()
        val repository = TransferRepository(database)
        repository.create(transfer())

        assertEquals(1, repository.observe().first().size)
        assertTrue(repository.setHidden("transfer-1", true))
        assertTrue(repository.observe().first().isEmpty())
        assertEquals(1, repository.observeHidden().first().size)
        assertEquals(1, database.transferDao().observeTransfersForLedger().first().size)

        assertTrue(repository.setHidden("transfer-1", false))
        assertEquals(1, repository.observe().first().size)
        assertTrue(repository.observeHidden().first().isEmpty())
    }

    @Test
    fun voidingTransferRemovesItFromLedgerAndExcludesLinkedFeeAtomically() = runBlocking {
        seedAccounts()
        val repository = TransferRepository(database)
        repository.create(transfer(feeAmount = "2.50"))

        val feeBefore = database.transactionDao().findById("transfer-fee-transfer-1")
        assertNotNull(feeBefore)
        assertFalse(feeBefore!!.isExcludedFromTotals)

        assertTrue(repository.void("transfer-1"))
        assertTrue(repository.observe().first().isEmpty())
        assertTrue(repository.observeHidden().first().isEmpty())
        assertTrue(repository.observeVoided().first().single().isVoided)
        assertTrue(database.transferDao().observeTransfersForLedger().first().isEmpty())

        val feeAfter = database.transactionDao().findById("transfer-fee-transfer-1")
        assertNotNull(feeAfter)
        assertTrue(feeAfter!!.isExcludedFromTotals)
        assertFalse(repository.void("transfer-1"))
    }

    @Test
    fun voidingTransferWithoutFeeDoesNotCreateFeeTransaction() = runBlocking {
        seedAccounts()
        val repository = TransferRepository(database)
        repository.create(transfer(feeAmount = "0"))

        assertTrue(repository.void("transfer-1"))
        assertNull(database.transactionDao().findById("transfer-fee-transfer-1"))
    }

    @Test
    fun rejectsTransferWhenPersistedAccountCurrencyDoesNotMatch() = runBlocking {
        seedAccounts()
        val repository = TransferRepository(database)
        val invalid = transfer().copy(sourceCurrencyCode = "USD")

        val result = runCatching { repository.create(invalid) }

        assertTrue(result.isFailure)
        assertTrue(repository.observe().first().isEmpty())
        assertNull(database.transactionDao().findById("transfer-fee-transfer-1"))
    }

    @Test
    fun rejectsCrossCurrencyTransferWhenRateDoesNotProduceDestinationAmount() = runBlocking {
        database.accountDao().insert(AccountEntity("source", "Source", "Bank", "EUR", "100"))
        database.accountDao().insert(AccountEntity("destination", "Destination", "Savings", "USD", "0"))
        val repository = TransferRepository(database)
        val invalid = transfer().copy(
            destinationCurrencyCode = "USD",
            destinationAmount = "110",
            exchangeRate = "1.08"
        )

        val result = runCatching { repository.create(invalid) }

        assertTrue(result.isFailure)
        assertTrue(repository.observe().first().isEmpty())
    }

    @Test
    fun acceptsHufTransferAmountsWithTwoDecimalMinorUnits() = runBlocking {
        database.accountDao().insert(AccountEntity("source", "Source", "Bank", "EUR", "100"))
        database.accountDao().insert(AccountEntity("destination", "Destination", "Savings", "HUF", "0"))
        val repository = TransferRepository(database)
        val validPrecision = transfer().copy(
            destinationCurrencyCode = "HUF",
            destinationAmount = "27.00",
            exchangeRate = "1.08"
        )

        repository.create(validPrecision)
        assertEquals(1, repository.observe().first().size)
    }

    @Test
    fun rejectsTransferAmountsWithMoreDecimalsThanTheCurrencyAllows() = runBlocking {
        seedAccounts()
        val repository = TransferRepository(database)
        val invalid = transfer().copy(sourceAmount = "25.001")

        val result = runCatching { repository.create(invalid) }

        assertTrue(result.isFailure)
        assertTrue(repository.observe().first().isEmpty())
        assertNull(database.transactionDao().findById("transfer-fee-transfer-1"))
    }

    @Test
    fun rejectsTransfersUsingArchivedAccounts() = runBlocking {
        seedAccounts()
        database.accountDao().archive("source")
        val repository = TransferRepository(database)

        val result = runCatching { repository.create(transfer()) }

        assertTrue(result.isFailure)
        assertTrue(repository.observe().first().isEmpty())
    }

    @Test
    fun acceptsValidCrossCurrencyTransferWithRoundedDestinationAmount() = runBlocking {
        database.accountDao().insert(AccountEntity("source", "Source", "Bank", "EUR", "100"))
        database.accountDao().insert(AccountEntity("destination", "Destination", "Savings", "USD", "0"))
        val repository = TransferRepository(database)
        val valid = transfer().copy(
            destinationCurrencyCode = "USD",
            destinationAmount = "27.00",
            exchangeRate = "1.08",
            feeAmount = "0.50"
        )

        repository.create(valid)

        assertEquals(1, repository.observe().first().size)
        val fee = database.transactionDao().findById("transfer-fee-transfer-1")
        assertNotNull(fee)
        assertEquals(0, fee!!.amount.toBigDecimal().compareTo(BigDecimal("0.50")) )
        assertEquals("EUR", fee.currencyCode)
    }

    private suspend fun seedAccounts() {
        database.accountDao().insert(AccountEntity("source", "Source", "Bank", "EUR", "100"))
        database.accountDao().insert(AccountEntity("destination", "Destination", "Savings", "EUR", "0"))
    }

    private fun transfer(feeAmount: String = "0") = TransferEntity(
        id = "transfer-1",
        sourceAccountId = "source",
        destinationAccountId = "destination",
        sourceAmount = "25",
        destinationAmount = "25",
        sourceCurrencyCode = "EUR",
        destinationCurrencyCode = "EUR",
        exchangeRate = "1",
        feeAmount = feeAmount,
        feeCurrencyCode = "EUR",
        occurredAtEpochMillis = 1L
    )
}
