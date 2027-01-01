package com.mizanflow.data.local

import kotlinx.coroutines.flow.Flow
import java.util.UUID

class CategoryRepository(
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao
) {
    fun observeActive(type: CategoryType): Flow<List<CategoryEntity>> = categoryDao.observeActive(type)
    fun observeArchived(type: CategoryType): Flow<List<CategoryEntity>> = categoryDao.observeArchived(type)
    fun observeAll(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    suspend fun ensureDefaultCategories() {
        val defaults = listOf(
            default("default-income-salary", CategoryType.INCOME, "Salary", "category_salary", 0),
            default("default-income-business", CategoryType.INCOME, "Business income", "category_business_income", 1),
            default("default-income-freelance", CategoryType.INCOME, "Freelance", "category_freelance", 2),
            default("default-income-investments", CategoryType.INCOME, "Investment income", "category_investment_income", 3),
            default("default-income-rent", CategoryType.INCOME, "Rental income", "category_rental_income", 4),
            default("default-income-gifts", CategoryType.INCOME, "Gifts", "category_gifts", 5),
            default("default-income-other", CategoryType.INCOME, "Other income", "category_other_income", 6),
            default("default-expense-housing", CategoryType.EXPENSE, "Housing", "category_housing", 0),
            default("default-expense-utilities", CategoryType.EXPENSE, "Utilities", "category_utilities", 1),
            default("default-expense-groceries", CategoryType.EXPENSE, "Groceries", "category_groceries", 2),
            default("default-expense-dining", CategoryType.EXPENSE, "Dining", "category_dining", 3),
            default("default-expense-transport", CategoryType.EXPENSE, "Transport", "category_transport", 4),
            default("default-expense-fuel", CategoryType.EXPENSE, "Fuel", "category_fuel", 5),
            default("default-expense-health", CategoryType.EXPENSE, "Healthcare", "category_healthcare", 6),
            default("default-expense-education", CategoryType.EXPENSE, "Education", "category_education", 7),
            default("default-expense-shopping", CategoryType.EXPENSE, "Shopping", "category_shopping", 8),
            default("default-expense-entertainment", CategoryType.EXPENSE, "Entertainment", "category_entertainment", 9),
            default("default-expense-subscriptions", CategoryType.EXPENSE, "Subscriptions", "category_subscriptions", 10),
            default("default-expense-travel", CategoryType.EXPENSE, "Travel", "category_travel", 11),
            default("default-expense-insurance", CategoryType.EXPENSE, "Insurance", "category_insurance", 12),
            default("default-expense-personal", CategoryType.EXPENSE, "Personal care", "category_personal_care", 13),
            default("default-expense-gifts", CategoryType.EXPENSE, "Gifts & donations", "category_gifts_donations", 14),
            default("default-expense-fees", CategoryType.EXPENSE, "Fees & charges", "category_fees_charges", 15),
            default("default-expense-other", CategoryType.EXPENSE, "Other expenses", "category_other_expenses", 16)
        )
        categoryDao.insertDefaults(defaults)
    }

    private fun default(id: String, type: CategoryType, name: String, key: String, order: Int) =
        CategoryEntity(
            id = id,
            type = type,
            name = name,
            nameKey = key,
            isSystem = true,
            sortOrder = order,
            createdAtEpochMillis = 0L
        )

    suspend fun validateCategory(type: TransactionType, categoryId: String?) {
        if (categoryId == null) return
        val category = requireNotNull(categoryDao.findById(categoryId)) { "Category not found." }
        CategoryRules.validateAssignment(type, category)?.let { throw IllegalArgumentException(it) }
    }

    suspend fun validateCategoryForEdit(
        transactionType: TransactionType,
        categoryId: String?,
        originalCategoryId: String?
    ) {
        if (categoryId == null) return
        val category = requireNotNull(categoryDao.findById(categoryId)) { "Category not found." }
        CategoryRules.validateAssignmentForEdit(
            transactionType = transactionType,
            category = category,
            unchangedCategory = categoryId == originalCategoryId
        )?.let { throw IllegalArgumentException(it) }
    }

    suspend fun add(type: CategoryType, name: String, sortOrder: Int = 0): CategoryEntity {
        CategoryRules.validateName(name)?.let { throw IllegalArgumentException(it) }
        val cleanName = name.trim()
        require(categoryDao.findByName(type, cleanName) == null) { "A category with this name already exists." }
        val category = CategoryEntity(
            id = UUID.randomUUID().toString(),
            type = type,
            name = cleanName,
            createdAtEpochMillis = System.currentTimeMillis(),
            sortOrder = sortOrder
        )
        categoryDao.insert(category)
        return category
    }

    suspend fun rename(id: String, newName: String) {
        val category = requireNotNull(categoryDao.findById(id)) { "Category not found." }
        CategoryRules.validateRename(category, newName)?.let { throw IllegalArgumentException(it) }
        val cleanName = newName.trim()
        val duplicate = categoryDao.findByName(category.type, cleanName)
        require(duplicate == null || duplicate.id == category.id) { "A category with this name already exists." }
        categoryDao.update(category.copy(name = cleanName))
    }

    suspend fun archive(id: String) {
        val category = requireNotNull(categoryDao.findById(id)) { "Category not found." }
        require(!category.isSystem) { "System categories cannot be archived." }
        categoryDao.setArchived(id, true)
    }

    suspend fun restore(id: String) {
        val category = requireNotNull(categoryDao.findById(id)) { "Category not found." }
        val duplicate = categoryDao.findByName(category.type, category.name)
        require(duplicate == null || duplicate.id == category.id) {
            "Another category already uses this name. Rename it before restoring."
        }
        categoryDao.setArchived(id, false)
    }

    suspend fun assignToTransaction(transactionId: String, categoryId: String) {
        val transaction = requireNotNull(transactionDao.findById(transactionId)) { "Transaction not found." }
        require(transaction.transferId == null) { "Transfer fee rows cannot be categorized independently." }
        require(transaction.statementImportEntryId == null) {
            "Imported transactions keep their original statement details; reverse the batch instead of editing its category."
        }
        val category = requireNotNull(categoryDao.findById(categoryId)) { "Category not found." }
        CategoryRules.validateAssignment(transaction.transactionType, category)
            ?.let { throw IllegalArgumentException(it) }
        transactionDao.setCategory(transactionId, categoryId)
    }

    suspend fun previewMerchantRecategorization(
        merchantName: String,
        transactionType: TransactionType,
        categoryId: String
    ): Int {
        val category = requireNotNull(categoryDao.findById(categoryId)) { "Category not found." }
        CategoryRules.validateMerchantRecategorization(merchantName, transactionType, category)
            ?.let { throw IllegalArgumentException(it) }
        return transactionDao.countMerchantTransactions(merchantName.trim(), transactionType)
    }

    suspend fun recategorizeMerchant(
        merchantName: String,
        transactionType: TransactionType,
        categoryId: String
    ): Int {
        val category = requireNotNull(categoryDao.findById(categoryId)) { "Category not found." }
        CategoryRules.validateMerchantRecategorization(merchantName, transactionType, category)
            ?.let { throw IllegalArgumentException(it) }
        return transactionDao.recategorizeMerchant(
            merchantName = merchantName.trim(),
            transactionType = transactionType,
            categoryId = categoryId
        )
    }
}
