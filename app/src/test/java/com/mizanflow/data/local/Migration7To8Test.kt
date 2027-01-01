package com.mizanflow.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class Migration7To8Test {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val databaseName = "adjustment-migration-${UUID.randomUUID()}.db"

    @After
    fun cleanup() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun preservesExistingRowsAndAddsNullableAdjustmentFields() {
        openVersion7Database().use { helper ->
            helper.writableDatabase.execSQL(
                """
                INSERT INTO transactions (
                    id, accountId, transactionType, amount, currencyCode,
                    occurredAtEpochMillis, isExcludedFromTotals, isHidden,
                    originalTransactionId, isVoided
                ) VALUES (
                    'legacy-row', 'account-1', 'EXPENSE', '9.99', 'EUR',
                    1735689600000, 0, 0, NULL, 0
                )
                """.trimIndent()
            )
        }

        openVersion8Database().use { helper ->
            helper.writableDatabase.query(
                "SELECT id, amount, adjustmentDirection, adjustmentReason FROM transactions WHERE id = 'legacy-row'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy-row", cursor.getString(0))
                assertEquals("9.99", cursor.getString(1))
                assertTrue(cursor.isNull(2))
                assertTrue(cursor.isNull(3))
            }
        }
    }

    private fun openVersion7Database(): SupportSQLiteOpenHelper =
        openDatabase(7) { _, _, _ -> error("Version 7 must not upgrade.") }

    private fun openVersion8Database(): SupportSQLiteOpenHelper =
        openDatabase(8) { db, oldVersion, newVersion ->
            require(oldVersion == 7 && newVersion == 8)
            MIGRATION_7_8.migrate(db)
        }

    private fun openDatabase(
        version: Int,
        onUpgrade: (SupportSQLiteDatabase, Int, Int) -> Unit
    ): SupportSQLiteOpenHelper {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    if (version == 7) {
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
                                categoryId TEXT,
                                originalTransactionId TEXT,
                                isVoided INTEGER NOT NULL DEFAULT 0,
                                voidedAtEpochMillis INTEGER,
                                voidReason TEXT
                            )
                            """.trimIndent()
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
