package com.kursatkaankara.boring.ui

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.kursatkaankara.boring.R
import com.kursatkaankara.boring.data.BoringRepository
import com.kursatkaankara.boring.databinding.ActivityMainBinding
import com.kursatkaankara.boring.util.DismissCountFormatter
import com.kursatkaankara.boring.util.PermissionHelper

/**
 * Renders the distraction-free clock screen directly as a full-screen TYPE_APPLICATION_OVERLAY
 * window so it opens instantaneously on unlock across modern Android versions and OEMs that
 * block background startActivity() calls.
 */
class BoringOverlayController(
    context: Context,
    private val repository: BoringRepository,
    private val onShown: () -> Unit,
    private val onDismissed: () -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var showing = false

    private var overlayRoot: OverlayRootLayout? = null
    private var dismissCountView: TextView? = null
    private var themedContext: Context? = null

    /** True while the overlay was opened from Settings as a preview; closes are not counted. */
    private var isPreviewSession = false

    fun isShowing(): Boolean = showing

    fun show(preview: Boolean = false): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return showOnMain(preview)
        }
        mainHandler.post { showOnMain(preview) }
        return true
    }

    fun dismiss(countDismiss: Boolean) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dismissOnMain(countDismiss)
        } else {
            mainHandler.post { dismissOnMain(countDismiss) }
        }
    }

    fun updateCountIfShowing() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            updateCountOnMain()
        } else {
            mainHandler.post { updateCountOnMain() }
        }
    }

    /** Re-inflates the visible overlay so orientation- and locale-specific resources apply. */
    fun onConfigurationChanged() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            rebuildContentOnMain()
        } else {
            mainHandler.post { rebuildContentOnMain() }
        }
    }

    private fun showOnMain(preview: Boolean): Boolean {
        if (!PermissionHelper.canDrawOverlays(appContext)) {
            return false
        }
        val wm = windowManager ?: return false

        if (overlayRoot != null) {
            updateCountOnMain()
            return true
        }

        val contextWithTheme = ContextThemeWrapper(appContext, R.style.Theme_Boring)
        val container = OverlayRootLayout(contextWithTheme).apply {
            setBackgroundColor(ContextCompat.getColor(contextWithTheme, R.color.bg_black))
            onBackDismiss = { dismissOnMain(countDismiss = true) }
        }
        val binding = inflateContent(contextWithTheme, container)

        val params = buildLayoutParams()
        val added = runCatching { wm.addView(container, params) }.isSuccess
        if (!added) {
            return false
        }

        overlayRoot = container
        dismissCountView = binding.dismissCountText
        themedContext = contextWithTheme
        isPreviewSession = preview
        showing = true

        container.requestFocus()
        ViewCompat.requestApplyInsets(container)
        if (!preview) {
            onShown()
        }
        return true
    }

    private fun rebuildContentOnMain() {
        val container = overlayRoot ?: return
        val contextWithTheme = ContextThemeWrapper(appContext, R.style.Theme_Boring)

        container.removeAllViews()
        val binding = inflateContent(contextWithTheme, container)
        dismissCountView = binding.dismissCountText
        themedContext = contextWithTheme

        container.requestFocus()
        ViewCompat.requestApplyInsets(container)
    }

    private fun inflateContent(
        contextWithTheme: Context,
        container: OverlayRootLayout,
    ): ActivityMainBinding {
        val binding = ActivityMainBinding.inflate(
            LayoutInflater.from(contextWithTheme),
            container,
            true,
        )

        binding.permissionBanner.visibility = View.GONE
        binding.dismissCountText.text = DismissCountFormatter.formatTodayCount(
            contextWithTheme,
            repository.getTodayDismissCount(),
        )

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

        binding.closeButton.setOnClickListener {
            dismissOnMain(countDismiss = true)
        }

        binding.settingsButton.setOnClickListener {
            // Start Settings while the overlay is still visible to guarantee BAL privileges.
            val settingsIntent = Intent(appContext, SettingsActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            }
            runCatching { appContext.startActivity(settingsIntent) }
            dismissOnMain(countDismiss = false)
        }

        return binding
    }

    private fun dismissOnMain(countDismiss: Boolean) {
        val view = overlayRoot ?: return
        val wasPreview = isPreviewSession
        overlayRoot = null
        dismissCountView = null
        themedContext = null
        isPreviewSession = false
        showing = false

        if (countDismiss && !wasPreview) {
            repository.incrementTodayDismissCount()
        }

        val wm = windowManager
        if (wm != null) {
            runCatching { wm.removeViewImmediate(view) }
                .onFailure {
                    runCatching { wm.removeView(view) }
                }
        }
        onDismissed()
    }

    private fun updateCountOnMain() {
        val countView = dismissCountView ?: return
        val ctx = themedContext ?: appContext
        countView.text = DismissCountFormatter.formatTodayCount(
            ctx,
            repository.getTodayDismissCount(),
        )
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private class OverlayRootLayout(context: Context) : FrameLayout(context) {

        var onBackDismiss: (() -> Unit)? = null
        private var backKeyDown = false
        private var backInvokedCallback: Any? = null

        init {
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                when (event.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (event.repeatCount == 0) {
                            backKeyDown = true
                        }
                        return true
                    }

                    KeyEvent.ACTION_UP -> {
                        val shouldDismiss = backKeyDown && !event.isCanceled
                        backKeyDown = false
                        if (shouldDismiss) {
                            onBackDismiss?.invoke()
                        }
                        return true
                    }
                }
            }
            return super.dispatchKeyEvent(event)
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerBackInvokedCallback()
            }
        }

        override fun onDetachedFromWindow() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                unregisterBackInvokedCallback()
            }
            super.onDetachedFromWindow()
        }

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        private fun registerBackInvokedCallback() {
            val dispatcher = findOnBackInvokedDispatcher() ?: return
            val callback = OnBackInvokedCallback {
                onBackDismiss?.invoke()
            }
            dispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
            backInvokedCallback = callback
        }

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        private fun unregisterBackInvokedCallback() {
            val callback = backInvokedCallback as? OnBackInvokedCallback ?: return
            findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(callback)
            backInvokedCallback = null
        }
    }
}
