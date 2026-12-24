package com.kursatkaankara.boring.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.kursatkaankara.boring.BoringApplication
import com.kursatkaankara.boring.data.BoringRepository
import com.kursatkaankara.boring.databinding.ActivityMainBinding
import com.kursatkaankara.boring.domain.DismissSessionTracker
import com.kursatkaankara.boring.service.UnlockMonitorService
import com.kursatkaankara.boring.util.DismissCountFormatter
import com.kursatkaankara.boring.util.PermissionHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: BoringRepository
    private lateinit var sessionTracker: DismissSessionTracker
    private var timeReceiverRegistered = false
    private var isFinishingSilently = false

    private val timeAndDateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateDismissCountDisplay()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val app = application as BoringApplication
        repository = app.repository
        app.registerMainActivity(this)

        val restoredCounted = savedInstanceState?.getBoolean(STATE_HAS_COUNTED, false) ?: false
        sessionTracker = DismissSessionTracker(initialHasCounted = restoredCounted)

        applyEdgeToEdgeInsets()
        setupListeners()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_FROM_UNLOCK, false)) {
            sessionTracker.onNewSession()
        }
        refreshUi()
    }

    override fun onStart() {
        super.onStart()
        UnlockMonitorService.hideOverlaySilently(this)
        UnlockMonitorService.syncWithPreference(this, repository.isAutoOpenEnabled())
        registerTimeAndDateReceiver()
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        sessionTracker.onResume()
        refreshUi()
    }

    override fun onStop() {
        unregisterTimeAndDateReceiver()
        super.onStop()
    }

    override fun onDestroy() {
        (application as BoringApplication).unregisterMainActivity(this)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_HAS_COUNTED, sessionTracker.hasCountedCurrentSession)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isFinishingSilently) return
        val isInteractive = PermissionHelper.isScreenInteractive(this)
        if (sessionTracker.tryCountUserLeave(isInteractive)) {
            repository.incrementTodayDismissCount()
            finish()
        }
    }

    fun finishSilently() {
        isFinishingSilently = true
        finish()
    }

    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { view, insets ->
            val barsAndCutout = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            view.setPadding(
                barsAndCutout.left,
                barsAndCutout.top,
                barsAndCutout.right,
                barsAndCutout.bottom,
            )
            insets
        }
    }

    private fun setupListeners() {
        binding.closeButton.setOnClickListener {
            dismissScreen()
        }

        binding.settingsButton.setOnClickListener {
            openSettings()
        }

        binding.permissionBanner.setOnClickListener {
            openSettings()
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    dismissScreen()
                }
            },
        )
    }

    private fun dismissScreen() {
        if (sessionTracker.tryCountExplicitDismiss()) {
            repository.incrementTodayDismissCount()
        }
        finish()
    }

    private fun openSettings() {
        sessionTracker.onOpenSettings()
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun refreshUi() {
        updateDismissCountDisplay()
        updatePermissionBanner()
    }

    private fun updateDismissCountDisplay() {
        val count = repository.getTodayDismissCount()
        binding.dismissCountText.text = DismissCountFormatter.formatTodayCount(this, count)
    }

    private fun updatePermissionBanner() {
        val needsOverlay = repository.isAutoOpenEnabled() && !PermissionHelper.canDrawOverlays(this)
        binding.permissionBanner.visibility = if (needsOverlay) View.VISIBLE else View.GONE
    }

    private fun registerTimeAndDateReceiver() {
        if (timeReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            timeAndDateReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        timeReceiverRegistered = true
    }

    private fun unregisterTimeAndDateReceiver() {
        if (!timeReceiverRegistered) return
        runCatching { unregisterReceiver(timeAndDateReceiver) }
        timeReceiverRegistered = false
    }

    companion object {
        const val EXTRA_FROM_UNLOCK = "extra_from_unlock"
        private const val STATE_HAS_COUNTED = "state_has_counted"
    }
}
