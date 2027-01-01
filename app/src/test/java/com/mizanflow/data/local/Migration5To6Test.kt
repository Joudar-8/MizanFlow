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
class Migration5To6Test {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val databaseName = "migration-${UUID.randomUUID()}.db"

    @After
    fun cleanup() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun preservesLegacyTransactionsAndAddsNullableMerchantCategoryFields() {
        openVersion5Database().use { helper ->
            val db = helper.writableDatabase
            db.execSQL(
                """
                INSERT INTO transactions (
                    id, accountId, transactionType, amount, currencyCode,
                    occurredAtEpochMillis, description, isExcludedFromTotals,
                    isHidden, transferId
                ) VALUES (
                    'legacy-transaction', 'account-1', 'EXPENSE', '12.50', 'EUR',
                    1735689600000, 'Groceries', 0, 1, NULL
                )
                """.trimIndent()
            )
        }

        openVersion6Database().use { helper ->
            val db = helper.writableDatabase
            db.query(
                "SELECT id, amount, currencyCode, description, isHidden, merchantName, categoryId " +
                    "FROM transactions WHERE id = 'legacy-transaction'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy-transaction", cursor.getString(0))
                assertEquals("12.50", cursor.getString(1))
                assertEquals("EUR", cursor.getString(2))
                assertEquals("Groceries", cursor.getString(3))
                assertEquals(1, cursor.getInt(4))
                assertTrue(cursor.isNull(5))
                assertTrue(cursor.isNull(6))
                assertFalse(cursor.moveToNext())
            }

            val columns = mutableSetOf<String>()
            db.query("PRAGMA table_info(transactions)").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) columns += cursor.getString(nameIndex)
            }
            assertTrue(columns.contains("merchantName"))
            assertTrue(columns.contains("categoryId"))

            val indexes = mutableSetOf<String>()
            db.query("PRAGMA index_list('transactions')").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) indexes += cursor.getString(nameIndex)
            }
            assertTrue(indexes.contains("index_transactions_merchantName"))
            assertTrue(indexes.contains("index_transactions_categoryId"))

            db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'categories'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
            db.query(
                "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_categories_type_name'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        }
    }

    private fun openVersion5Database(): SupportSQLiteOpenHelper =
        openDatabase(version = 5, onUpgrade = { _, _, _ -> error("Version 5 must not upgrade.") })

    private fun openVersion6Database(): SupportSQLiteOpenHelper =
        openDatabase(version = 6, onUpgrade = { db, oldVersion, newVersion ->
            require(oldVersion == 5 && newVersion == 6)
            MIGRATION_5_6.migrate(db)
        })

    private fun openDatabase(
        version: Int,
        onUpgrade: (SupportSQLiteDatabase, Int, Int) -> Unit
    ): SupportSQLiteOpenHelper {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    if (version == 5) {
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
                                isHidden INTEGER NOT NULL,
                                transferId TEXT
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "CREATE INDEX index_transactions_accountId ON transactions(accountId)"
                        )
                        db.execSQL(
                            "CREATE INDEX index_transactions_occurredAtEpochMillis " +
                                "ON transactions(occurredAtEpochMillis)"
                        )
                        db.execSQL(
                            "CREATE INDEX index_transactions_transferId ON transactions(transferId)"
                        )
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
