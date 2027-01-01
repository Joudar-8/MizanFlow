package com.mizanflow.reports

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class ReportAmountFormatterTest {
    @Test
    fun formatsGroupingAndDecimalsForEnglishLocale() {
        assertEquals(
            "1,234.50 EUR",
            formatReportAmount(BigDecimal("1234.5"), "EUR", Locale.US)
        )
    }

    @Test
    fun formatsGroupingAndDecimalsForGermanLocale() {
        assertEquals(
            "1.234,50 EUR",
            formatReportAmount(BigDecimal("1234.5"), "EUR", Locale.GERMANY)
        )
    }

    @Test
    fun preservesThreeDecimalCurrencies() {
        assertEquals(
            "1,234.567 IQD",
            formatReportAmount(BigDecimal("1234.567"), "IQD", Locale.US)
        )
    }

    @Test
    fun usesSafeTwoDecimalFallbackWhenCurrencyHasNoDefinedScale() {
        assertEquals(
            "1,234.50 XXX",
            formatReportAmount(BigDecimal("1234.5"), "XXX", Locale.US)
        )
    }

    @Test
    fun roundsZeroDecimalCurrenciesUsingHalfUp() {
        assertEquals(
            "1,235 JPY",
            formatReportAmount(BigDecimal("1234.5"), "JPY", Locale.US)
        )
    }
}
