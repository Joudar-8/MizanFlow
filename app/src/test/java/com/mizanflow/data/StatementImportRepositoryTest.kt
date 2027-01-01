package com.mizanflow.data

import androidx.room.Room
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionType
import com.mizanflow.domain.statementimport.StatementImportPreview
import com.mizanflow.domain.statementimport.StatementPreviewRow
import com.mizanflow.domain.statementimport.StatementRowStatus
import com.mizanflow.domain.statementimport.StatementTransactionType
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
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
class StatementImportRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        FinanceDatabase::class.java
    ).allowMainThreadQueries().build()

    @After
    fun closeDatabase() { database.close() }

    @Test
    fun commitPersistsSelectedRowsAndDurableDuplicateFingerprints() = runBlocking {
        database.accountDao().insert(account())
        val repository = StatementImportRepository(database)

        val first = repository.commit(
            accountId = "bank",
            preview = preview(row(2, "fp-1"), row(3, "fp-2")),
            selectedRowNumbers = setOf(2)
        )
        assertEquals(1, first.importedCount)
        assertEquals(1, first.skippedCount)
        assertEquals(1, database.transactionDao().observeTransactions().first().size)

        val duplicateOnly = runCatching {
            repository.commit(
                accountId = "bank",
                preview = preview(row(2, "fp-1")),
                selectedRowNumbers = setOf(2)
            )
        }
        assertTrue(duplicateOnly.isFailure)
        assertEquals(1, database.transactionDao().observeTransactions().first().size)
        assertEquals(1, database.statementImportBatchDao().observeAll().first().size)
    }

    @Test
    fun duplicateCanBeExplicitlyOverriddenAndBatchReversalIsAuditable() = runBlocking {
        database.accountDao().insert(account())
        val repository = StatementImportRepository(database)
        val first = repository.commit("bank", preview(row(2, "same")), setOf(2))
        val second = repository.commit(
            "bank", preview(row(2, "same")), setOf(2), allowDuplicateRowNumbers = setOf(2)
        )
        assertEquals(1, second.importedCount)
        assertEquals(2, database.transactionDao().observeTransactions().first().size)

        assertTrue(repository.reverse(second.batch.id, "Imported the wrong statement"))
        val secondEntry = database.statementImportEntryDao().findForBatch(second.batch.id)
            .single { it.rowStatus == "IMPORTED" }
        val secondTransaction = database.transactionDao().findById(secondEntry.transactionId!!)!!
        assertTrue(secondTransaction.isVoided)
        val reversedBatch = database.statementImportBatchDao().findById(second.batch.id)!!
        assertEquals("REVERSED", reversedBatch.status)
        assertEquals("Imported the wrong statement", reversedBatch.reversalReason)
        assertTrue(runCatching { repository.reverse(second.batch.id, "duplicate reversal") }.isFailure)
    }

    @Test
    fun reversalIsBlockedWhileAnImportedExpenseHasAnActiveRefund() = runBlocking {
        database.accountDao().insert(account())
        val repository = StatementImportRepository(database)
        val result = repository.commit(
            "bank", preview(row(2, "expense-fp", StatementTransactionType.EXPENSE, "10.00")), setOf(2)
        )
        val imported = database.transactionDao().observeTransactions().first().single()
        val refund = RefundRepository(database).createRefund(
            originalTransactionId = imported.id,
            refundAccountId = "bank",
            rawAmount = "2.00"
        )

        val blocked = runCatching { repository.reverse(result.batch.id, "Undo import") }
        assertTrue(blocked.isFailure)
        assertFalse(database.transactionDao().findById(imported.id)!!.isVoided)

        RefundRepository(database).voidRefund(refund.id, "Refund entered in error")
        assertTrue(repository.reverse(result.batch.id, "Undo import"))
        assertTrue(database.transactionDao().findById(imported.id)!!.isVoided)
    }

    @Test
    fun importedRowsCannotBeDeletedThroughIndependentTransactionDao() = runBlocking {
        database.accountDao().insert(account())
        val repository = StatementImportRepository(database)
        repository.commit("bank", preview(row(2, "protected")), setOf(2))
        val imported = database.transactionDao().observeTransactions().first().single()

        assertEquals(0, database.transactionDao().deleteIndependent(imported.id))
        assertEquals(TransactionType.EXPENSE, imported.transactionType)
    }


    @Test
    fun commitRollsBackTheEntireBatchWhenASelectedRowFailsCurrencyPrecision() = runBlocking {
        database.accountDao().insert(account())
        val repository = StatementImportRepository(database)
        val valid = row(2, "valid")
        val invalidPrecision = row(3, "too-precise", amount = "1.001")

        val result = runCatching {
            repository.commit("bank", preview(valid, invalidPrecision), setOf(2, 3))
        }

        assertTrue(result.isFailure)
        assertTrue(database.transactionDao().observeTransactions().first().isEmpty())
        assertTrue(database.statementImportBatchDao().observeAll().first().isEmpty())
    }

    @Test
    fun importedTransactionsCannotBeEditedThroughTheGeneralRepository() = runBlocking {
        database.accountDao().insert(account())
        StatementImportRepository(database).commit("bank", preview(row(2, "immutable")), setOf(2))
        val imported = database.transactionDao().observeTransactions().first().single()

        val result = runCatching {
            TransactionRepository(database.transactionDao()).edit(imported.copy(description = "Changed"))
        }

        assertTrue(result.isFailure)
        assertEquals("Statement row 2", database.transactionDao().findById(imported.id)!!.description)
    }

    @Test
    fun commitRejectsPreviewBuiltForAnotherAccount() = runBlocking {
        database.accountDao().insert(account())
        val wrongScope = preview(row(2, "wrong-scope")).copy(accountId = "another-account")

        val result = runCatching {
            StatementImportRepository(database).commit("bank", wrongScope, setOf(2))
        }

        assertTrue(result.isFailure)
        assertTrue(database.statementImportBatchDao().observeAll().first().isEmpty())
    }

    private fun account() = AccountEntity(
        id = "bank",
        name = "Main account",
        accountType = "BANK",
        currencyCode = "EUR",
        openingBalance = "0"
    )

    private fun row(
        number: Int,
        fingerprint: String,
        type: StatementTransactionType = StatementTransactionType.EXPENSE,
        amount: String = "12.50"
    ) = StatementPreviewRow(
        rowNumber = number,
        status = StatementRowStatus.READY,
        transactionType = type,
        amount = BigDecimal(amount),
        occurredAtEpochMillis = 1_798_819_200_000L,
        description = "Statement row $number",
        fingerprint = fingerprint
    )

    private fun preview(vararg rows: StatementPreviewRow) = StatementImportPreview(
        rows = rows.toList(),
        readyCount = rows.count { it.status == StatementRowStatus.READY },
        duplicateCount = rows.count { it.status == StatementRowStatus.DUPLICATE },
        invalidCount = rows.count { it.status == StatementRowStatus.INVALID },
        accountId = "bank",
        currencyCode = "EUR"
    )
}
