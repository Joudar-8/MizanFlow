package com.mizanflow.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryRulesTest {
    private fun category(
        type: CategoryType = CategoryType.EXPENSE,
        isSystem: Boolean = false,
        isArchived: Boolean = false
    ) = CategoryEntity(
        id = "category-1",
        type = type,
        name = "Food",
        isSystem = isSystem,
        isArchived = isArchived,
        createdAtEpochMillis = 1L
    )

    @Test fun trimsAndAcceptsValidName() {
        assertNull(CategoryRules.validateName("  Groceries  "))
    }

    @Test fun rejectsBlankAndOverlongNames() {
        assertEquals("Category name cannot be empty.", CategoryRules.validateName("  "))
        assertEquals("Category name cannot exceed 40 characters.", CategoryRules.validateName("x".repeat(41)))
    }

    @Test fun preventsRenamingSystemCategories() {
        assertEquals("System categories cannot be renamed.", CategoryRules.validateRename(category(isSystem = true), "Meals"))
    }

    @Test fun validatesAssignmentTypeAndArchiveState() {
        assertNull(CategoryRules.validateAssignment(TransactionType.EXPENSE, category()))
        assertEquals(
            "Category type must match the transaction type.",
            CategoryRules.validateAssignment(
                TransactionType.INCOME,
                category(type = CategoryType.EXPENSE)
            )
        )
        assertEquals(
            "An archived category cannot be assigned.",
            CategoryRules.validateAssignment(TransactionType.EXPENSE, category(isArchived = true))
        )
        assertEquals(
            "Only income and expense transactions can be categorized.",
            CategoryRules.validateAssignment(TransactionType.INTERNAL_TRANSFER, category())
        )
    }

    @Test fun archivedCategoryCanRemainOnHistoricalTransactionButCannotBeReassigned() {
        val archived = category(isArchived = true)
        assertNull(
            CategoryRules.validateAssignmentForEdit(
                TransactionType.EXPENSE,
                archived,
                unchangedCategory = true
            )
        )
        assertEquals(
            "An archived category cannot be assigned.",
            CategoryRules.validateAssignmentForEdit(
                TransactionType.EXPENSE,
                archived,
                unchangedCategory = false
            )
        )
        assertEquals(
            "Category type must match the transaction type.",
            CategoryRules.validateAssignmentForEdit(
                TransactionType.INCOME,
                archived,
                unchangedCategory = true
            )
        )
    }

    @Test fun merchantBulkChangeRequiresMerchantAndMatchingCategory() {
        assertEquals(
            "Merchant name is required.",
            CategoryRules.validateMerchantRecategorization(" ", TransactionType.EXPENSE, category())
        )
        assertNull(CategoryRules.validateMerchantRecategorization("Cafe", TransactionType.EXPENSE, category()))
    }
}
