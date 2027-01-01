package com.mizanflow

import android.app.Application
import androidx.room.Room
import com.mizanflow.data.local.FinanceDatabase
import com.mizanflow.data.local.MIGRATION_1_2
import com.mizanflow.data.local.MIGRATION_2_3
import com.mizanflow.data.local.MIGRATION_3_4
import com.mizanflow.data.local.MIGRATION_4_5
import com.mizanflow.data.local.MIGRATION_5_6
import com.mizanflow.data.local.MIGRATION_6_7
import com.mizanflow.data.local.MIGRATION_7_8
import com.mizanflow.data.local.MIGRATION_8_9
import com.mizanflow.data.local.MIGRATION_9_10
import com.mizanflow.data.local.MIGRATION_10_11

class FinanceApplication : Application() {
    val database: FinanceDatabase by lazy {
        Room.databaseBuilder(
            applicationContext,
            FinanceDatabase::class.java,
            "mizanflow.db"
        ).addMigrations(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
            MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
            MIGRATION_9_10, MIGRATION_10_11
        ).build()
    }
}
