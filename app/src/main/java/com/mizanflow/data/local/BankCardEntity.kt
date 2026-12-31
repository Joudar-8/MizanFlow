package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bank_cards",
    foreignKeys = [ForeignKey(
        entity = AccountEntity::class,
        parentColumns = ["id"],
        childColumns = ["accountId"],
        onDelete = ForeignKey.NO_ACTION
    )],
    indices = [Index("accountId"), Index(value = ["lastFour", "accountId"])]
)
data class BankCardEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val displayName: String,
    val bankName: String?,
    val cardForm: String,
    val usageType: String,
    val network: String,
    val currencyCode: String,
    /** Only the final four digits are retained. Never store PAN, CVV or PIN. */
    val lastFour: String,
    val expiryMonth: Int? = null,
    val expiryYear: Int? = null,
    val status: String = "ACTIVE",
    val isArchived: Boolean = false
)
