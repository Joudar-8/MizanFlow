package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val accountType: String,
    val currencyCode: String,
    val openingBalanceMinor: Long,
    val isArchived: Boolean = false
)
