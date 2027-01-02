package com.mizanflow.domain.statementimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class StatementCsvImportTest {
    @Test
    fun parserDetectsSemicolonAndPreservesQuotedDelimitersAndEscapedQuotes() {
        val table = StatementCsvParser.parse(
            "Date;Description;Amount\r\n" +
                "01.01.2027;\"Cafe; \"\"Central\"\"\";-12,50\r\n"
        )

        assertEquals(';', table.delimiter)
        assertEquals(listOf("Date", "Description", "Amount"), table.headers)
        assertEquals("Cafe; \"Central\"", table.rows.single()[1])
    }

    @Test
    fun parserPreservesNewlinesInsideQuotedFields() {
        val table = StatementCsvParser.parse(
            "Date,Description,Amount\n" +
                "2027-01-01,\"First line\nSecond line\",-2.00\n"
        )

        assertEquals("First line\nSecond line", table.rows.single()[1])
    }

    @Test
    fun parserRejectsUnclosedQuotedField() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            StatementCsvParser.parse("Date,Amount\n2027-01-01,\"12.00\n")
        }
        assertTrue(error.message!!.contains("unclosed"))
    }

    @Test
    fun signedAmountMapsPositiveToIncomeAndNegativeToExpense() {
        val table = StatementCsvParser.parse(
            "Date,Description,Amount\n" +
                "2027-01-01,Salary,2500.00\n" +
                "2027-01-02,Groceries,-42.75\n"
        )
        val preview = StatementImportPreviewEngine.preview(
            table = table,
            mapping = StatementColumnMapping(dateColumn = 0, amountColumn = 2, descriptionColumn = 1),
            options = StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL),
            accountId = "current-account",
            currencyCode = "EUR",
            zoneId = ZoneId.of("Europe/Bratislava")
        )

        assertEquals(2, preview.readyCount)
        assertEquals(StatementTransactionType.INCOME, preview.rows[0].transactionType)
        assertEquals("2500", preview.rows[0].amount!!.toPlainString())
        assertEquals(StatementTransactionType.EXPENSE, preview.rows[1].transactionType)
        assertEquals("42.75", preview.rows[1].amount!!.toPlainString())
    }

    @Test
    fun commonDayMonthYearPatternParsesWithoutRelaxingDateValidation() {
        val table = StatementCsvParser.parse("Date,Amount\n31.01.2027,10.00\n")
        val preview = StatementImportPreviewEngine.preview(
            table,
            StatementColumnMapping(0, amountColumn = 1),
            StatementImportOptions("dd.MM.yyyy", StatementDecimalConvention.DOT_DECIMAL),
            "bank",
            "EUR",
            ZoneId.of("Europe/Bratislava")
        )

        assertEquals(1, preview.readyCount)
        assertEquals(0, preview.invalidCount)
    }

    @Test
    fun debitCreditColumnsSupportCommaDecimalAndGrouping() {
        val table = StatementCsvParser.parse(
            "Date;Debit;Credit;Details\n" +
                "01.01.2027;1.234,56;;Rent\n" +
                "02.01.2027;;250,00;Salary\n"
        )
        val preview = StatementImportPreviewEngine.preview(
            table = table,
            mapping = StatementColumnMapping(dateColumn = 0, debitColumn = 1, creditColumn = 2, descriptionColumn = 3),
            options = StatementImportOptions("dd.MM.uuuu", StatementDecimalConvention.COMMA_DECIMAL),
            accountId = "bank",
            currencyCode = "EUR",
            zoneId = ZoneId.of("Europe/Bratislava")
        )

        assertEquals(2, preview.readyCount)
        assertEquals(StatementTransactionType.EXPENSE, preview.rows[0].transactionType)
        assertEquals("1234.56", preview.rows[0].amount!!.toPlainString())
        assertEquals(StatementTransactionType.INCOME, preview.rows[1].transactionType)
        assertEquals("250", preview.rows[1].amount!!.toPlainString())
    }

    @Test
    fun onlyAnIdenticalBankReferenceIsMarkedAsDuplicate() {
        val table = StatementCsvParser.parse(
            "Date,Description,Amount,Reference\n" +
                "2027-01-01,Shop,-10.00,REF-1\n" +
                "2027-01-01,Shop,-10.00,REF-1\n"
        )
        val mapping = StatementColumnMapping(0, amountColumn = 2, descriptionColumn = 1, referenceColumn = 3)
        val options = StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL)
        val firstPreview = StatementImportPreviewEngine.preview(
            table, mapping, options, "bank", "EUR", ZoneId.of("UTC")
        )
        assertEquals(1, firstPreview.readyCount)
        assertEquals(1, firstPreview.duplicateCount)

        val secondPreview = StatementImportPreviewEngine.preview(
            table, mapping, options, "bank", "EUR", ZoneId.of("UTC"),
            existingFingerprints = setOf(firstPreview.rows.first().fingerprint!!)
        )
        assertEquals(0, secondPreview.readyCount)
        assertEquals(2, secondPreview.duplicateCount)
    }

    @Test
    fun similarTransactionsWithoutReferenceAreNotSuppressedAsDuplicates() {
        val table = StatementCsvParser.parse(
            "Date,Description,Amount\n" +
                "2027-01-01,Coffee,-3.50\n" +
                "2027-01-01,Coffee,-3.50\n"
        )
        val preview = StatementImportPreviewEngine.preview(
            table,
            StatementColumnMapping(0, amountColumn = 2, descriptionColumn = 1),
            StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL),
            "revolut", "EUR", ZoneId.of("Europe/Bratislava")
        )
        assertEquals(2, preview.readyCount)
        assertEquals(0, preview.duplicateCount)
        assertNull(preview.rows[0].fingerprint)
        assertNull(preview.rows[1].fingerprint)
    }

    @Test
    fun transactionsWithSameDateAmountAndDescriptionButDifferentReferencesAreDistinct() {
        val table = StatementCsvParser.parse(
            "Date,Description,Amount,Reference\n" +
                "2027-01-01,Coffee,-3.50,TX-100\n" +
                "2027-01-01,Coffee,-3.50,TX-101\n"
        )
        val preview = StatementImportPreviewEngine.preview(
            table,
            StatementColumnMapping(0, amountColumn = 2, descriptionColumn = 1, referenceColumn = 3),
            StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL),
            "revolut", "EUR", ZoneId.of("UTC")
        )
        assertEquals(2, preview.readyCount)
        assertEquals(0, preview.duplicateCount)
    }

    @Test
    fun isoOffsetTimestampIsParsedAndPreservesItsInstant() {
        val table = StatementCsvParser.parse(
            "Date,Amount\n2027-01-31T14:35:00+01:00,10.00\n"
        )
        val preview = StatementImportPreviewEngine.preview(
            table,
            StatementColumnMapping(0, amountColumn = 1),
            StatementImportOptions("uuuu-MM-dd'T'HH:mm:ssXXX", StatementDecimalConvention.DOT_DECIMAL),
            "revolut", "EUR", ZoneId.of("UTC")
        )
        assertEquals(1, preview.readyCount)
        assertEquals(Instant.parse("2027-01-31T13:35:00Z").toEpochMilli(), preview.rows.single().occurredAtEpochMillis)
    }

    @Test
    fun europeanTimestampWithMillisecondsIsDetectedAndParsed() {
        val value = "31/01/2027 14:35:00.123"
        assertEquals(
            StatementDateDetection.Detected("dd/MM/uuuu HH:mm:ss.SSS"),
            StatementDateFormatDetector.detect(listOf(value, "01/02/2027 09:00:00.000"))
        )
        val table = StatementCsvParser.parse("Date,Amount\n$value,10.00\n")
        val preview = StatementImportPreviewEngine.preview(
            table,
            StatementColumnMapping(0, amountColumn = 1),
            StatementImportOptions("dd/MM/uuuu HH:mm:ss.SSS", StatementDecimalConvention.DOT_DECIMAL),
            "revolut", "EUR", ZoneId.of("Europe/Bratislava")
        )
        assertEquals(1, preview.readyCount)
    }

    @Test
    fun duplicateFingerprintDoesNotDependOnDeviceTimezone() {
        val table = StatementCsvParser.parse("Date,Amount,Reference\n2027-01-01,-10.00,TX-9\n")
        val mapping = StatementColumnMapping(0, amountColumn = 1, referenceColumn = 2)
        val options = StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL)
        val utc = StatementImportPreviewEngine.preview(table, mapping, options, "bank", "EUR", ZoneId.of("UTC"))
        val slovakia = StatementImportPreviewEngine.preview(
            table, mapping, options, "bank", "EUR", ZoneId.of("Europe/Bratislava")
        )

        assertEquals(utc.rows.single().fingerprint, slovakia.rows.single().fingerprint)
        assertTrue(utc.rows.single().occurredAtEpochMillis != slovakia.rows.single().occurredAtEpochMillis)
    }

    @Test
    fun ambiguousOrIncorrectDateFormatIsNotGuessed() {
        val table = StatementCsvParser.parse("Date,Amount\n01/02/2027,10.00\n")
        val preview = StatementImportPreviewEngine.preview(
            table,
            StatementColumnMapping(0, amountColumn = 1),
            StatementImportOptions("dd.MM.uuuu", StatementDecimalConvention.DOT_DECIMAL),
            "bank",
            "EUR",
            ZoneId.of("UTC")
        )

        assertEquals(1, preview.invalidCount)
        assertTrue(preview.rows.single().error!!.contains("date format"))
    }

    @Test
    fun debitAndCreditCannotBothBePresentOrNegative() {
        val bothPresent = StatementCsvParser.parse("Date,Debit,Credit\n2027-01-01,10.00,2.00\n")
        val negativeDebit = StatementCsvParser.parse("Date,Debit,Credit\n2027-01-01,-10.00,\n")
        val mapping = StatementColumnMapping(0, debitColumn = 1, creditColumn = 2)
        val options = StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL)

        val first = StatementImportPreviewEngine.preview(bothPresent, mapping, options, "bank", "EUR", ZoneId.of("UTC"))
        val second = StatementImportPreviewEngine.preview(negativeDebit, mapping, options, "bank", "EUR", ZoneId.of("UTC"))
        assertTrue(first.rows.single().error!!.contains("both a debit and a credit"))
        assertTrue(second.rows.single().error!!.contains("must not be negative"))
    }

    @Test
    fun currencyPrecisionIsValidatedBeforeImport() {
        val table = StatementCsvParser.parse("Date,Amount\n2027-01-01,1.234\n")
        val mapping = StatementColumnMapping(0, amountColumn = 1)
        val options = StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL)

        val iqd = StatementImportPreviewEngine.preview(table, mapping, options, "wallet", "IQD", ZoneId.of("UTC"))
        val huf = StatementImportPreviewEngine.preview(table, mapping, options, "wallet", "HUF", ZoneId.of("UTC"))

        assertEquals(1, iqd.readyCount)
        assertEquals(1, huf.invalidCount)
        assertNotNull(iqd.rows.single().fingerprint)
        assertNull(huf.rows.single().fingerprint)
    }

    @Test
    fun invalidColumnMappingFailsBeforePreview() {
        val table = StatementCsvParser.parse("Date,Amount\n2027-01-01,1.00\n")
        val error = assertThrows(IllegalArgumentException::class.java) {
            StatementImportPreviewEngine.preview(
                table,
                StatementColumnMapping(dateColumn = 0, amountColumn = 0),
                StatementImportOptions("uuuu-MM-dd", StatementDecimalConvention.DOT_DECIMAL),
                "bank",
                "EUR",
                ZoneId.of("UTC")
            )
        }
        assertTrue(error.message!!.contains("different CSV column"))
    }

    @Test
    fun dateDetectorFindsUnambiguousEuropeanAndIsoFormats() {
        assertEquals(
            StatementDateDetection.Detected("dd/MM/uuuu"),
            StatementDateFormatDetector.detect(listOf("31/01/2027", "02/02/2027"))
        )
        assertEquals(
            StatementDateDetection.Detected("uuuu-MM-dd"),
            StatementDateFormatDetector.detect(listOf("2027-01-31", "2027-02-02"))
        )
    }

    @Test
    fun dateDetectorReportsAmbiguousDayAndMonthInsteadOfGuessing() {
        val result = StatementDateFormatDetector.detect(listOf("01/02/2027", "03/04/2027"))
        assertTrue(result is StatementDateDetection.Ambiguous)
        assertTrue((result as StatementDateDetection.Ambiguous).patterns.contains("dd/MM/uuuu"))
        assertTrue(result.patterns.contains("MM/dd/uuuu"))
    }

    @Test
    fun dateDetectorSupportsIsoTimestamps() {
        assertEquals(
            StatementDateDetection.Detected("uuuu-MM-dd'T'HH:mm:ss"),
            StatementDateFormatDetector.detect(listOf("2027-01-31T14:35:00"))
        )
    }

}
