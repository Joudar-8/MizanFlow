package com.mizanflow.data

import com.mizanflow.data.local.TransactionDao
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {
    fun observe(): Flow<List<TransactionEntity>> = dao.observeVisibleTransactions()
    fun observeHidden(): Flow<List<TransactionEntity>> = dao.observeHiddenTransactions()
     suspend fun add(transaction: TransactionEntity) {
        require(transaction.transactionType == TransactionType.INCOME || transaction.transactionType == TransactionType.EXPENSE) {
            "Refunds must be created through the linked refund workflow."
        }
        require(transaction.originalTransactionId == null && !transaction.isVoided) {
            "Only the refund workflow may create linked or voided financial events."
        }
        dao.insert(transaction)
    }

    suspend fun edit(transaction: TransactionEntity) {
        require(transaction.transferId == null) { "Transfer-owned fees cannot be edited independently." }
        require(transaction.transactionType == TransactionType.INCOME || transaction.transactionType == TransactionType.EXPENSE) {
            "Only income and expense transactions can be edited here."
        }
        val original = requireNotNull(dao.findById(transaction.id)) { "Transaction not found." }
        val refunds = dao.findAllRefundsForOriginal(original.id)
        if (refunds.isNotEmpty()) {
            require(transaction.amount.toBigDecimal().compareTo(original.amount.toBigDecimal()) == 0 &&
                transaction.accountId == original.accountId &&
                transaction.currencyCode == original.currencyCode) {
                "An expense with recorded refunds cannot change its amount, account, or currency."
            }
        }
        dao.update(transaction)
    }

    suspend fun setHidden(id: String, hidden: Boolean) = dao.setHidden(id, hidden)

    suspend fun setExcluded(id: String, excluded: Boolean) {
        if (excluded) {
            val transaction = dao.findById(id)
            if (transaction?.transactionType == TransactionType.EXPENSE &&
                dao.findActiveRefundsForOriginal(id).isNotEmpty()
            ) {
                throw IllegalArgumentException("An expense with recorded refunds cannot be excluded from totals.")
            }
        }
        dao.setExcluded(id, excluded)
    }

    suspend fun delete(id: String): Boolean = dao.deleteIndependent(id) > 0
}
