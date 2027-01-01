package com.mizanflow.data

import com.mizanflow.data.local.AccountEntity
import com.mizanflow.data.local.TransferEntity
import com.mizanflow.data.local.TransferPurpose
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Validates transfer invariants against persisted account records.
 * This is deliberately enforced below the UI so every caller gets the same protection.
 */
internal object TransferPersistenceValidator {
    private val supportedCurrencies = setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")

    fun validate(transfer: TransferEntity, source: AccountEntity, destination: AccountEntity) {
        require(transfer.id.isNotBlank()) { "Transfer ID cannot be blank." }
        require(source.id == transfer.sourceAccountId) { "Source account does not match the transfer." }
        require(destination.id == transfer.destinationAccountId) { "Destination account does not match the transfer." }
        require(source.id != destination.id) { "A transfer must use two different accounts." }
        require(!source.isArchived && !destination.isArchived) { "Archived accounts cannot be used for new transfers." }
        if (transfer.purpose == TransferPurpose.CASH_WITHDRAWAL) {
            require(!source.accountType.equals("Cash", ignoreCase = true)) { "Choose a non-cash source account for a cash withdrawal." }
            require(destination.accountType.equals("Cash", ignoreCase = true)) { "Cash withdrawals must go into a Cash account." }
            require(source.currencyCode == destination.currencyCode) {
                "Cash withdrawals must use accounts with the same currency."
            }
        }
        require(source.currencyCode in supportedCurrencies && destination.currencyCode in supportedCurrencies) {
            "Choose supported account currencies."
        }
        require(transfer.sourceCurrencyCode == source.currencyCode) { "Source currency does not match the source account." }
        require(transfer.destinationCurrencyCode == destination.currencyCode) { "Destination currency does not match the destination account." }
        require(transfer.feeCurrencyCode == source.currencyCode) { "Transfer fee currency must match the source account." }

        val sourceAmount = positiveAmount(transfer.sourceAmount, "Source amount", source.currencyCode)
        val destinationAmount = positiveAmount(transfer.destinationAmount, "Destination amount", destination.currencyCode)
        val rate = transfer.exchangeRate.toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Enter a valid exchange rate.")
        require(rate.signum() > 0 && rate.scale() <= 8) { "Exchange rate must be positive and use no more than eight decimal places." }

        val fee = transfer.feeAmount.toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Enter a valid transfer fee.")
        require(fee.signum() >= 0 && fee.scale() <= currencyScale(source.currencyCode)) {
            "Transfer fee cannot be negative or exceed the source currency decimal precision."
        }

        if (source.currencyCode == destination.currencyCode) {
            require(sourceAmount.compareTo(destinationAmount) == 0) {
                "Same-currency transfers must send and receive the same amount."
            }
            require(rate.compareTo(BigDecimal.ONE) == 0) {
                "Same-currency transfers must use an exchange rate of 1."
            }
        } else {
            val expected = sourceAmount.multiply(rate).setScale(currencyScale(destination.currencyCode), RoundingMode.HALF_UP)
            require(expected.compareTo(destinationAmount) == 0) {
                "Destination amount does not match the exchange rate and currency rounding rules."
            }
        }
    }

    private fun positiveAmount(raw: String, label: String, currency: String): BigDecimal {
        val value = raw.toBigDecimalOrNull() ?: throw IllegalArgumentException("$label is invalid.")
        require(value.signum() > 0 && value.scale() <= currencyScale(currency)) {
            "$label must be positive and respect the currency decimal precision."
        }
        return value
    }

    private fun currencyScale(currency: String): Int = when (currency) {
        "IQD" -> 3
        "HUF" -> 2
        else -> 2
    }
}
