package com.mizanflow.domain.ledger

import java.math.BigDecimal

/**
 * Pure, currency-safe ledger calculation. This layer has no Room or Android dependencies.
 * Amounts are positive magnitudes; transaction type determines their accounting direction.
 */
data class LedgerAccount(
    val id: String,
    val currencyCode: String,
    val openingBalance: BigDecimal
)

data class LedgerTransaction(
    val id: String,
    val accountId: String,
    val type: TransactionKind,
    val amount: BigDecimal,
    val currencyCode: String,
    val isExcludedFromTotals: Boolean = false,
    val isVoided: Boolean = false,
    val adjustmentDirection: LedgerAdjustmentDirection? = null
)

enum class LedgerAdjustmentDirection { CREDIT, DEBIT }

enum class TransactionKind {
    INCOME,
    EXPENSE,
    REFUND,
    /** Reserved until the data model records an explicit debit/credit direction. */
    ADJUSTMENT,
    /** Transfers must be supplied as LedgerTransfer, never as ordinary transactions. */
    INTERNAL_TRANSFER
}

data class LedgerTransfer(
    val id: String,
    val sourceAccountId: String,
    val destinationAccountId: String,
    val sourceAmount: BigDecimal,
    val destinationAmount: BigDecimal,
    val sourceCurrencyCode: String,
    val destinationCurrencyCode: String,
    val isHidden: Boolean = false,
    val isVoided: Boolean = false
)

data class CurrencyTotals(
    val income: BigDecimal = BigDecimal.ZERO,
    val expenses: BigDecimal = BigDecimal.ZERO,
    val refunds: BigDecimal = BigDecimal.ZERO
) {
    /** Expenses after refunds, without mixing currencies. */
    val netExpenses: BigDecimal
        get() = expenses.subtract(refunds)
}

data class LedgerResult(
    val balancesByAccountId: Map<String, BigDecimal>,
    val totalsByCurrency: Map<String, CurrencyTotals>
)

object LedgerEngine {
    fun calculate(
        accounts: List<LedgerAccount>,
        transactions: List<LedgerTransaction>,
        transfers: List<LedgerTransfer>
    ): LedgerResult {
        val accountsById = accounts.associateBy { it.id }
        require(accountsById.size == accounts.size) { "Account IDs must be unique." }

        val balances = accounts.associate { account ->
            require(account.id.isNotBlank()) { "Account ID cannot be blank." }
            require(isCurrencyCode(account.currencyCode)) { "Invalid account currency: ${account.currencyCode}" }
            account.id to account.openingBalance
        }.toMutableMap()

        val totals = mutableMapOf<String, CurrencyTotals>()

        transactions.forEach { transaction ->
            require(transaction.id.isNotBlank()) { "Transaction ID cannot be blank." }
            val account = accountsById[transaction.accountId]
                ?: throw IllegalArgumentException("Transaction ${transaction.id} references an unknown account.")
            require(transaction.currencyCode == account.currencyCode) {
                "Transaction ${transaction.id} currency does not match its account."
            }
            require(transaction.amount.signum() > 0) { "Transaction amounts must be positive." }
            if (transaction.isVoided || transaction.isExcludedFromTotals) return@forEach

            when (transaction.type) {
                TransactionKind.INCOME -> {
                    balances[account.id] = balances.getValue(account.id).add(transaction.amount)
                    val current = totals[account.currencyCode] ?: CurrencyTotals()
                    totals[account.currencyCode] = current.copy(income = current.income.add(transaction.amount))
                }
                TransactionKind.EXPENSE -> {
                    balances[account.id] = balances.getValue(account.id).subtract(transaction.amount)
                    val current = totals[account.currencyCode] ?: CurrencyTotals()
                    totals[account.currencyCode] = current.copy(expenses = current.expenses.add(transaction.amount))
                }
                TransactionKind.REFUND -> {
                    balances[account.id] = balances.getValue(account.id).add(transaction.amount)
                    val current = totals[account.currencyCode] ?: CurrencyTotals()
                    totals[account.currencyCode] = current.copy(refunds = current.refunds.add(transaction.amount))
                }
                TransactionKind.ADJUSTMENT -> {
                    when (transaction.adjustmentDirection) {
                        LedgerAdjustmentDirection.CREDIT ->
                            balances[account.id] = balances.getValue(account.id).add(transaction.amount)
                        LedgerAdjustmentDirection.DEBIT ->
                            balances[account.id] = balances.getValue(account.id).subtract(transaction.amount)
                        null -> throw IllegalArgumentException(
                            "Adjustment transactions need an explicit debit or credit direction."
                        )
                    }
                }
                TransactionKind.INTERNAL_TRANSFER ->
                    throw IllegalArgumentException("Use a transfer record for internal transfers.")
            }
        }

        transfers.forEach { transfer ->
            require(transfer.id.isNotBlank()) { "Transfer ID cannot be blank." }
            val source = accountsById[transfer.sourceAccountId]
                ?: throw IllegalArgumentException("Transfer ${transfer.id} references an unknown source account.")
            val destination = accountsById[transfer.destinationAccountId]
                ?: throw IllegalArgumentException("Transfer ${transfer.id} references an unknown destination account.")
            require(source.id != destination.id) { "A transfer must use two different accounts." }
            require(transfer.sourceCurrencyCode == source.currencyCode) {
                "Transfer ${transfer.id} source currency does not match its account."
            }
            require(transfer.destinationCurrencyCode == destination.currencyCode) {
                "Transfer ${transfer.id} destination currency does not match its account."
            }
            require(transfer.sourceAmount.signum() > 0 && transfer.destinationAmount.signum() > 0) {
                "Transfer amounts must be positive."
            }
            // Hidden affects activity visibility only. A voided transfer has no ledger effect.
            if (transfer.isVoided) return@forEach

            balances[source.id] = balances.getValue(source.id).subtract(transfer.sourceAmount)
            balances[destination.id] = balances.getValue(destination.id).add(transfer.destinationAmount)
        }

        return LedgerResult(balances.toMap(), totals.toMap())
    }

    private fun isCurrencyCode(value: String): Boolean =
        value.length == 3 && value.all { it in 'A'..'Z' }
}
