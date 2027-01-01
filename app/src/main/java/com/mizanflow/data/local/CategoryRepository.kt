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
        val category = requireNotNull(categoryDao.findById(categoryId)) { "Category not found." }
        CategoryRules.validateMerchantRecategorization(
            merchantName = transaction.merchantName ?: "transaction",
            transactionType = transaction.transactionType,
            category = category
        )?.let { throw IllegalArgumentException(it) }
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
