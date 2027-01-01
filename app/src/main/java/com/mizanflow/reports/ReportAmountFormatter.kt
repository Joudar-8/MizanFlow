package com.mizanflow.reports

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

internal fun formatReportAmount(
    amount: BigDecimal,
    currencyCode: String,
    locale: Locale
): String {
    val fractionDigits = runCatching {
        Currency.getInstance(currencyCode.uppercase(Locale.ROOT)).defaultFractionDigits
    }.getOrDefault(2).coerceIn(0, 3)

    val numberFormat = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = true
        minimumFractionDigits = fractionDigits
        maximumFractionDigits = fractionDigits
        roundingMode = RoundingMode.HALF_UP
    }
    return "${numberFormat.format(amount)} $currencyCode"
}
