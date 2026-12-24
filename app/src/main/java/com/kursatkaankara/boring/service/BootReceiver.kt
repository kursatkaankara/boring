package com.kursatkaankara.boring.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kursatkaankara.boring.BoringApplication
import com.kursatkaankara.boring.data.BoringRepository
import com.kursatkaankara.boring.data.SharedPreferencesStorage

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) {
            return
        }

        val repository = (context.applicationContext as? BoringApplication)?.repository
            ?: BoringRepository(SharedPreferencesStorage(context))
        if (repository.isAutoOpenEnabled()) {
            UnlockMonitorService.start(context)
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )
    }
}
