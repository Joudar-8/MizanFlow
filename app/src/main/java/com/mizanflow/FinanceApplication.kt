package com.mizanflow

import android.app.Application
import androidx.room.Room
import com.mizanflow.data.local.FinanceDatabase

class FinanceApplication : Application() {
    val database: FinanceDatabase by lazy {
        Room.databaseBuilder(
            applicationContext,
            FinanceDatabase::class.java,
            "mizanflow.db"
        ).build()
    }
}
