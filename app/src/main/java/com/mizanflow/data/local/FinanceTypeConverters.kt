package com.mizanflow.data.local

import androidx.room.TypeConverter

class FinanceTypeConverters {
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        TransactionType.valueOf(value)

    @TypeConverter
    fun fromAdjustmentDirection(value: AdjustmentDirection?): String? = value?.name

    @TypeConverter
    fun toAdjustmentDirection(value: String?): AdjustmentDirection? = value?.let(AdjustmentDirection::valueOf)

    @TypeConverter
    fun fromTransferPurpose(value: TransferPurpose): String = value.name

    @TypeConverter
    fun toTransferPurpose(value: String): TransferPurpose = TransferPurpose.valueOf(value)

    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType =
        CategoryType.valueOf(value)
}
