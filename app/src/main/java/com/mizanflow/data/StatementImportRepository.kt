package com.mizanflow.data

import androidx.room.withTransaction
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.StatementImportBatchEntity
import com.mizanflow.data.local.StatementImportEntryEntity
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.domain.statementimport.CsvStatementTable
import com.mizanflow.domain.statementimport.StatementColumnMapping
import com.mizanflow.domain.statementimport.StatementImportOptions
import com.mizanflow.domain.statementimport.StatementImportPreview
import com.mizanflow.domain.statementimport.StatementImportPreviewEngine
import com.mizanflow.domain.statementimport.StatementPreviewRow
import com.mizanflow.domain.statementimport.StatementRowStatus
import com.mizanflow.domain.statementimport.StatementTransactionType
import java.math.BigDecimal
import java.util.UUID
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

data class StatementImportCommitResult(
    val batch: StatementImportBatchEntity,
    val importedCount: Int,
    val duplicateCount: Int,
    val invalidCount: Int,
    val skippedCount: Int
)

/**
 * Persists a reviewed statement preview as one atomic batch.
 * Imported transactions are linked to immutable audit entries and can only be
 * reversed through this repository. Raw statement cell contents are not retained.
 */
class StatementImportRepository(private val database: FinanceDatabase) {
    fun observeBatches(): Flow<List<StatementImportBatchEntity>> =
        database.statementImportBatchDao().observeAll()

