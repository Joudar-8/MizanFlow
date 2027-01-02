package com.mizanflow.domain.statementimport

import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.time.chrono.IsoEra
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

data class CsvStatementTable(
    val headers: List<String>,
    val rows: List<List<String>>,
    val delimiter: Char
)

/**
 * Small strict CSV reader for bank exports. It supports quoted delimiters,
 * escaped quotes, CRLF/LF, and line breaks inside quoted cells.
 */
object StatementCsvParser {
    fun parse(source: String, delimiterOverride: Char? = null): CsvStatementTable {
        val text = source.removePrefix("\uFEFF")
        require(text.isNotBlank()) { "The selected statement file is empty." }
        require(text.length <= 10_000_000) { "The statement file is too large to preview safely (10 MB maximum)." }
        val delimiter = delimiterOverride ?: detectDelimiter(text)
        require(delimiter in listOf(',', ';', '\t', '|')) { "Unsupported CSV delimiter." }

        val records = mutableListOf<List<String>>()
        val record = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var quoteClosed = false
        var index = 0

        fun finishField() {
            record += field.toString()
            field.setLength(0)
            quoteClosed = false
        }
        fun finishRecord() {
            finishField()
            if (record.any { it.isNotBlank() }) records += record.toList()
            record.clear()
        }

        while (index < text.length) {
            val char = text[index]
            if (inQuotes) {
                when {
                    char == '"' && index + 1 < text.length && text[index + 1] == '"' -> {
                        field.append('"')
                        index++
                    }
                    char == '"' -> {
                        inQuotes = false
                        quoteClosed = true
                    }
                    else -> field.append(char)
                }
            } else {
                when {
                    char == '"' && field.isEmpty() && !quoteClosed -> inQuotes = true
                    char == delimiter -> finishField()
                    char == '\n' -> finishRecord()
                    char == '\r' -> {
                        finishRecord()
                        if (index + 1 < text.length && text[index + 1] == '\n') index++
                    }
                    quoteClosed && !char.isWhitespace() ->
                        throw IllegalArgumentException("Unexpected character after a closing quote.")
                    char == '"' ->
                        throw IllegalArgumentException("A quote appeared inside an unquoted CSV field.")
                    else -> field.append(char)
                }
            }
            index++
        }
        require(!inQuotes) { "The CSV file contains an unclosed quoted field." }
        if (field.isNotEmpty() || record.isNotEmpty() || quoteClosed) finishRecord()
        require(records.size <= 50_001) { "The statement contains too many rows to preview at once (50,000 maximum)." }
        require(records.size >= 2) { "The CSV file must contain a header and at least one data row." }

        val headers = records.first().map(String::trim)
        require(headers.any(String::isNotEmpty)) { "The CSV header row is empty." }
        return CsvStatementTable(headers, records.drop(1), delimiter)
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val candidates = listOf(',', ';', '\t', '|')
        val counts = candidates.associateWith { candidate ->
            var quoted = false
            var count = 0
            var i = 0
            while (i < firstLine.length) {
                when {
                    firstLine[i] == '"' && quoted && i + 1 < firstLine.length && firstLine[i + 1] == '"' -> i++
                    firstLine[i] == '"' -> quoted = !quoted
                    firstLine[i] == candidate && !quoted -> count++
                }
                i++
            }
            count
        }
        return candidates.maxByOrNull { counts[it] ?: 0 }
            ?.takeIf { (counts[it] ?: 0) > 0 }
            ?: throw IllegalArgumentException("Could not detect the CSV column separator.")
    }
}

/**
 * Detects a statement date format only when every non-empty sample parses
 * consistently. Day/month ambiguity is surfaced instead of guessed.
 */
sealed interface StatementDateDetection {
    data class Detected(val pattern: String) : StatementDateDetection
    data class Ambiguous(val patterns: List<String>) : StatementDateDetection
    data object Unsupported : StatementDateDetection
}

