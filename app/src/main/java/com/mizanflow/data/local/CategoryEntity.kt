package com.mizanflow.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    indices = [Index(value = ["type", "name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val type: CategoryType,
    /** Custom display name. System categories use nameKey for localization. */
    val name: String,
    val nameKey: String? = null,
    val isSystem: Boolean = false,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMillis: Long
)
