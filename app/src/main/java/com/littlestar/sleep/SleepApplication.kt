package com.littlestar.sleep

import android.app.Application
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.data.SleepRepository

class SleepApplication : Application() {
    val database: SleepDatabase by lazy { SleepDatabase.getInstance(this) }
    val repository: SleepRepository by lazy { SleepRepository(database.sleepDao()) }
}
