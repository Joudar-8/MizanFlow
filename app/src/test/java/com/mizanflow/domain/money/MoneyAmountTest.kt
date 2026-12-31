package com.mizanflow.domain.money

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class MoneyAmountTest {
    @Test
    fun decimalAdditionDoesNotIntroduceBinaryFloatingPointError() {
        val result = MoneyAmount.parse("0.10") + MoneyAmount.parse("0.20")

        assertEquals(0, result.value.compareTo(BigDecimal("0.30")))
    }

    @Test
    fun equalValuesWithDifferentScalesCompareAsZero() {
        val result = MoneyAmount.parse("10.00") - MoneyAmount.parse("10")

        assertEquals(true, result.isZero())
    }
}
