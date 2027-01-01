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
        require(transaction.transferId == null && transaction.originalTransactionId == null &&
            transaction.statementImportEntryId == null && !transaction.isVoided) {
            "Linked, imported, transfer-owned, or voided financial events must use their dedicated workflow."
        }
        dao.insert(transaction)
    }

    suspend fun edit(transaction: TransactionEntity) {
        require(transaction.transferId == null) { "Transfer-owned fees cannot be edited independently." }
        require(transaction.transactionType == TransactionType.INCOME || transaction.transactionType == TransactionType.EXPENSE) {
            "Only income and expense transactions can be edited here."
        }
        val original = requireNotNull(dao.findById(transaction.id)) { "Transaction not found." }
        require(original.transferId == null) { "Transfer-owned fees cannot be edited independently." }
        require(original.statementImportEntryId == null) {
            "Imported transactions are protected by their statement batch audit record."
        }
        require(transaction.statementImportEntryId == null) {
            "Statement import ownership cannot be assigned through transaction editing."
        }
        require(transaction.transactionType == original.transactionType) {
            "A transaction's financial type cannot be changed after creation."
        }
        require(transaction.originalTransactionId == original.originalTransactionId &&
            transaction.isVoided == original.isVoided) {
            "Refund linkage and reversal state cannot be edited directly."
        }
        val refunds = dao.findAllRefundsForOriginal(original.id)
        if (refunds.isNotEmpty()) {
            require(transaction.amount.toBigDecimal().compareTo(original.amount.toBigDecimal()) == 0 &&
                transaction.accountId == original.accountId &&
                transaction.currencyCode == original.currencyCode) {
                "An expense with recorded refunds cannot change its amount, account, or currency."
            }
        }
        require(
            dao.update(
                id = transaction.id,
                accountId = transaction.accountId,
                amount = transaction.amount,
                currencyCode = transaction.currencyCode,
                occurredAtEpochMillis = transaction.occurredAtEpochMillis,
                description = transaction.description,
                isExcludedFromTotals = transaction.isExcludedFromTotals,
                isHidden = transaction.isHidden,
                merchantName = transaction.merchantName,
                categoryId = transaction.categoryId
            ) == 1
        ) { "This transaction can no longer be edited through the general workflow." }
    }

    suspend fun setHidden(id: String, hidden: Boolean) = dao.setHidden(id, hidden)

    suspend fun setExcluded(id: String, excluded: Boolean) {
        val transaction = requireNotNull(dao.findById(id)) { "Transaction not found." }
        require(transaction.transferId == null) {
            "Transfer fees are managed by their owning transfer and cannot be changed independently."
        }
        require(transaction.statementImportEntryId == null) {
            "Imported transactions can only be removed from totals by reversing their statement batch."
        }
        require(transaction.transactionType != TransactionType.ADJUSTMENT) {
            "Balance adjustments cannot be excluded from the ledger. Reverse them with an audit reason instead."
        }
        if (excluded && transaction.transactionType == TransactionType.EXPENSE &&
            dao.findActiveRefundsForOriginal(id).isNotEmpty()
        ) {
            throw IllegalArgumentException("An expense with recorded refunds cannot be excluded from totals.")
        }
        require(dao.setExcluded(id, excluded) == 1) {
            "This transaction can no longer be updated."
        }
    }

    suspend fun delete(id: String): Boolean = dao.deleteIndependent(id) > 0
}
