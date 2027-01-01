package com.mizanflow.transactions

import java.math.BigDecimal

object TransactionInputValidator {
    private val currencies = setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")

    fun validateAmount(amount: String, currencyCode: String): String? {
        val value = amount.trim().toBigDecimalOrNull() ?: return "Enter a valid amount."
        if (value <= BigDecimal.ZERO) return "Amount must be greater than zero."
        if (value.scale() > 4) return "Use no more than four decimal places."
        if (currencyCode !in currencies) return "Choose a supported currency."
        return null
    }

    fun validateTransfer(
        sourceAccountId: String, destinationAccountId: String,
        sourceAmount: String, destinationAmount: String,
        sourceCurrency: String, destinationCurrency: String,
        exchangeRate: String, feeAmount: String, feeCurrency: String
    ): String? {
        if (sourceAccountId.isBlank() || destinationAccountId.isBlank()) return "Choose both accounts."
        if (sourceAccountId == destinationAccountId) return "Source and destination accounts must be different."
        validateTransferAmount(sourceAmount, sourceCurrency, "Source amount")?.let { return it }
        validateTransferAmount(destinationAmount, destinationCurrency, "Destination amount")?.let { return it }
        val rate = exchangeRate.toBigDecimalOrNull() ?: return "Enter a valid exchange rate."
        if (rate <= BigDecimal.ZERO || rate.scale() > 8) return "Exchange rate must be positive (up to 8 decimals)."
        val fee = feeAmount.toBigDecimalOrNull() ?: return "Enter a valid fee amount."
        if (fee < BigDecimal.ZERO || fee.scale() > currencyScale(sourceCurrency)) return "Fee cannot be negative or exceed the source currency decimal precision."
        if (feeCurrency !in currencies) return "Choose a supported fee currency."
        if (fee.signum() > 0 && feeCurrency != sourceCurrency) return "Transfer fee must use the source account currency for now."
        val source = sourceAmount.toBigDecimal()
        val destination = destinationAmount.toBigDecimal()
        if (sourceCurrency == destinationCurrency) {
            if (source.compareTo(destination) != 0) return "For same-currency transfers, sent and received amounts must match."
            if (rate.compareTo(BigDecimal.ONE) != 0) return "Same-currency transfers must use an exchange rate of 1."
        } else {
            val scale = currencyScale(destinationCurrency)
            val expected = source.multiply(rate).setScale(scale, java.math.RoundingMode.HALF_UP)
            if (expected.compareTo(destination) != 0) return "Received amount does not match the entered exchange rate."
        }
        return null
    }

    private fun validateTransferAmount(raw: String, currency: String, label: String): String? {
        validateAmount(raw, currency)?.let { return it }
        val value = raw.trim().toBigDecimal()
        return if (value.scale() > currencyScale(currency)) {
            "$label exceeds the currency decimal precision."
        } else null
    }

    private fun currencyScale(currency: String): Int = when (currency) {
        "IQD" -> 3
        else -> 2
    }
}
