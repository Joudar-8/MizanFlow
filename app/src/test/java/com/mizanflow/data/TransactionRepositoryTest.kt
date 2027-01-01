package com.mizanflow.data

import androidx.room.Room
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import kotlinx.coroutines.flow.first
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
        val repository = TransactionRepository(database.transactionDao(), database.accountDao())

        assertEquals(0, database.transactionDao().setExcluded("transfer-fee-transfer-1", true))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.setExcluded("transfer-fee-transfer-1", true) }
        }
        assertFalse(database.transactionDao().findById("transfer-fee-transfer-1")!!.isExcludedFromTotals)
    }

    @Test
    fun transferFeeCanOnlyBeExcludedAfterItsTransferIsVoided() = runBlocking {
        database.accountDao().insert(AccountEntity("bank", "Main bank", "Bank", "EUR", "100"))
        database.accountDao().insert(AccountEntity("savings", "Savings", "Bank", "EUR", "0"))
        database.transferDao().insert(
            TransferEntity(
                id = "transfer-1",
                sourceAccountId = "bank",
                destinationAccountId = "savings",
                sourceAmount = "10.00",
                destinationAmount = "10.00",
                sourceCurrencyCode = "EUR",
                destinationCurrencyCode = "EUR",
                exchangeRate = "1",
                feeAmount = "1.00",
                feeCurrencyCode = "EUR",
                occurredAtEpochMillis = 1L
            )
        )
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

        assertEquals(0, database.transactionDao().excludeFeeForVoidedTransfer("transfer-1"))
        assertFalse(database.transactionDao().findById("transfer-fee-transfer-1")!!.isExcludedFromTotals)

        assertEquals(1, database.transferDao().markVoided("transfer-1"))
        assertEquals(1, database.transactionDao().excludeFeeForVoidedTransfer("transfer-1"))
        assertTrue(database.transactionDao().findById("transfer-fee-transfer-1")!!.isExcludedFromTotals)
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
        val repository = TransactionRepository(database.transactionDao(), database.accountDao())

        repository.setExcluded("expense-1", true)
        assertTrue(database.transactionDao().findById("expense-1")!!.isExcludedFromTotals)

        repository.setExcluded("expense-1", false)
        assertFalse(database.transactionDao().findById("expense-1")!!.isExcludedFromTotals)
    }

    @Test
    fun addValidatesAccountExistenceActivityCurrencyAndCurrencyPrecision() = runBlocking {
        database.accountDao().insert(AccountEntity("eur", "EUR account", "Bank", "EUR", "0"))
        database.accountDao().insert(AccountEntity("archived", "Archived", "Bank", "EUR", "0", isArchived = true))
        val repository = TransactionRepository(database.transactionDao(), database.accountDao())

        repository.add(transaction("valid", "eur", "1.01", "EUR"))
        assertTrue(runCatching { repository.add(transaction("fraction", "eur", "1.001", "EUR")) }.isFailure)
        assertTrue(runCatching { repository.add(transaction("missing", "missing", "1", "EUR")) }.isFailure)
        assertTrue(runCatching { repository.add(transaction("archived-new", "archived", "1", "EUR")) }.isFailure)
        assertTrue(runCatching { repository.add(transaction("wrong-currency", "eur", "1", "USD")) }.isFailure)
        assertTrue(runCatching { repository.add(transaction("zero", "eur", "0", "EUR")) }.isFailure)
        assertEquals(1, database.transactionDao().observeTransactions().first().size)
    }

    @Test
    fun editValidatesAccountAndPrecisionButAllowsOriginalArchivedAccount() = runBlocking {
        database.accountDao().insert(AccountEntity("eur", "EUR account", "Bank", "EUR", "0"))
        database.accountDao().insert(AccountEntity("other-eur", "Other EUR", "Bank", "EUR", "0"))
        database.accountDao().insert(AccountEntity("archived", "Archived", "Bank", "EUR", "0", isArchived = true))
        val original = transaction("expense", "archived", "10.00", "EUR")
        database.transactionDao().insert(original)
        val repository = TransactionRepository(database.transactionDao(), database.accountDao())

        repository.edit(original.copy(description = "Still on archived account"))
        assertTrue(runCatching { repository.edit(original.copy(accountId = "missing")) }.isFailure)
        assertTrue(runCatching { repository.edit(original.copy(accountId = "other-eur", amount = "1.001")) }.isFailure)
        assertTrue(runCatching { repository.edit(original.copy(accountId = "archived", currencyCode = "USD")) }.isFailure)
        repository.edit(original.copy(accountId = "other-eur", amount = "9.99"))
        assertEquals("other-eur", database.transactionDao().findById("expense")!!.accountId)
    }

    private fun transaction(id: String, accountId: String, amount: String, currency: String) =
        TransactionEntity(
            id = id,
            accountId = accountId,
            transactionType = TransactionType.EXPENSE,
            amount = amount,
            currencyCode = currency,
            occurredAtEpochMillis = 1L
        )

}
