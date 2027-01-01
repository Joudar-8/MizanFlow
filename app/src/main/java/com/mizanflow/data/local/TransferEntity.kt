package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "internal_transfers",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["sourceAccountId"], onDelete = ForeignKey.NO_ACTION),
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["destinationAccountId"], onDelete = ForeignKey.NO_ACTION)
    ],
    indices = [Index("sourceAccountId"), Index("destinationAccountId"), Index("occurredAtEpochMillis")]
)
data class TransferEntity(
    @PrimaryKey val id: String,
    val sourceAccountId: String,
    val destinationAccountId: String,
    val sourceAmount: String,
    val destinationAmount: String,
    val sourceCurrencyCode: String,
    val destinationCurrencyCode: String,
    /** destinationAmount / sourceAmount, stored as decimal text */
    val exchangeRate: String,
    val feeAmount: String = "0",
    val feeCurrencyCode: String,
    val occurredAtEpochMillis: Long,
    val description: String? = null,
    val isHidden: Boolean = false,
    val isVoided: Boolean = false,
    val purpose: TransferPurpose = TransferPurpose.INTERNAL_TRANSFER
)
