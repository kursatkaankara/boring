package com.kursatkaankara.boring.ui

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.kursatkaankara.boring.BoringApplication
import com.kursatkaankara.boring.BuildConfig
import com.kursatkaankara.boring.R
import com.kursatkaankara.boring.data.BoringRepository
import com.kursatkaankara.boring.databinding.ActivitySettingsBinding
import com.kursatkaankara.boring.service.UnlockMonitorService
import com.kursatkaankara.boring.util.PermissionHelper
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var repository: BoringRepository
    private val mainHandler = Handler(Looper.getMainLooper())
    private val refreshStatusRunnable = Runnable {
        if (!isDestroyed && !isFinishing) {
            updateServiceStatusChip()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        updatePermissionStatuses()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = (application as BoringApplication).repository

        applyEdgeToEdgeInsets()
        setupViews()
        hideOverlayIfRequested(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        hideOverlayIfRequested(intent)
    }

    override fun onResume() {
        super.onResume()
        UnlockMonitorService.syncWithPreference(this, repository.isAutoOpenEnabled())
        refreshState()
        scheduleStatusRefresh()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::repository.isInitialized) {
            refreshState()
        }
    }

    override fun onPause() {
        mainHandler.removeCallbacks(refreshStatusRunnable)
        super.onPause()
    }

    private fun hideOverlayIfRequested(sourceIntent: Intent?) {
        if (sourceIntent?.getBooleanExtra(EXTRA_HIDE_OVERLAY, false) == true) {
            sourceIntent.removeExtra(EXTRA_HIDE_OVERLAY)
            UnlockMonitorService.hideOverlaySilently(this)
        }
    }

    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.settingsRoot) { view, insets ->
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

    private fun setupViews() {
        binding.backButton.setOnClickListener {
            finish()
        }

        binding.autoOpenSwitch.isChecked = repository.isAutoOpenEnabled()
        binding.autoOpenSwitch.setOnCheckedChangeListener { _, isChecked ->
            repository.setAutoOpenEnabled(isChecked)
            UnlockMonitorService.syncWithPreference(this, isChecked)
            updateServiceStatusChip()
            scheduleStatusRefresh()
        }
        binding.autoOpenRow.setOnClickListener {
            binding.autoOpenSwitch.toggle()
        }

        binding.testOverlayRow.setOnClickListener {
            if (PermissionHelper.canDrawOverlays(this)) {
                UnlockMonitorService.showTestOverlay(this)
            } else {
                PermissionHelper.openOverlaySettings(this)
            }
        }

        binding.overlayPermissionRow.setOnClickListener {
            PermissionHelper.openOverlaySettings(this)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            binding.notificationPermissionRow.setOnClickListener {
                handleNotificationPermissionClick()
            }
        } else {
            binding.notificationPermissionRow.visibility = View.GONE
            binding.notificationDivider.visibility = View.GONE
        }

        binding.batteryPermissionRow.setOnClickListener {
            PermissionHelper.openBatteryOptimizationSettings(this)
        }

        binding.versionText.text = getString(R.string.version_label, BuildConfig.VERSION_NAME)
    }

    private fun scheduleStatusRefresh() {
        mainHandler.removeCallbacks(refreshStatusRunnable)
        mainHandler.postDelayed(refreshStatusRunnable, STATUS_REFRESH_DELAY_MS)
    }

    private fun handleNotificationPermissionClick() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

        val granted = PermissionHelper.hasNotificationPermission(this)
        if (granted) {
            PermissionHelper.openNotificationSettings(this)
            return
        }

        val prefs = getPreferences(MODE_PRIVATE)
        val hasRequestedBefore = prefs.getBoolean(KEY_NOTIFICATION_REQUESTED, false)
        val shouldShowRationale = shouldShowRequestPermissionRationale(
            Manifest.permission.POST_NOTIFICATIONS,
        )
        if (!hasRequestedBefore || shouldShowRationale) {
            prefs.edit().putBoolean(KEY_NOTIFICATION_REQUESTED, true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            PermissionHelper.openNotificationSettings(this)
        }
    }

    private fun refreshState() {
        binding.autoOpenSwitch.isChecked = repository.isAutoOpenEnabled()
        binding.todayCountValue.text = String.format(
            Locale.getDefault(),
            "%d",
            repository.getTodayDismissCount(),
        )
        updateServiceStatusChip()
        updatePermissionStatuses()
    }

    private fun updateServiceStatusChip() {
        val enabled = repository.isAutoOpenEnabled()
        val hasOverlay = PermissionHelper.canDrawOverlays(this)
        val serviceRunning = UnlockMonitorService.isRunning

        when {
            !enabled -> applyNeutralChip(binding.serviceStatusChip, R.string.status_service_off)
            !hasOverlay -> applyWarningChip(
                binding.serviceStatusChip,
                R.string.status_service_needs_permission,
            )
            serviceRunning -> applyGrantedChip(
                binding.serviceStatusChip,
                R.string.status_service_active,
            )
            else -> applyWarningChip(binding.serviceStatusChip, R.string.status_service_starting)
        }
    }

    private fun updatePermissionStatuses() {
        applyStatusChip(
            chip = binding.overlayStatusChip,
            granted = PermissionHelper.canDrawOverlays(this),
            missingLabelRes = R.string.status_required,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            applyStatusChip(
                chip = binding.notificationStatusChip,
                granted = PermissionHelper.hasNotificationPermission(this),
                missingLabelRes = R.string.status_recommended,
            )
        }

        applyStatusChip(
            chip = binding.batteryStatusChip,
            granted = PermissionHelper.isIgnoringBatteryOptimizations(this),
            missingLabelRes = R.string.status_recommended,
        )
    }

    private fun applyStatusChip(chip: TextView, granted: Boolean, missingLabelRes: Int) {
        if (granted) {
            applyGrantedChip(chip, R.string.status_granted)
        } else {
            applyWarningChip(chip, missingLabelRes)
        }
    }

    private fun applyGrantedChip(chip: TextView, labelRes: Int) {
        chip.setText(labelRes)
        chip.setBackgroundResource(R.drawable.bg_status_chip_granted)
        chip.setTextColor(ContextCompat.getColor(this, R.color.status_ok_text))
    }

    private fun applyWarningChip(chip: TextView, labelRes: Int) {
        chip.setText(labelRes)
        chip.setBackgroundResource(R.drawable.bg_status_chip_warning)
        chip.setTextColor(ContextCompat.getColor(this, R.color.status_warn_text))
    }

    private fun applyNeutralChip(chip: TextView, labelRes: Int) {
        chip.setText(labelRes)
        chip.setBackgroundResource(R.drawable.bg_dismiss_button)
        chip.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
    }

    companion object {
        const val EXTRA_HIDE_OVERLAY = "extra_hide_overlay"
        private const val KEY_NOTIFICATION_REQUESTED = "notification_permission_requested"
        private const val STATUS_REFRESH_DELAY_MS = 300L
    }
}
