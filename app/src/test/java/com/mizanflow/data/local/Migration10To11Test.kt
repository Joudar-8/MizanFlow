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
class Migration10To11Test {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val databaseName = "statement-import-migration-${UUID.randomUUID()}.db"

    @After
    fun cleanup() { context.deleteDatabase(databaseName) }

    @Test
    fun addsImportAuditTablesAndProvenanceWithoutChangingExistingTransactions() {
        openDatabase(10) { _, _, _ -> error("Version 10 must not upgrade.") }.use { helper ->
            helper.writableDatabase.execSQL(
                "CREATE TABLE transactions (id TEXT NOT NULL PRIMARY KEY, amount TEXT NOT NULL)"
            )
            helper.writableDatabase.execSQL(
                "INSERT INTO transactions (id, amount) VALUES ('legacy', '25.40')"
            )
        }

        openDatabase(11) { db, old, new ->
            assertEquals(10, old)
            assertEquals(11, new)
            MIGRATION_10_11.migrate(db)
        }.use { helper ->
            val db = helper.writableDatabase
            db.query("SELECT amount, statementImportEntryId FROM transactions WHERE id = 'legacy'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("25.40", cursor.getString(0))
                assertTrue(cursor.isNull(1))
            }
            listOf("statement_import_batches", "statement_import_entries").forEach { table ->
                db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf<Any>(table)).use { cursor ->
                    assertTrue("Missing table $table", cursor.moveToFirst())
                }
            }
            db.query("PRAGMA index_list('transactions')").use { cursor ->
                var found = false
                while (cursor.moveToNext()) {
                    if (cursor.getString(cursor.getColumnIndexOrThrow("name")) ==
                        "index_transactions_statementImportEntryId"
                    ) found = true
                }
                assertTrue(found)
            }
        }
    }

    private fun openDatabase(
        version: Int,
        onUpgrade: (SupportSQLiteDatabase, Int, Int) -> Unit
    ): SupportSQLiteOpenHelper {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                    onUpgrade.invoke(db, oldVersion, newVersion)
            }).build()
        return FrameworkSQLiteOpenHelperFactory().create(configuration)
    }
}