object StatementDateFormatDetector {
    val supportedPatterns = listOf(
        "dd.MM.uuuu",
        "dd/MM/uuuu",
        "MM/dd/uuuu",
        "uuuu-MM-dd",
        "dd.MM.uuuu HH:mm:ss",
        "dd/MM/uuuu HH:mm:ss",
        "MM/dd/uuuu HH:mm:ss",
        "uuuu-MM-dd HH:mm:ss",
        "uuuu-MM-dd'T'HH:mm:ss",
        "uuuu-MM-dd HH:mm:ss",
        "uuuu-MM-dd HH:mm:ss.SSS",
        "dd.MM.uuuu HH:mm:ss.SSS",
        "dd/MM/uuuu HH:mm:ss.SSS",
        "MM/dd/uuuu HH:mm:ss.SSS",
        "uuuu-MM-dd'T'HH:mm:ssXXX",
        "uuuu-MM-dd'T'HH:mm:ss.SSSXXX"
    )

    fun detect(values: List<String>): StatementDateDetection {
        val samples = values.map(String::trim).filter(String::isNotEmpty)
        if (samples.isEmpty()) return StatementDateDetection.Unsupported
        val matches = supportedPatterns.mapNotNull { pattern ->
            val formatter = runCatching { strictDateFormatter(pattern) }.getOrNull() ?: return@mapNotNull null
            val dates = samples.map { value ->
                runCatching { parseStatementDate(value, formatter, ZoneId.of("UTC")).first }.getOrNull()
            }
            if (dates.all { it != null }) pattern to dates.filterNotNull() else null
        }
        if (matches.isEmpty()) return StatementDateDetection.Unsupported
        val interpretations = matches.map { it.second }.distinct()
        return when {
            interpretations.size > 1 -> StatementDateDetection.Ambiguous(matches.map { it.first })
            else -> StatementDateDetection.Detected(matches.first().first)
        }
    }
}

