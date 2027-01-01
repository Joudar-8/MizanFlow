package com.mizanflow.accounts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountInputValidatorTest {
    @Test
    fun acceptsValidBankAccount() {
        assertNull(AccountInputValidator.validate("Main account", "Bank", "EUR", "120.50"))
    }

    @Test
    fun rejectsBlankName() {
        assertEquals(
            "Enter an account name.",
            AccountInputValidator.validate("  ", "Bank", "EUR", "0")
        )
    }

    @Test
    fun rejectsUnsupportedCurrency() {
        assertEquals(
            "Choose a supported currency.",
            AccountInputValidator.validate("Cash", "Cash", "XYZ", "0")
        )
    }

    @Test
    fun rejectsChangingAnExistingAccountsCurrency() {
        assertEquals(
            "An account's currency cannot be changed after creation. Add a new account in the other currency instead.",
            AccountInputValidator.validate("Main account", "Bank", "USD", "120.50", "EUR")
        )
    }

    @Test
    fun allowsKeepingAnExistingAccountsCurrency() {
        assertNull(AccountInputValidator.validate("Main account", "Bank", "EUR", "120.50", "EUR"))
    }

    @Test
    fun rejectsMoreThanFourDecimalPlaces() {
        assertEquals(
            "Use no more than 4 decimal places.",
            AccountInputValidator.validate("Wallet", "Cash", "EUR", "1.12345")
        )
    }

    @Test
    fun normalizesWithoutFloatingPointArithmetic() {
        assertEquals("0.3", AccountInputValidator.normalizeAmount("0.3000"))
    }
}
