package com.mizanflow.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionEditValidatorTest {
    @Test fun acceptsOriginalArchivedAccount() {
        assertNull(
            TransactionEditValidator.validateAccountSelection(
                "old-account", "EUR", "old-account", "EUR", true
            )
        )
    }

    @Test fun acceptsActiveAccountWithSameCurrency() {
        assertNull(
            TransactionEditValidator.validateAccountSelection(
                "old-account", "EUR", "new-account", "EUR", false
            )
        )
    }

    @Test fun rejectsDifferentCurrencyEvenWhenAccountIsActive() {
        assertEquals(
            "The account currency cannot be changed while editing a transaction.",
            TransactionEditValidator.validateAccountSelection(
                "old-account", "EUR", "new-account", "USD", false
            )
        )
    }

    @Test fun rejectsDifferentArchivedAccount() {
        assertEquals(
            "A transaction can only remain on its original archived account.",
            TransactionEditValidator.validateAccountSelection(
                "old-account", "EUR", "other-archived-account", "EUR", true
            )
        )
    }
}
