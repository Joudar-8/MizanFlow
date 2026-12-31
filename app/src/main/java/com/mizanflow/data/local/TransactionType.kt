package com.mizanflow.data.local

/**
 * Financial event classification. Internal transfers must never be reported
 * as income or expense.
 */
enum class TransactionType {
    INCOME,
    EXPENSE,
    INTERNAL_TRANSFER,
    REFUND,
    ADJUSTMENT
}
