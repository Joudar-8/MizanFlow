package com.mizanflow.data.local

/** Pure validation shared by the category repository and its unit tests. */
object CategoryRules {
    fun validateName(name: String): String? {
        val normalized = name.trim()
        return when {
            normalized.isEmpty() -> "Category name cannot be empty."
            normalized.length > 40 -> "Category name cannot exceed 40 characters."
            else -> null
        }
    }

    fun validateRename(category: CategoryEntity, newName: String): String? {
        if (category.isSystem) return "System categories cannot be renamed."
        return validateName(newName)
    }

    fun validateAssignment(
        transactionType: TransactionType,
        category: CategoryEntity
    ): String? {
        val expected = when (transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            TransactionType.EXPENSE -> CategoryType.EXPENSE
            else -> return "Only income and expense transactions can be categorized."
        }
        if (category.type != expected) return "Category type must match the transaction type."
        if (category.isArchived) return "An archived category cannot be assigned."
        return null
    }

    /**
     * An archived category may remain attached to its historical transaction,
     * but it cannot be newly assigned during an edit.
     */
    fun validateAssignmentForEdit(
        transactionType: TransactionType,
        category: CategoryEntity,
        unchangedCategory: Boolean
    ): String? {
        val expected = when (transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            TransactionType.EXPENSE -> CategoryType.EXPENSE
            else -> return "Only income and expense transactions can be categorized."
        }
        if (category.type != expected) return "Category type must match the transaction type."
        if (category.isArchived && !unchangedCategory) return "An archived category cannot be assigned."
        return null
    }

    fun validateMerchantRecategorization(
        merchantName: String,
        transactionType: TransactionType,
        category: CategoryEntity
    ): String? {
        if (merchantName.isBlank()) return "Merchant name is required."
        return validateAssignment(transactionType, category)
    }
}