    suspend fun preview(
        accountId: String,
        table: CsvStatementTable,
        mapping: StatementColumnMapping,
        options: StatementImportOptions,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatementImportPreview {
        val account = requireNotNull(database.accountDao().findById(accountId)) {
            "The selected account was not found."
        }
        require(!account.isArchived) { "Restore the account before importing a statement." }
        val existing = database.statementImportEntryDao()
            .findImportedFingerprints(accountId).toSet()
        return StatementImportPreviewEngine.preview(
            table = table,
            mapping = mapping,
            options = options,
            accountId = account.id,
            currencyCode = account.currencyCode,
            zoneId = zoneId,
            existingFingerprints = existing
        )
    }

    suspend fun commit(
        accountId: String,
        preview: StatementImportPreview,
        selectedRowNumbers: Set<Int>,
        allowDuplicateRowNumbers: Set<Int> = emptySet(),
        sourceLabel: String? = null
    ): StatementImportCommitResult = database.withTransaction {
        require(preview.rows.isNotEmpty()) { "There are no statement rows to save." }
        val rowNumbers = preview.rows.map { it.rowNumber }.toSet()
        require(rowNumbers.size == preview.rows.size) { "Preview row numbers must be unique." }
        require(preview.accountId == accountId) { "The preview was prepared for a different account." }
        require(selectedRowNumbers.all { it in rowNumbers }) { "A selected statement row is not part of this preview." }
        require(allowDuplicateRowNumbers.all { it in selectedRowNumbers }) {
            "Only selected rows can be explicitly approved as duplicates."
        }
        require(selectedRowNumbers.isNotEmpty()) { "Select at least one row to import." }

        val account = requireNotNull(database.accountDao().findById(accountId)) {
            "The selected account was not found."
        }
        require(!account.isArchived) { "Restore the account before importing a statement." }
        require(preview.currencyCode == account.currencyCode) {
            "The preview currency does not match the selected account."
        }

        val batchId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val batch = StatementImportBatchEntity(
            id = batchId,
            accountId = accountId,
            sourceLabel = sourceLabel?.trim()?.take(120)?.ifEmpty { null },
            createdAtEpochMillis = now,
            status = ACTIVE
        )
        database.statementImportBatchDao().insert(batch)

        val knownFingerprints = database.statementImportEntryDao()
            .findImportedFingerprints(accountId).toMutableSet()
        require(allowDuplicateRowNumbers.all { rowNumber ->
            preview.rows.firstOrNull { it.rowNumber == rowNumber }?.let { row ->
                row.status == StatementRowStatus.DUPLICATE || row.fingerprint in knownFingerprints
            } == true
        }) { "Only possible duplicates can be explicitly approved." }
        var imported = 0
        var duplicates = 0
        var invalid = 0
        var skipped = 0

        preview.rows.forEach { row ->
            val selected = row.rowNumber in selectedRowNumbers
            val explicitlyAllowedDuplicate = row.rowNumber in allowDuplicateRowNumbers
            val fingerprint = row.fingerprint?.takeIf(String::isNotBlank)
            var status: String
            var transactionId: String? = null
            var message = row.error

            when {
                row.status == StatementRowStatus.INVALID -> {
                    status = INVALID
                    invalid++
                }
                !selected -> {
                    status = if (row.status == StatementRowStatus.DUPLICATE) DUPLICATE else SKIPPED
                    if (status == DUPLICATE) duplicates++ else skipped++
                }
                else -> {
                    require(fingerprint != null) { "A valid preview row is missing its duplicate fingerprint." }
                    val alreadyImported = fingerprint in knownFingerprints
                    if ((row.status == StatementRowStatus.DUPLICATE || alreadyImported) &&
                        !explicitlyAllowedDuplicate
                    ) {
                        status = DUPLICATE
                        duplicates++
                        message = "This row matches a previously imported transaction and was not imported."
                    } else {
                        val amount = requireNotNull(row.amount) { "A selected row has no valid amount." }
                        require(amount.signum() > 0) { "Imported amounts must be greater than zero." }
                        val type = when (row.transactionType) {
                            StatementTransactionType.INCOME -> TransactionType.INCOME
                            StatementTransactionType.EXPENSE -> TransactionType.EXPENSE
                            null -> throw IllegalArgumentException("A selected row has no transaction type.")
                        }
                        require(row.occurredAtEpochMillis != null) { "A selected row has no valid transaction date." }
                        require(amount.stripTrailingZeros().scale() <= currencyScale(account.currencyCode)) {
                            "A selected amount exceeds the account currency precision."
                        }
                        val entryId = UUID.randomUUID().toString()
                        transactionId = UUID.randomUUID().toString()
                        val canonicalAmount = amount.stripTrailingZeros().toPlainString()
                        val entry = StatementImportEntryEntity(
                            id = entryId,
                            batchId = batchId,
                            accountId = accountId,
                            sourceRowNumber = row.rowNumber,
                            fingerprint = fingerprint,
                            rowStatus = IMPORTED,
                            transactionId = transactionId
                        )
                        database.statementImportEntryDao().insert(entry)
                        database.transactionDao().insert(
                            TransactionEntity(
                                id = transactionId,
                                accountId = accountId,
                                transactionType = type,
                                amount = canonicalAmount,
                                currencyCode = account.currencyCode,
                                occurredAtEpochMillis = row.occurredAtEpochMillis,
                                description = row.description?.trim()?.takeIf(String::isNotEmpty),
                                statementImportEntryId = entryId
                            )
                        )
                        knownFingerprints += fingerprint
                        status = IMPORTED
                        imported++
                    }
                }
            }

            if (transactionId == null) {
                database.statementImportEntryDao().insert(
                    StatementImportEntryEntity(
                        id = UUID.randomUUID().toString(),
                        batchId = batchId,
                        accountId = accountId,
                        sourceRowNumber = row.rowNumber,
                        fingerprint = fingerprint,
                        rowStatus = status,
                        message = message?.take(500)
                    )
                )
            }
        }

        require(imported > 0) {
            "No new transactions were imported. Review the selected rows; possible duplicates need explicit approval."
        }
        StatementImportCommitResult(batch, imported, duplicates, invalid, skipped)
    }

    suspend fun reverse(batchId: String, reason: String): Boolean = database.withTransaction {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "Enter a reason for reversing this statement import." }
        val batch = requireNotNull(database.statementImportBatchDao().findById(batchId)) {
            "Statement import batch was not found."
        }
        require(batch.status == ACTIVE) { "This statement import batch has already been reversed." }
        val entries = database.statementImportEntryDao().findForBatch(batchId)
            .filter { it.rowStatus == IMPORTED }
        require(entries.isNotEmpty()) { "This batch has no imported transactions to reverse." }

        val transactionCount = database.transactionDao().countTransactionsForImportedBatch(batchId)
        require(transactionCount == entries.size) {
            "The imported transaction audit links are incomplete; the batch cannot be reversed safely."
        }
        require(database.transactionDao().countActiveRefundsForImportedBatch(batchId) == 0) {
            "This batch contains an expense with an active refund. Reverse that refund first."
        }

        val reversedAt = System.currentTimeMillis()
        val voided = database.transactionDao().voidImportedBatchTransactions(batchId, reversedAt, cleanReason)
        require(voided == entries.size) {
            "Not every imported transaction could be reversed. No partial reversal was committed."
        }
        require(database.statementImportBatchDao().markReversed(batchId, reversedAt, cleanReason) == 1) {
            "The batch state changed before reversal could be completed."
        }
        true
    }

    private fun currencyScale(currency: String): Int = if (currency == "IQD") 3 else 2

    private companion object {
        const val ACTIVE = "ACTIVE"
        const val IMPORTED = "IMPORTED"
        const val DUPLICATE = "DUPLICATE"
        const val INVALID = "INVALID"
        const val SKIPPED = "SKIPPED"
    }
}
