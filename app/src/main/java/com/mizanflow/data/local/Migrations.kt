package com.mizanflow.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 -> 2 adds card metadata without touching existing account or transaction rows.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS bank_cards (
                id TEXT NOT NULL,
                accountId TEXT NOT NULL,
                displayName TEXT NOT NULL,
                bankName TEXT,
                cardForm TEXT NOT NULL,
                usageType TEXT NOT NULL,
                network TEXT NOT NULL,
                currencyCode TEXT NOT NULL,
                lastFour TEXT NOT NULL,
                expiryMonth INTEGER,
                expiryYear INTEGER,
                status TEXT NOT NULL,
                isArchived INTEGER NOT NULL,
                PRIMARY KEY(id),
                FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE NO ACTION
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_cards_accountId ON bank_cards(accountId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_cards_lastFour_accountId ON bank_cards(lastFour, accountId)")
    }
}
