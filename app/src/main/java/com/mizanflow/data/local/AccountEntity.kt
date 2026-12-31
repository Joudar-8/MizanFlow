package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val accountType: String,
    val currencyCode: String,
    /**
     * Canonical decimal text (for example "1250.75").
     * Parsed with BigDecimal in the domain layer; never Float or Double.
     */
    val openingBalance: String,
    val isArchived: Boolean = false
)