private fun strictDateFormatter(pattern: String): DateTimeFormatter =
    DateTimeFormatterBuilder()
        .appendPattern(pattern)
        .parseDefaulting(ChronoField.ERA, IsoEra.CE.value.toLong())
        .toFormatter(Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

private fun parseStatementDate(
    value: String,
    formatter: DateTimeFormatter,
    zoneId: ZoneId
): Pair<LocalDate, Long> {
    val parsed = formatter.parse(value.trim())
    val date: LocalDate
    val epochMillis: Long
    when {
        parsed.isSupported(ChronoField.OFFSET_SECONDS) -> {
            val timestamp = OffsetDateTime.from(parsed)
            date = timestamp.toLocalDate()
            epochMillis = timestamp.toInstant().toEpochMilli()
        }
        parsed.isSupported(ChronoField.HOUR_OF_DAY) -> {
            val timestamp = LocalDateTime.from(parsed)
            date = timestamp.toLocalDate()
            epochMillis = timestamp.atZone(zoneId).toInstant().toEpochMilli()
        }
        else -> {
            date = LocalDate.from(parsed)
            epochMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
    }
    return date to epochMillis
}

enum class StatementDecimalConvention {
    DOT_DECIMAL,
    COMMA_DECIMAL
}

data class StatementColumnMapping(
    val dateColumn: Int,
    val amountColumn: Int? = null,
    val debitColumn: Int? = null,
    val creditColumn: Int? = null,
    val descriptionColumn: Int? = null,
    val referenceColumn: Int? = null
) {
    fun validate(columnCount: Int) {
        val usesSignedAmount = amountColumn != null
        val usesDebitCredit = debitColumn != null || creditColumn != null
        require(usesSignedAmount.xor(usesDebitCredit)) {
            "Map either one signed amount column or both debit and credit columns."
        }
        require(!usesDebitCredit || (debitColumn != null && creditColumn != null)) {
            "Both debit and credit columns must be mapped."
        }
        val indices = listOfNotNull(dateColumn, amountColumn, debitColumn, creditColumn, descriptionColumn, referenceColumn)
        require(indices.all { it in 0 until columnCount }) { "A mapped column is outside the CSV header." }
        require(indices.distinct().size == indices.size) { "Each mapped field must use a different CSV column." }
    }
}

data class StatementImportOptions(
    /** Use an explicit pattern such as dd.MM.uuuu; ambiguous dates are never guessed. */
    val datePattern: String,
    val decimalConvention: StatementDecimalConvention
)

enum class StatementTransactionType { INCOME, EXPENSE }

enum class StatementRowStatus { READY, DUPLICATE, INVALID }

data class StatementPreviewRow(
    val rowNumber: Int,
    val status: StatementRowStatus,
    val transactionType: StatementTransactionType? = null,
    val amount: BigDecimal? = null,
    val occurredAtEpochMillis: Long? = null,
    val description: String? = null,
    val externalReference: String? = null,
    val fingerprint: String? = null,
    val error: String? = null
)

data class StatementImportPreview(
    val rows: List<StatementPreviewRow>,
    val readyCount: Int,
    val duplicateCount: Int,
    val invalidCount: Int,
    /** Scope used to calculate fingerprints; persistence must use the same account and currency. */
    val accountId: String,
    val currencyCode: String
)

/**
 * Pure preview/validation stage. It never writes to the database.
 * Positive signed amounts are income; negative signed amounts are expenses.
 * Debit/credit exports use their explicit columns instead.
 */
object StatementImportPreviewEngine {
    private val supportedCurrencies = setOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED")

    fun preview(
        table: CsvStatementTable,
        mapping: StatementColumnMapping,
        options: StatementImportOptions,
        accountId: String,
        currencyCode: String,
        zoneId: ZoneId,
        existingFingerprints: Set<String> = emptySet()
    ): StatementImportPreview {
        require(accountId.isNotBlank()) { "Choose an account for this statement." }
        require(currencyCode in supportedCurrencies) { "The account currency is not supported for statement import." }
        mapping.validate(table.headers.size)
        val formatter = try {
            strictDateFormatter(options.datePattern)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("Choose a valid date format.")
        }

        val seen = existingFingerprints.toMutableSet()
        val previews = table.rows.mapIndexedNotNull { index, row ->
            if (row.all(String::isBlank)) return@mapIndexedNotNull null
            val rowNumber = index + 2
            try {
                val dateText = cell(row, mapping.dateColumn)
                val (date, occurredAt) = try {
                    parseStatementDate(dateText, formatter, zoneId)
                } catch (_: java.time.DateTimeException) {
                    throw IllegalArgumentException("Date does not match the selected date format.")
                }
                val (type, amount) = parseAmount(row, mapping, options.decimalConvention, currencyCode)
                val description = mapping.descriptionColumn?.let { cell(row, it).trim().ifEmpty { null } }
                val reference = mapping.referenceColumn?.let { cell(row, it).trim().ifEmpty { null } }
                // Similar date, amount and description values are not proof of
                // duplication. Only a bank-provided transaction reference is.
                val fingerprint = reference?.takeIf(String::isNotBlank)?.let {
                    fingerprint(accountId, currencyCode, it)
                }
                val isDuplicate = fingerprint != null && !seen.add(fingerprint)
                StatementPreviewRow(
                    rowNumber = rowNumber,
                    status = if (isDuplicate) StatementRowStatus.DUPLICATE else StatementRowStatus.READY,
                    transactionType = type,
                    amount = amount,
                    occurredAtEpochMillis = occurredAt,
                    description = description,
                    externalReference = reference,
                    fingerprint = fingerprint
                )
            } catch (error: IllegalArgumentException) {
                StatementPreviewRow(
                    rowNumber = rowNumber,
                    status = StatementRowStatus.INVALID,
                    error = error.message ?: "This row could not be read."
                )
            }
        }
        return StatementImportPreview(
            rows = previews,
            accountId = accountId,
            currencyCode = currencyCode,
            readyCount = previews.count { it.status == StatementRowStatus.READY },
            duplicateCount = previews.count { it.status == StatementRowStatus.DUPLICATE },
            invalidCount = previews.count { it.status == StatementRowStatus.INVALID }
        )
    }

    private fun parseAmount(
        row: List<String>,
        mapping: StatementColumnMapping,
        convention: StatementDecimalConvention,
        currencyCode: String
    ): Pair<StatementTransactionType, BigDecimal> {
        val amountColumn = mapping.amountColumn
        val type: StatementTransactionType
        val amount: BigDecimal
        if (amountColumn != null) {
            val parsed = parseDecimal(cell(row, amountColumn), convention)
            require(parsed.signum() != 0) { "Amount must not be zero." }
            type = if (parsed.signum() > 0) StatementTransactionType.INCOME else StatementTransactionType.EXPENSE
            amount = parsed.abs()
        } else {
            val debit = mapping.debitColumn?.let { parseOptionalDecimal(cell(row, it), convention) } ?: BigDecimal.ZERO
            val credit = mapping.creditColumn?.let { parseOptionalDecimal(cell(row, it), convention) } ?: BigDecimal.ZERO
            require(debit.signum() >= 0 && credit.signum() >= 0) { "Debit and credit values must not be negative." }
            require(debit.signum() == 0 || credit.signum() == 0) { "A row cannot contain both a debit and a credit amount." }
            require(debit.signum() != 0 || credit.signum() != 0) { "Debit or credit amount is required." }
            type = if (debit.signum() > 0) StatementTransactionType.EXPENSE else StatementTransactionType.INCOME
            amount = if (debit.signum() > 0) debit else credit
        }
        val scale = amount.stripTrailingZeros().scale().coerceAtLeast(0)
        val allowedScale = if (currencyCode == "IQD") 3 else 2
        require(scale <= allowedScale) { "Amount exceeds the $currencyCode decimal precision ($allowedScale places)." }
        return type to amount.stripTrailingZeros()
    }

    private fun parseOptionalDecimal(value: String, convention: StatementDecimalConvention): BigDecimal {
        if (value.isBlank()) return BigDecimal.ZERO
        val parsed = parseDecimal(value, convention)
        require(parsed.signum() >= 0) { "Debit and credit values must not be negative." }
        return parsed
    }

    private fun parseDecimal(raw: String, convention: StatementDecimalConvention): BigDecimal {
        var value = raw.trim()
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace("\u202F", "")
            .replace("'", "")
        require(value.isNotEmpty()) { "Amount is required." }
        var negativeByParentheses = false
        if (value.startsWith("(") && value.endsWith(")")) {
            negativeByParentheses = true
            value = value.substring(1, value.length - 1)
        }
        val decimal = if (convention == StatementDecimalConvention.DOT_DECIMAL) '.' else ','
        val grouping = if (decimal == '.') ',' else '.'
        val valid = Regex(
            "^[+-]?(?:\\d+|\\d{1,3}(?:" + Regex.escape(grouping.toString()) + "\\d{3})+)(?:" +
                Regex.escape(decimal.toString()) + "\\d+)?$"
        )
        require(valid.matches(value)) { "Amount does not match the selected decimal convention." }
        val normalized = value.replace(grouping.toString(), "").replace(decimal, '.')
        val parsed = normalized.toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Amount is invalid.")
        return if (negativeByParentheses) parsed.abs().negate() else parsed
    }

    private fun cell(row: List<String>, index: Int): String =
        row.getOrNull(index)?.trim().orEmpty()

    private fun fingerprint(
        accountId: String,
        currencyCode: String,
        reference: String
    ): String {
        val canonical = listOf(
            accountId,
            currencyCode,
            reference.trim().lowercase(Locale.ROOT)
        ).joinToString("") { value -> "${value.length}:$value" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { byte ->
            (byte.toInt() and 0xff).toString(16).padStart(2, '0')
        }
    }
}
