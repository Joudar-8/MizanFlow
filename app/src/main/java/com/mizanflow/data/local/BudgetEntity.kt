package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "budgets",
    indices = [
        Index(value = ["monthKey", "categoryId", "currencyCode"], unique = true),
        Index(value = ["categoryId"])
    ]
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    /** ISO-8601 YearMonth, for example 2027-01. */
    val monthKey: String,
    val categoryId: String,
    val currencyCode: String,
    /** Positive canonical decimal text; never use floating-point for money. */
    val limitAmount: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)
