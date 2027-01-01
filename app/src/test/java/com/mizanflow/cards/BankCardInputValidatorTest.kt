package com.mizanflow.cards

import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class BankCardInputValidatorTest {
    @Test fun acceptsValidMaskedCardMetadata() {
        assertNull(BankCardInputValidator.validate("Daily card", "PHYSICAL", "DEBIT", "VISA", "EUR", "1234", "8", "2028"))
    }

    @Test fun rejectsAnythingOtherThanFourDigits() {
        assertNotNull(BankCardInputValidator.validate("Card", "VIRTUAL", "CREDIT", "MASTERCARD", "EUR", "12345", "", ""))
        assertNotNull(BankCardInputValidator.validate("Card", "VIRTUAL", "CREDIT", "MASTERCARD", "EUR", "12a4", "", ""))
    }

    @Test fun linkedCardCurrencyMustMatchAccountCurrency() {
        assertNull(BankCardInputValidator.validateLinkedAccountCurrency("EUR", "EUR"))
        assertNotNull(BankCardInputValidator.validateLinkedAccountCurrency("USD", "EUR"))
    }

    @Test fun expiryMustBeCompleteAndValid() {
        assertNotNull(BankCardInputValidator.validate("Card", "PHYSICAL", "PREPAID", "OTHER", "EUR", "1234", "13", "2028"))
        assertNotNull(BankCardInputValidator.validate("Card", "PHYSICAL", "PREPAID", "OTHER", "EUR", "1234", "8", ""))
    }
}
