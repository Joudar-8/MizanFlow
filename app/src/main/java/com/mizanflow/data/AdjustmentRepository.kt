package com.mizanflow.data

import androidx.room.withTransaction
import com.mizanflow.data.local.AdjustmentDirection
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import java.math.BigDecimal
import java.util.UUID

/** Creates and reverses balance-only corrections with an immutable audit trail. */
class AdjustmentRepository(private val database: FinanceDatabase) {
    suspend fun create(
        accountId: String,
        rawAmount: String,
        direction: AdjustmentDirection,
        reason: String,
        description: String? = null,
        occurredAtEpochMillis: Long = System.currentTimeMillis()
    ): TransactionEntity = database.withTransaction {
        val account = requireNotNull(database.accountDao().findById(accountId)) {
            "Account was not found."
        }
        require(!account.isArchived) { "Choose an active account." }

        val amount = rawAmount.trim().toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Enter a valid adjustment amount.")
        require(amount.signum() > 0) { "Adjustment amount must be greater than zero." }
        require(amount.stripTrailingZeros().scale() <= currencyScale(account.currencyCode)) {
            "Adjustment amount exceeds the currency decimal precision."
        }
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "Enter a reason for this adjustment." }

        val adjustment = TransactionEntity(
            id = UUID.randomUUID().toString(),
            accountId = account.id,
            transactionType = TransactionType.ADJUSTMENT,
            amount = amount.stripTrailingZeros().toPlainString(),
            currencyCode = account.currencyCode,
            occurredAtEpochMillis = occurredAtEpochMillis,
            description = description?.trim()?.takeIf(String::isNotEmpty),
            adjustmentDirection = direction,
            adjustmentReason = cleanReason
        )
        database.transactionDao().insert(adjustment)
        adjustment
    }

    suspend fun void(adjustmentId: String, reason: String): Boolean = database.withTransaction {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "Enter a reason for reversing this adjustment." }
        val adjustment = requireNotNull(database.transactionDao().findById(adjustmentId)) {
            "Adjustment was not found."
        }
        require(adjustment.transactionType == TransactionType.ADJUSTMENT &&
            adjustment.adjustmentDirection != null && !adjustment.isVoided
        ) { "Only an active adjustment can be reversed." }
        database.transactionDao().voidAdjustment(
            id = adjustmentId,
            voidedAt = System.currentTimeMillis(),
            reason = cleanReason
        ) > 0
    }

    private fun currencyScale(currency: String): Int = if (currency == "IQD") 3 else 2
}
