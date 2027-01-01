package com.mizanflow.data

import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.TransactionEntity
import com.mizanflow.data.local.TransactionType
import com.mizanflow.data.local.TransferEntity
import com.mizanflow.domain.ledger.LedgerAccount
import com.mizanflow.domain.ledger.LedgerAdjustmentDirection
import com.mizanflow.domain.ledger.LedgerEngine
import com.mizanflow.domain.ledger.LedgerResult
import com.mizanflow.domain.ledger.LedgerTransaction
import com.mizanflow.domain.ledger.LedgerTransfer
import com.mizanflow.domain.ledger.TransactionKind
import java.math.BigDecimal

/**
 * Converts persisted Room rows into the domain ledger without changing their meaning.
 * Invalid or unsupported financial records fail explicitly instead of silently corrupting balances.
 */
object LedgerDataMapper {
    fun calculate(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        transfers: List<TransferEntity>
    ): LedgerResult {
        val ledgerAccounts = accounts.map { account ->
            LedgerAccount(
                id = account.id,
                currencyCode = account.currencyCode,
                openingBalance = decimal(account.openingBalance, "opening balance for account ${account.id}")
            )
        }

        val ledgerTransactions = transactions.map { transaction ->
            LedgerTransaction(
                id = transaction.id,
                accountId = transaction.accountId,
                type = transaction.transactionType.toLedgerKind(),
                amount = decimal(transaction.amount, "amount for transaction ${transaction.id}"),
                currencyCode = transaction.currencyCode,
                isExcludedFromTotals = transaction.isExcludedFromTotals,
                isVoided = transaction.isVoided,
                adjustmentDirection = transaction.adjustmentDirection?.let {
                    when (it) {
                        com.mizanflow.data.local.AdjustmentDirection.CREDIT -> LedgerAdjustmentDirection.CREDIT
                        com.mizanflow.data.local.AdjustmentDirection.DEBIT -> LedgerAdjustmentDirection.DEBIT
                    }
                }
            )
        }

        val ledgerTransfers = transfers.map { transfer ->
            LedgerTransfer(
                id = transfer.id,
                sourceAccountId = transfer.sourceAccountId,
                destinationAccountId = transfer.destinationAccountId,
                sourceAmount = decimal(transfer.sourceAmount, "source amount for transfer ${transfer.id}"),
                destinationAmount = decimal(transfer.destinationAmount, "destination amount for transfer ${transfer.id}"),
                sourceCurrencyCode = transfer.sourceCurrencyCode,
                destinationCurrencyCode = transfer.destinationCurrencyCode,
                isHidden = transfer.isHidden,
                isVoided = transfer.isVoided
            )
        }

        return LedgerEngine.calculate(ledgerAccounts, ledgerTransactions, ledgerTransfers)
    }

    private fun TransactionType.toLedgerKind(): TransactionKind = when (this) {
        TransactionType.INCOME -> TransactionKind.INCOME
        TransactionType.EXPENSE -> TransactionKind.EXPENSE
        TransactionType.REFUND -> TransactionKind.REFUND
        TransactionType.ADJUSTMENT -> TransactionKind.ADJUSTMENT
        TransactionType.INTERNAL_TRANSFER -> TransactionKind.INTERNAL_TRANSFER
    }

    private fun decimal(value: String, field: String): BigDecimal =
        value.toBigDecimalOrNull() ?: throw IllegalArgumentException("Invalid decimal $field.")
}
