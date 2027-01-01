package com.mizanflow.data.local

/** Distinguishes an ordinary account transfer from a physical cash withdrawal. */
enum class TransferPurpose {
    INTERNAL_TRANSFER,
    CASH_WITHDRAWAL
}
