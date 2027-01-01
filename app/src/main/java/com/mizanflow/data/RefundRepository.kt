package com.mizanflow.data

import androidx.room.withTransaction
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import java.math.BigDecimal
import java.util.UUID

/**
 * Owns refund creation and reversal so callers cannot bypass the original-expense limit.
 * All cumulative calculations use BigDecimal in the same currency.
 */
class RefundRepository(private val database: FinanceDatabase) {
    suspend fun createRefund(
        originalTransactionId: String,
        refundAccountId: String,
        rawAmount: String,
        description: String? = null,
        occurredAtEpochMillis: Long = System.currentTimeMillis()
    ): TransactionEntity = database.withTransaction {
        val dao = database.transactionDao()
        val original = requireNotNull(dao.findById(originalTransactionId)) {
            "Original expense was not found."
        }
        require(original.transactionType == TransactionType.EXPENSE) {
            "Only an expense can receive a refund."
        }
        require(original.transferId == null) {
            "Transfer fees cannot be refunded independently."
        }
        require(!original.isExcludedFromTotals && !original.isVoided) {
            "Excluded or voided expenses cannot receive a refund."
        }
        val originalAmount = original.amount.toBigDecimalOrNull()
            ?: throw IllegalArgumentException("The original expense amount is invalid.")
        require(originalAmount.signum() > 0) { "The original expense amount must be positive." }

        val originalAccount = requireNotNull(database.accountDao().findById(original.accountId)) {
            "The original expense account was not found."
        }
        require(original.currencyCode == originalAccount.currencyCode) {
            "Original expense currency does not match its account."
        }

        val refundAccount = requireNotNull(database.accountDao().findById(refundAccountId)) {
            "Refund account was not found."
        }
        require(!refundAccount.isArchived) { "Choose an active refund account." }
        require(refundAccount.currencyCode == original.currencyCode) {
            "Refund account must use the original expense currency."
        }

        val amount = rawAmount.trim().toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Enter a valid refund amount.")
        require(amount.signum() > 0) { "Refund amount must be greater than zero." }
        require(amount.stripTrailingZeros().scale() <= currencyScale(original.currencyCode)) {
            "Refund amount exceeds the currency decimal precision."
        }

        // Count all non-voided refunds, including excluded ones: excluding a record from
        // reports must not pretend that money was never refunded.
        val alreadyRefunded = dao.findActiveRefundsForOriginal(originalTransactionId)
            .fold(BigDecimal.ZERO) { total, refund ->
                require(refund.currencyCode == original.currencyCode) {
                    "An existing refund has an inconsistent currency."
                }
                total.add(refund.amount.toBigDecimal())
            }
        require(alreadyRefunded.add(amount) <= originalAmount) {
            "Total refunds cannot exceed the original expense amount."
        }

        val refund = TransactionEntity(
            id = UUID.randomUUID().toString(),
            accountId = refundAccount.id,
            transactionType = TransactionType.REFUND,
            amount = amount.stripTrailingZeros().toPlainString(),
            currencyCode = original.currencyCode,
            occurredAtEpochMillis = occurredAtEpochMillis,
            description = description?.trim()?.takeIf(String::isNotEmpty),
            originalTransactionId = original.id
        )
        dao.insert(refund)
        refund
    }

    suspend fun voidRefund(refundId: String, reason: String): Boolean = database.withTransaction {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "Enter a short reason for reversing this refund." }
        val refund = requireNotNull(database.transactionDao().findById(refundId)) {
            "Refund was not found."
        }
        require(refund.transactionType == TransactionType.REFUND && refund.originalTransactionId != null) {
            "Only a linked refund can be reversed here."
        }
        database.transactionDao().voidRefund(
            id = refundId,
            voidedAt = System.currentTimeMillis(),
            reason = cleanReason
        ) > 0
    }

    private fun currencyScale(currency: String): Int = if (currency == "IQD") 3 else 2
}
