package com.mizanflow.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        AccountEntity::class, TransactionEntity::class, BankCardEntity::class,
        TransferEntity::class, CategoryEntity::class, BudgetEntity::class,
        StatementImportBatchEntity::class, StatementImportEntryEntity::class
    ],
    version = 11,
    exportSchema = true
)
@TypeConverters(FinanceTypeConverters::class)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun bankCardDao(): BankCardDao
    abstract fun transferDao(): TransferDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun statementImportBatchDao(): StatementImportBatchDao
    abstract fun statementImportEntryDao(): StatementImportEntryDao
}
