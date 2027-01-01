package com.mizanflow.transactions

/**
 * Keeps an edit from silently reinterpreting a historical amount in another currency.
 * Archived accounts are valid only when they are the transaction's existing account.
 */
object TransactionEditValidator {
    fun validateAccountSelection(
        originalAccountId: String,
        originalCurrencyCode: String,
        selectedAccountId: String,
        selectedCurrencyCode: String,
        selectedAccountIsArchived: Boolean
    ): String? {
        if (selectedCurrencyCode != originalCurrencyCode) {
            return "The account currency cannot be changed while editing a transaction."
        }
        if (selectedAccountIsArchived && selectedAccountId != originalAccountId) {
            return "A transaction can only remain on its original archived account."
        }
        return null
    }
}
