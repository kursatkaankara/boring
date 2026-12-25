package com.kursatkaankara.boring.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kursatkaankara.boring.BoringApplication
import com.kursatkaankara.boring.R
import com.kursatkaankara.boring.domain.ScreenEvent
import com.kursatkaankara.boring.domain.UnlockLaunchPolicy
import com.kursatkaankara.boring.ui.BoringOverlayController
import com.kursatkaankara.boring.ui.MainActivity
import com.kursatkaankara.boring.ui.SettingsActivity
import com.kursatkaankara.boring.util.PermissionHelper
import java.lang.ref.WeakReference

class UnlockMonitorService : Service() {

    private val launchPolicy = UnlockLaunchPolicy()
    private lateinit var overlayController: BoringOverlayController
    private var receiverRegistered = false
    private var audioModeListener: Any? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_DATE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                -> {
                    overlayController.updateCountIfShowing()
                    return
                }

                Intent.ACTION_SCREEN_OFF -> {
                    overlayController.dismiss(countDismiss = false)
                }
            }

            val event = when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> ScreenEvent.SCREEN_OFF
                Intent.ACTION_SCREEN_ON -> ScreenEvent.SCREEN_ON
                Intent.ACTION_USER_PRESENT -> ScreenEvent.USER_PRESENT
                else -> return
            }

            val repository = (application as BoringApplication).repository
            val shouldOpen = launchPolicy.shouldLaunch(
                event = event,
                isAutoOpenEnabled = repository.isAutoOpenEnabled(),
                isKeyguardLocked = PermissionHelper.isKeyguardLocked(context),
                isCallActive = PermissionHelper.isCallActive(context),
                canDrawOverlays = PermissionHelper.canDrawOverlays(context),
                nowElapsedMs = SystemClock.elapsedRealtime(),
                isOverlayShowing = overlayController.isShowing(),
            )

            if (shouldOpen) {
                if (!overlayController.show()) {
                    launchMainActivityFallback()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val app = application as BoringApplication
        overlayController = BoringOverlayController(
            context = this,
            repository = app.repository,
            onShown = { app.finishMainActivitySilently() },
            onDismissed = {
                // A Settings preview may have started the service while auto-open is off.
                if (!app.repository.isAutoOpenEnabled()) {
                    stopSelf()
                }
            },
        )
        activeInstance = WeakReference(this)
        isRunning = true

        createNotificationChannel()
        startForegroundCompat()
        registerScreenReceiver()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            registerAudioModeListener()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        val repository = (application as BoringApplication).repository

        return when (intent?.action) {
            ACTION_HIDE_OVERLAY_SILENT -> {
                overlayController.dismiss(countDismiss = false)
                if (!repository.isAutoOpenEnabled()) {
                    stopSelf()
                    START_NOT_STICKY
                } else {
                    START_STICKY
                }
            }

            ACTION_TEST_OVERLAY -> {
                val shown = overlayController.show(preview = true)
                if (!shown && !repository.isAutoOpenEnabled()) {
                    stopSelf()
                }
                if (repository.isAutoOpenEnabled()) START_STICKY else START_NOT_STICKY
            }

            else -> {
                if (!repository.isAutoOpenEnabled()) {
                    overlayController.dismiss(countDismiss = false)
                    stopSelf()
                    START_NOT_STICKY
                } else {
                    START_STICKY
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayController.onConfigurationChanged()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            unregisterAudioModeListener()
        }
        unregisterScreenReceiver()
        if (::overlayController.isInitialized) {
            overlayController.dismiss(countDismiss = false)
        }
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        // RECEIVER_EXPORTED is required on Android 13+ so SystemUI-dispatched ACTION_USER_PRESENT is delivered.
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        receiverRegistered = true
    }

    private fun unregisterScreenReceiver() {
        if (!receiverRegistered) return
        runCatching { unregisterReceiver(screenReceiver) }
        receiverRegistered = false
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerAudioModeListener() {
        val audioManager = getSystemService(AudioManager::class.java) ?: return
        val listener = AudioManager.OnModeChangedListener { mode ->
            when (mode) {
                AudioManager.MODE_RINGTONE,
                AudioManager.MODE_IN_CALL,
                AudioManager.MODE_IN_COMMUNICATION,
                -> overlayController.dismiss(countDismiss = false)
            }
        }
        runCatching {
            audioManager.addOnModeChangedListener(ContextCompat.getMainExecutor(this), listener)
            audioModeListener = listener
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun unregisterAudioModeListener() {
        val listener = audioModeListener as? AudioManager.OnModeChangedListener ?: return
        val audioManager = getSystemService(AudioManager::class.java) ?: return
        runCatching { audioManager.removeOnModeChangedListener(listener) }
        audioModeListener = null
    }

    private fun launchMainActivityFallback() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(MainActivity.EXTRA_FROM_UNLOCK, true)
        }
        runCatching { startActivity(launchIntent) }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun startForegroundCompat(): Boolean {
        val notification = buildNotification()
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        // Android 12+ may throw ForegroundServiceStartNotAllowedException (or SecurityException)
        // when the system restarts the sticky service from the background; never crash for it.
        return runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        }.isSuccess
    }

    private fun buildNotification(): Notification {
        // NO_USER_ACTION keeps MainActivity.onUserLeaveHint from counting this as a dismissal.
        val openSettingsIntent = Intent(this, SettingsActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION,
            )
            putExtra(SettingsActivity.EXTRA_HIDE_OVERLAY, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openSettingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_active_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "boring_unlock_monitor"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_HIDE_OVERLAY_SILENT = "com.kursatkaankara.boring.action.HIDE_OVERLAY_SILENT"
        private const val ACTION_TEST_OVERLAY = "com.kursatkaankara.boring.action.TEST_OVERLAY"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        private var activeInstance: WeakReference<UnlockMonitorService>? = null

        fun syncWithPreference(context: Context, enabled: Boolean) {
            if (enabled) {
                start(context)
            } else {
                stop(context)
            }
        }

        fun start(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, UnlockMonitorService::class.java)
            runCatching {
                ContextCompat.startForegroundService(appContext, intent)
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            val instance = activeInstance?.get()
            if (instance != null && instance::overlayController.isInitialized) {
                instance.overlayController.dismiss(countDismiss = false)
            }
            appContext.stopService(Intent(appContext, UnlockMonitorService::class.java))
        }

        fun hideOverlaySilently(context: Context) {
            val instance = activeInstance?.get()
            if (instance != null && instance::overlayController.isInitialized) {
                instance.overlayController.dismiss(countDismiss = false)
                return
            }
            if (!isRunning) return
            val appContext = context.applicationContext
            val intent = Intent(appContext, UnlockMonitorService::class.java).apply {
                action = ACTION_HIDE_OVERLAY_SILENT
            }
            runCatching { appContext.startService(intent) }
        }

        fun showTestOverlay(context: Context) {
            val instance = activeInstance?.get()
            if (instance != null && instance::overlayController.isInitialized) {
                instance.overlayController.show(preview = true)
                return
            }
            val appContext = context.applicationContext
            val intent = Intent(appContext, UnlockMonitorService::class.java).apply {
                action = ACTION_TEST_OVERLAY
            }
            runCatching {
                ContextCompat.startForegroundService(appContext, intent)
            }
        }
    }
}
