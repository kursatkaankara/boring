package com.kursatkaankara.boring.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kursatkaankara.boring.data.BoringRepository
import com.kursatkaankara.boring.data.SharedPreferencesStorage

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val repository = BoringRepository(SharedPreferencesStorage(context))
        if (repository.isAutoOpenEnabled()) {
            UnlockMonitorService.start(context)
        }
    }
}
