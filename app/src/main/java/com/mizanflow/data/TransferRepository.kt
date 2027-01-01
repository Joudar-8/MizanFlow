package com.mizanflow.data

import androidx.room.withTransaction
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import kotlinx.coroutines.flow.Flow

class TransferRepository(private val database: FinanceDatabase) {
    fun observe(): Flow<List<TransferEntity>> = database.transferDao().observeTransfers()

    /** Transfer record and any fee expense are committed atomically. */
    suspend fun create(transfer: TransferEntity) {
        database.withTransaction {
            database.transferDao().insert(transfer)
            val fee = transfer.feeAmount.toBigDecimalOrNull()
            if (fee != null && fee.signum() > 0) {
                database.transactionDao().insert(
                    TransactionEntity(
                        id = "transfer-fee-${transfer.id}",
                        accountId = transfer.sourceAccountId,
                        transactionType = TransactionType.EXPENSE,
                        amount = transfer.feeAmount,
                        currencyCode = transfer.feeCurrencyCode,
                        occurredAtEpochMillis = transfer.occurredAtEpochMillis,
                        description = transfer.description?.let { "Transfer fee: $it" } ?: "Transfer fee",
                        transferId = transfer.id
                    )
                )
            }
        }
    }

    suspend fun setHidden(id: String, hidden: Boolean) = database.transferDao().setHidden(id, hidden)

    suspend fun void(id: String) {
        database.withTransaction {
            database.transferDao().markVoided(id)
            database.transactionDao().setExcluded("transfer-fee-$id", true)
        }
    }
}
