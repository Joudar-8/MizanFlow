package com.mizanflow.domain.money

import java.math.BigDecimal

/**
 * Exact decimal arithmetic for monetary values.
 * Currency conversion and rounding policies belong to explicit use cases.
 */
data class MoneyAmount private constructor(val value: BigDecimal) {
    operator fun plus(other: MoneyAmount): MoneyAmount =
        MoneyAmount(value.add(other.value))

    operator fun minus(other: MoneyAmount): MoneyAmount =
        MoneyAmount(value.subtract(other.value))

    fun isZero(): Boolean = value.compareTo(BigDecimal.ZERO) == 0

    companion object {
        fun parse(value: String): MoneyAmount =
            MoneyAmount(BigDecimal(value))

        fun of(value: BigDecimal): MoneyAmount =
            MoneyAmount(value)
    }
}
