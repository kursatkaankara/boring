package com.kursatkaankara.boring

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.kursatkaankara.boring.data.BoringRepository
import com.kursatkaankara.boring.data.SharedPreferencesStorage
import com.kursatkaankara.boring.service.UnlockMonitorService
import com.kursatkaankara.boring.ui.MainActivity
import java.lang.ref.WeakReference

class BoringApplication : Application() {

    val repository: BoringRepository by lazy {
        BoringRepository(SharedPreferencesStorage(this))
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mainActivityRef: WeakReference<MainActivity>? = null

    override fun onCreate() {
        super.onCreate()
        UnlockMonitorService.syncWithPreference(this, repository.isAutoOpenEnabled())
    }

    fun registerMainActivity(activity: MainActivity) {
        mainActivityRef = WeakReference(activity)
    }

    fun unregisterMainActivity(activity: MainActivity) {
        if (mainActivityRef?.get() === activity) {
            mainActivityRef = null
        }
    }

    fun finishMainActivitySilently() {
        val action = {
            mainActivityRef?.get()?.finishSilently()
            Unit
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }
}
