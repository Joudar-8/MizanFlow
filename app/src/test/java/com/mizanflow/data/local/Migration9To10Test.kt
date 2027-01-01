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
class Migration9To10Test {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val databaseName = "budget-migration-${UUID.randomUUID()}.db"

    @After
    fun cleanup() { context.deleteDatabase(databaseName) }

    @Test
    fun createsBudgetStorageWithoutChangingExistingFinancialRows() {
        openVersion9Database().use { helper ->
            helper.writableDatabase.execSQL(
                "CREATE TABLE transactions (id TEXT NOT NULL PRIMARY KEY, amount TEXT NOT NULL)"
            )
            helper.writableDatabase.execSQL("INSERT INTO transactions (id, amount) VALUES ('old', '12.50')")
        }

        openVersion10Database().use { helper ->
            val db = helper.writableDatabase
            db.query("SELECT amount FROM transactions WHERE id = 'old'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("12.50", cursor.getString(0))
            }
            db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'budgets'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
            db.query("PRAGMA index_list('budgets')").use { cursor ->
                var hasUnique = false
                while (cursor.moveToNext()) {
                    if (cursor.getInt(cursor.getColumnIndexOrThrow("unique")) == 1) hasUnique = true
                }
                assertTrue(hasUnique)
            }
        }
    }

    private fun openVersion9Database(): SupportSQLiteOpenHelper = openDatabase(9) { _, _, _ ->
        error("Version 9 must not upgrade.")
    }

    private fun openVersion10Database(): SupportSQLiteOpenHelper = openDatabase(10) { db, old, new ->
        require(old == 9 && new == 10)
        MIGRATION_9_10.migrate(db)
    }

    private fun openDatabase(version: Int, onUpgrade: (SupportSQLiteDatabase, Int, Int) -> Unit): SupportSQLiteOpenHelper {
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
