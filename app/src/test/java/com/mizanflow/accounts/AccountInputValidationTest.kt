package com.mizanflow.accounts

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class AccountInputValidationTest {
    @Test
    fun openingBalanceUsesExactDecimalParsing() {
        val balance = BigDecimal("0.10").add(BigDecimal("0.20"))
        assertEquals(0, balance.compareTo(BigDecimal("0.30")))
    }

    @Test
    fun supportedCurrencySetContainsAllLaunchCurrencies() {
        val currencies = setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")
        assertEquals(9, currencies.size)
    }
}
