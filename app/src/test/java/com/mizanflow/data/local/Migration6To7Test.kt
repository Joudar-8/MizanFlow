package com.mizanflow.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class Migration6To7Test {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val databaseName = "migration-${UUID.randomUUID()}.db"

    @After
    fun cleanup() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun preservesLegacyTransactionsAndAddsRefundAuditFields() {
        openVersion6Database().use { helper ->
            helper.writableDatabase.execSQL(
                """
                INSERT INTO transactions (
                    id, accountId, transactionType, amount, currencyCode,
                    occurredAtEpochMillis, description, isExcludedFromTotals,
                    isHidden, transferId, merchantName, categoryId
                ) VALUES (
                    'legacy-expense', 'account-1', 'EXPENSE', '12.50', 'EUR',
                    1735689600000, 'Groceries', 0, 1, NULL, 'Market', NULL
                )
                """.trimIndent()
            )
        }

        openVersion7Database().use { helper ->
            val db = helper.writableDatabase
            db.query(
                "SELECT id, amount, currencyCode, description, isHidden, merchantName, " +
                    "originalTransactionId, isVoided, voidedAtEpochMillis, voidReason " +
                    "FROM transactions WHERE id = 'legacy-expense'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy-expense", cursor.getString(0))
                assertEquals("12.50", cursor.getString(1))
                assertEquals("EUR", cursor.getString(2))
                assertEquals("Groceries", cursor.getString(3))
                assertEquals(1, cursor.getInt(4))
                assertEquals("Market", cursor.getString(5))
                assertTrue(cursor.isNull(6))
                assertEquals(0, cursor.getInt(7))
                assertTrue(cursor.isNull(8))
                assertTrue(cursor.isNull(9))
                assertFalse(cursor.moveToNext())
            }

            val indexes = mutableSetOf<String>()
            db.query("PRAGMA index_list('transactions')").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) indexes += cursor.getString(nameIndex)
            }
            assertTrue(indexes.contains("index_transactions_originalTransactionId"))
        }
    }

    private fun openVersion6Database(): SupportSQLiteOpenHelper =
        openDatabase(version = 6, onUpgrade = { _, _, _ -> error("Version 6 must not upgrade.") })

    private fun openVersion7Database(): SupportSQLiteOpenHelper =
        openDatabase(version = 7, onUpgrade = { db, oldVersion, newVersion ->
            require(oldVersion == 6 && newVersion == 7)
            MIGRATION_6_7.migrate(db)
        })

    private fun openDatabase(
        version: Int,
        onUpgrade: (SupportSQLiteDatabase, Int, Int) -> Unit
    ): SupportSQLiteOpenHelper {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    if (version == 6) {
                        db.execSQL(
                            """
                            CREATE TABLE transactions (
                                id TEXT NOT NULL PRIMARY KEY,
                                accountId TEXT NOT NULL,
                                transactionType TEXT NOT NULL,
                                amount TEXT NOT NULL,
                                currencyCode TEXT NOT NULL,
                                occurredAtEpochMillis INTEGER NOT NULL,
                                description TEXT,
                                isExcludedFromTotals INTEGER NOT NULL,
                                isHidden INTEGER NOT NULL DEFAULT 0,
                                transferId TEXT,
                                merchantName TEXT,
                                categoryId TEXT
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX index_transactions_accountId ON transactions(accountId)")
                        db.execSQL("CREATE INDEX index_transactions_occurredAtEpochMillis ON transactions(occurredAtEpochMillis)")
                        db.execSQL("CREATE INDEX index_transactions_transferId ON transactions(transferId)")
                        db.execSQL("CREATE INDEX index_transactions_merchantName ON transactions(merchantName)")
                        db.execSQL("CREATE INDEX index_transactions_categoryId ON transactions(categoryId)")
                    }
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    onUpgrade.invoke(db, oldVersion, newVersion)
                }
            })
            .build()
        return FrameworkSQLiteOpenHelperFactory().create(configuration)
    }
}
