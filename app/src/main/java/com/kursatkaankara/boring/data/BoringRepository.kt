package com.kursatkaankara.boring.data

import java.time.LocalDate

class BoringRepository(
    private val storage: KeyValueStorage,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) {

    @Synchronized
    fun isAutoOpenEnabled(): Boolean =
        storage.getBoolean(KEY_AUTO_OPEN_ENABLED, DEFAULT_AUTO_OPEN_ENABLED)

    @Synchronized
    fun setAutoOpenEnabled(enabled: Boolean) {
        storage.putBoolean(KEY_AUTO_OPEN_ENABLED, enabled)
    }

    @Synchronized
    fun getTodayDismissCount(): Int {
        val today = todayProvider().toString()
        val storedDate = storage.getString(KEY_DISMISS_DATE, null)
        if (storedDate != today) {
            storage.putIntAndString(KEY_DISMISS_COUNT, 0, KEY_DISMISS_DATE, today)
            return 0
        }
        return storage.getInt(KEY_DISMISS_COUNT, 0).coerceAtLeast(0)
    }

    @Synchronized
    fun incrementTodayDismissCount(): Int {
        val today = todayProvider().toString()
        val storedDate = storage.getString(KEY_DISMISS_DATE, null)
        val currentCount = if (storedDate == today) {
            storage.getInt(KEY_DISMISS_COUNT, 0).coerceAtLeast(0)
        } else {
            0
        }
        val updatedCount = currentCount + 1
        storage.putIntAndString(KEY_DISMISS_COUNT, updatedCount, KEY_DISMISS_DATE, today)
        return updatedCount
    }

    companion object {
        const val DEFAULT_AUTO_OPEN_ENABLED = true
        private const val KEY_AUTO_OPEN_ENABLED = "auto_open_enabled"
        private const val KEY_DISMISS_COUNT = "dismiss_count"
        private const val KEY_DISMISS_DATE = "dismiss_date"
    }
}
