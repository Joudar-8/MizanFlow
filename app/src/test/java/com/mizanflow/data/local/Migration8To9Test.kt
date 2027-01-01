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
class Migration8To9Test {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val databaseName = "cash-withdrawal-migration-${UUID.randomUUID()}.db"

    @After
    fun cleanup() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun preservesExistingTransfersAndDefaultsTheirPurposeToInternalTransfer() {
        openVersion8Database().use { helper ->
            helper.writableDatabase.execSQL(
                """
                INSERT INTO internal_transfers (
                    id, sourceAccountId, destinationAccountId, sourceAmount, destinationAmount,
                    sourceCurrencyCode, destinationCurrencyCode, exchangeRate, feeAmount,
                    feeCurrencyCode, occurredAtEpochMillis, description, isHidden, isVoided
                ) VALUES (
                    'legacy-transfer', 'bank', 'savings', '10', '10',
                    'EUR', 'EUR', '1', '0', 'EUR', 1735689600000, NULL, 0, 0
                )
                """.trimIndent()
            )
        }

        openVersion9Database().use { helper ->
            helper.writableDatabase.query(
                "SELECT id, purpose FROM internal_transfers WHERE id = 'legacy-transfer'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy-transfer", cursor.getString(0))
                assertEquals("INTERNAL_TRANSFER", cursor.getString(1))
            }
        }
    }

    private fun openVersion8Database(): SupportSQLiteOpenHelper =
        openDatabase(8) { _, _, _ -> error("Version 8 must not upgrade.") }

    private fun openVersion9Database(): SupportSQLiteOpenHelper =
        openDatabase(9) { db, oldVersion, newVersion ->
            require(oldVersion == 8 && newVersion == 9)
            MIGRATION_8_9.migrate(db)
        }

    private fun openDatabase(
        version: Int,
        onUpgrade: (SupportSQLiteDatabase, Int, Int) -> Unit
    ): SupportSQLiteOpenHelper {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    if (version == 8) {
                        db.execSQL(
                            """
                            CREATE TABLE internal_transfers (
                                id TEXT NOT NULL PRIMARY KEY,
                                sourceAccountId TEXT NOT NULL,
                                destinationAccountId TEXT NOT NULL,
                                sourceAmount TEXT NOT NULL,
                                destinationAmount TEXT NOT NULL,
                                sourceCurrencyCode TEXT NOT NULL,
                                destinationCurrencyCode TEXT NOT NULL,
                                exchangeRate TEXT NOT NULL,
                                feeAmount TEXT NOT NULL,
                                feeCurrencyCode TEXT NOT NULL,
                                occurredAtEpochMillis INTEGER NOT NULL,
                                description TEXT,
                                isHidden INTEGER NOT NULL,
                                isVoided INTEGER NOT NULL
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
