package com.mizanflow.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS bank_cards (
                id TEXT NOT NULL, accountId TEXT NOT NULL, displayName TEXT NOT NULL,
                bankName TEXT, cardForm TEXT NOT NULL, usageType TEXT NOT NULL,
                network TEXT NOT NULL, currencyCode TEXT NOT NULL, lastFour TEXT NOT NULL,
                expiryMonth INTEGER, expiryYear INTEGER, status TEXT NOT NULL,
                isArchived INTEGER NOT NULL, PRIMARY KEY(id),
                FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_cards_accountId ON bank_cards(accountId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_cards_lastFour_accountId ON bank_cards(lastFour, accountId)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS internal_transfers (
                id TEXT NOT NULL, sourceAccountId TEXT NOT NULL, destinationAccountId TEXT NOT NULL,
                sourceAmount TEXT NOT NULL, destinationAmount TEXT NOT NULL,
                sourceCurrencyCode TEXT NOT NULL, destinationCurrencyCode TEXT NOT NULL,
                exchangeRate TEXT NOT NULL, feeAmount TEXT NOT NULL, feeCurrencyCode TEXT NOT NULL,
                occurredAtEpochMillis INTEGER NOT NULL, description TEXT,
                isHidden INTEGER NOT NULL, isVoided INTEGER NOT NULL, PRIMARY KEY(id),
                FOREIGN KEY(sourceAccountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION,
                FOREIGN KEY(destinationAccountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_internal_transfers_sourceAccountId ON internal_transfers(sourceAccountId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_internal_transfers_destinationAccountId ON internal_transfers(destinationAccountId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_internal_transfers_occurredAtEpochMillis ON internal_transfers(occurredAtEpochMillis)")
    }
}

/** Adds a separate visibility flag. Existing transactions remain visible by default. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
    }
}

/** Links transfer-generated fee expenses to their owning transfer. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN transferId TEXT")
        db.execSQL("UPDATE transactions SET transferId = substr(id, 14) WHERE id LIKE 'transfer-fee-%'")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transferId ON transactions(transferId)")
    }
}

/** Adds optional merchant/category metadata without changing historical balances. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN merchantName TEXT")
        db.execSQL("ALTER TABLE transactions ADD COLUMN categoryId TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_merchantName ON transactions(merchantName)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_categoryId ON transactions(categoryId)")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS categories (
                id TEXT NOT NULL, type TEXT NOT NULL, name TEXT NOT NULL, nameKey TEXT,
                isSystem INTEGER NOT NULL, isArchived INTEGER NOT NULL, sortOrder INTEGER NOT NULL,
                createdAtEpochMillis INTEGER NOT NULL, PRIMARY KEY(id)
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_categories_type_name ON categories(type, name)")
    }
}

/** Links every refund to its source expense and adds an auditable void state. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN originalTransactionId TEXT")
        db.execSQL("ALTER TABLE transactions ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE transactions ADD COLUMN voidedAtEpochMillis INTEGER")
        db.execSQL("ALTER TABLE transactions ADD COLUMN voidReason TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_originalTransactionId ON transactions(originalTransactionId)")
    }
}

/** Adds explicit direction and mandatory audit reason fields for balance adjustments. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN adjustmentDirection TEXT")
        db.execSQL("ALTER TABLE transactions ADD COLUMN adjustmentReason TEXT")
    }
}

/** Adds a purpose discriminator while preserving existing transfers as ordinary transfers. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE internal_transfers ADD COLUMN purpose TEXT NOT NULL DEFAULT 'INTERNAL_TRANSFER'")
    }
}

/** Adds monthly expense budgets without modifying existing account or transaction records. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS budgets (
                id TEXT NOT NULL, monthKey TEXT NOT NULL, categoryId TEXT NOT NULL,
                currencyCode TEXT NOT NULL, limitAmount TEXT NOT NULL,
                createdAtEpochMillis INTEGER NOT NULL, updatedAtEpochMillis INTEGER NOT NULL,
                PRIMARY KEY(id)
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_budgets_monthKey_categoryId_currencyCode ON budgets(monthKey, categoryId, currencyCode)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_budgets_categoryId ON budgets(categoryId)")
    }
}

/** Adds durable import batches and row-level provenance without altering existing transactions. */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN statementImportEntryId TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_statementImportEntryId ON transactions(statementImportEntryId)")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS statement_import_batches (
                id TEXT NOT NULL, accountId TEXT NOT NULL, sourceLabel TEXT,
                createdAtEpochMillis INTEGER NOT NULL, status TEXT NOT NULL,
                reversedAtEpochMillis INTEGER, reversalReason TEXT, PRIMARY KEY(id)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_statement_import_batches_accountId ON statement_import_batches(accountId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_statement_import_batches_createdAtEpochMillis ON statement_import_batches(createdAtEpochMillis)")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS statement_import_entries (
                id TEXT NOT NULL, batchId TEXT NOT NULL, accountId TEXT NOT NULL,
                sourceRowNumber INTEGER NOT NULL, fingerprint TEXT, rowStatus TEXT NOT NULL,
                transactionId TEXT, message TEXT, PRIMARY KEY(id)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_statement_import_entries_batchId ON statement_import_entries(batchId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_statement_import_entries_transactionId ON statement_import_entries(transactionId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_statement_import_entries_accountId_fingerprint ON statement_import_entries(accountId, fingerprint)")
    }
}
