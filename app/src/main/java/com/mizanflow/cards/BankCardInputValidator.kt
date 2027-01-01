package com.mizanflow.cards

object BankCardInputValidator {
    private val forms = setOf("PHYSICAL", "VIRTUAL")
    private val usageTypes = setOf("DEBIT", "CREDIT", "PREPAID")
    private val networks = setOf("VISA", "MASTERCARD", "OTHER")
    private val statuses = setOf("ACTIVE", "BLOCKED", "EXPIRED")

    fun validate(
        displayName: String,
        cardForm: String,
        usageType: String,
        network: String,
        currencyCode: String,
        lastFour: String,
        expiryMonth: String,
        expiryYear: String
    ): String? {
        if (displayName.isBlank()) return "Enter a card name."
        if (cardForm !in forms || usageType !in usageTypes || network !in networks) return "Choose valid card details."
        if (currencyCode !in setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")) return "Choose a supported currency."
        if (!lastFour.matches(Regex("\\d{4}"))) return "Enter exactly the last four digits."
        if (expiryMonth.isNotBlank() && (expiryMonth.toIntOrNull()?.let { it in 1..12 } != true)) return "Expiry month must be between 1 and 12."
        if (expiryYear.isNotBlank() && (expiryYear.length != 4 || expiryYear.toIntOrNull() == null)) return "Enter a four-digit expiry year."
        if (expiryMonth.isBlank() != expiryYear.isBlank()) return "Enter both expiry month and year, or leave both empty."
        return null
    }

    fun validateLinkedAccountCurrency(cardCurrency: String, accountCurrency: String): String? =
        if (cardCurrency == accountCurrency) null
        else "The card currency must match its linked account currency."

    fun status(value: String): String = value.takeIf { it in statuses } ?: "ACTIVE"
}
