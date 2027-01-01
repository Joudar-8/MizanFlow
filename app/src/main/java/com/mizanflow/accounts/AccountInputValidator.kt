package com.mizanflow.accounts

import java.math.BigDecimal

object AccountInputValidator {
    val supportedCurrencies = setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")
    val supportedAccountTypes = setOf("Bank", "Cash", "Credit Card", "Debit Card", "Savings", "E-wallet", "Other")

    fun validate(
        name: String,
        type: String,
        currency: String,
        openingBalance: String,
        originalCurrencyCode: String? = null
    ): String? {
        if (name.trim().isEmpty()) return "Enter an account name."
        if (type !in supportedAccountTypes) return "Choose a supported account type."
        if (currency !in supportedCurrencies) return "Choose a supported currency."
        if (originalCurrencyCode != null && currency != originalCurrencyCode) {
            return "An account's currency cannot be changed after creation. Add a new account in the other currency instead."
        }
        val amount = openingBalance.trim().toBigDecimalOrNull()
            ?: return "Enter a valid opening balance."
        if (amount.scale() > 4) return "Use no more than 4 decimal places."
        return null
    }

    fun normalizeAmount(value: String): String =
        BigDecimal(value.trim()).stripTrailingZeros().toPlainString()
}
