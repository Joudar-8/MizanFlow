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
class StatementImportDaoProtectionTest {
    private val database = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        FinanceDatabase::class.java
    ).allowMainThreadQueries().build()

    @After
    fun closeDatabase() { database.close() }

    @Test
    fun directDaoEditExclusionAndCategoryChangesCannotMutateImportedTransactions() = runBlocking {
        database.accountDao().insert(
            AccountEntity("bank", "Main account", "BANK", "EUR", "0")
        )
        StatementImportRepository(database).commit(
            accountId = "bank",
            preview = preview(),
            selectedRowNumbers = setOf(2)
        )
        val imported = database.transactionDao().observeTransactions().first().single()

        assertEquals(
            0,
            database.transactionDao().update(
                id = imported.id,
                accountId = imported.accountId,
                amount = imported.amount,
                currencyCode = imported.currencyCode,
                occurredAtEpochMillis = imported.occurredAtEpochMillis,
                description = "Tampered",
                isExcludedFromTotals = imported.isExcludedFromTotals,
                isHidden = imported.isHidden,
                merchantName = imported.merchantName,
                categoryId = imported.categoryId
            )
        )
        assertEquals(0, database.transactionDao().setExcluded(imported.id, true))
        assertEquals(0, database.transactionDao().setCategory(imported.id, "new-category"))

        val unchanged = database.transactionDao().findById(imported.id)!!
        assertEquals("Imported statement row", unchanged.description)
        assertFalse(unchanged.isExcludedFromTotals)
        assertEquals(null, unchanged.categoryId)
    }

    @Test
    fun importedTransactionCanStillBeHiddenWithoutChangingItsFinancialRecord() = runBlocking {
        database.accountDao().insert(
            AccountEntity("bank", "Main account", "BANK", "EUR", "0")
        )
        StatementImportRepository(database).commit(
            accountId = "bank",
            preview = preview(),
            selectedRowNumbers = setOf(2)
        )
        val imported = database.transactionDao().observeTransactions().first().single()

        val originalAmount = imported.amount
        val originalDescription = imported.description
        val originalAccountId = imported.accountId
        val originalCurrencyCode = imported.currencyCode
        val originalOccurredAt = imported.occurredAtEpochMillis

        database.transactionDao().setHidden(imported.id, true)

        val hidden = database.transactionDao().findById(imported.id)!!
        assertTrue(hidden.isHidden)
        assertFalse(hidden.isVoided)
        assertEquals(TransactionType.EXPENSE, hidden.transactionType)
        assertEquals(originalAmount, hidden.amount)
        assertEquals(originalDescription, hidden.description)
        assertEquals(originalAccountId, hidden.accountId)
        assertEquals(originalCurrencyCode, hidden.currencyCode)
        assertEquals(originalOccurredAt, hidden.occurredAtEpochMillis)
    }

    private fun preview() = StatementImportPreview(
        rows = listOf(
            StatementPreviewRow(
                rowNumber = 2,
                status = StatementRowStatus.READY,
                transactionType = StatementTransactionType.EXPENSE,
                amount = BigDecimal("12.50"),
                occurredAtEpochMillis = 1_798_819_200_000L,
                description = "Imported statement row",
                fingerprint = "immutable-row"
            )
        ),
        readyCount = 1,
        duplicateCount = 0,
        invalidCount = 0,
        accountId = "bank",
        currencyCode = "EUR"
    )
}
