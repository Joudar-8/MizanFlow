package com.mizanflow.transactions

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionInputValidatorTest {
    @Test fun rejectsZeroAndNegativeAmounts() {
        assertNotNull(TransactionInputValidator.validateAmount("0", "EUR"))
        assertNotNull(TransactionInputValidator.validateAmount("-1", "EUR"))
    }
    @Test fun acceptsExactDecimalAmounts() {
        assertNull(TransactionInputValidator.validateAmount("0.10", "EUR"))
    }
    @Test fun rejectsTransferToSameAccount() {
        assertNotNull(TransactionInputValidator.validateTransfer("a", "a", "10", "10", "EUR", "EUR", "1", "0", "EUR"))
    }
    @Test fun acceptsCrossCurrencyTransferWithExplicitAmountsAndRate() {
        assertNull(TransactionInputValidator.validateTransfer("a", "b", "100", "108", "EUR", "USD", "1.08", "1.5", "EUR"))
    }
    @Test fun rejectsFeeInDifferentCurrencyFromSourceForCurrentImplementation() {
        assertNotNull(TransactionInputValidator.validateTransfer("a", "b", "100", "108", "EUR", "USD", "1.08", "1.5", "USD"))
    }
    @Test fun rejectsExchangeRateThatDoesNotMatchReceivedAmount() {
        assertNotNull(TransactionInputValidator.validateTransfer("a", "b", "100", "110", "EUR", "USD", "1.08", "0", "EUR"))
    }
    @Test fun sameCurrencyTransferCannotUseDifferentRate() {
        assertNotNull(TransactionInputValidator.validateTransfer("a", "b", "100", "100", "EUR", "EUR", "1.1", "0", "EUR"))
    }
    @Test fun sameCurrencyTransferCannotChangeAmount() {
        assertNotNull(TransactionInputValidator.validateTransfer("a", "b", "100", "99", "EUR", "EUR", "1", "0", "EUR"))
    }
    @Test fun hufUsesTwoDecimalPlacesForConversionRounding() {
        assertNull(TransactionInputValidator.validateTransfer("a", "b", "25", "27.00", "EUR", "HUF", "1.08", "0", "EUR"))
    }
    @Test fun rejectsTransferAmountsWithExcessCurrencyPrecision() {
        assertNotNull(TransactionInputValidator.validateTransfer("a", "b", "1.001", "1.00", "EUR", "USD", "1", "0", "EUR"))
    }
}
