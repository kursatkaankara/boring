package com.kursatkaankara.boring

import android.app.Application
import com.kursatkaankara.boring.data.BoringRepository
import com.kursatkaankara.boring.data.SharedPreferencesStorage
import com.kursatkaankara.boring.service.UnlockMonitorService

class BoringApplication : Application() {

    val repository: BoringRepository by lazy {
        BoringRepository(SharedPreferencesStorage(this))
    }

    override fun onCreate() {
        super.onCreate()
        UnlockMonitorService.syncWithPreference(this, repository.isAutoOpenEnabled())
    }
}
