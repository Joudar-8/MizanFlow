package com.mizanflow.data

import androidx.room.withTransaction
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import kotlinx.coroutines.flow.Flow

class TransferRepository(private val database: FinanceDatabase) {
    fun observe(): Flow<List<TransferEntity>> = database.transferDao().observeTransfers()
    fun observeHidden(): Flow<List<TransferEntity>> = database.transferDao().observeHiddenTransfers()
    fun observeVoided(): Flow<List<TransferEntity>> = database.transferDao().observeVoidedTransfers()

    /** Transfer record and any fee expense are committed atomically. */
    suspend fun create(transfer: TransferEntity) {
        database.withTransaction {
            val source = database.accountDao().findById(transfer.sourceAccountId)
                ?: throw IllegalArgumentException("Source account does not exist.")
            val destination = database.accountDao().findById(transfer.destinationAccountId)
                ?: throw IllegalArgumentException("Destination account does not exist.")
            TransferPersistenceValidator.validate(transfer, source, destination)

            database.transferDao().insert(transfer)
            val fee = transfer.feeAmount.toBigDecimal()
            if (fee.signum() > 0) {
                database.transactionDao().insert(
                    TransactionEntity(
                        id = "transfer-fee-${transfer.id}",
                        accountId = transfer.sourceAccountId,
                        transactionType = TransactionType.EXPENSE,
                        amount = transfer.feeAmount,
                        currencyCode = transfer.feeCurrencyCode,
                        occurredAtEpochMillis = transfer.occurredAtEpochMillis,
                        description = transfer.description?.let { "Transfer fee: $it" } ?: "Transfer fee",
                        transferId = transfer.id,
                        categoryId = "default-expense-fees"
                    )
                )
            }
        }
    }

    suspend fun setHidden(id: String, hidden: Boolean): Boolean =
        database.transferDao().setHidden(id, hidden) == 1

    /** Voiding reverses the ledger effect and excludes the linked fee in one DB transaction. */
    suspend fun void(id: String): Boolean = database.withTransaction {
        val updated = database.transferDao().markVoided(id)
        if (updated != 1) {
            false
        } else {
            database.transactionDao().setExcluded("transfer-fee-$id", true)
            true
        }
    }
}
