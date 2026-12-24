package com.kursatkaankara.boring.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BoringRepositoryTest {

    private class FakeKeyValueStorage : KeyValueStorage {
        private val booleans = mutableMapOf<String, Boolean>()
        private val ints = mutableMapOf<String, Int>()
        private val strings = mutableMapOf<String, String>()

        override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
            booleans[key] ?: defaultValue

        override fun putBoolean(key: String, value: Boolean) {
            booleans[key] = value
        }

        override fun getInt(key: String, defaultValue: Int): Int =
            ints[key] ?: defaultValue

        override fun getString(key: String, defaultValue: String?): String? =
            strings[key] ?: defaultValue

        override fun putIntAndString(
            intKey: String,
            intValue: Int,
            stringKey: String,
            stringValue: String,
        ) {
            ints[intKey] = intValue
            strings[stringKey] = stringValue
        }
    }

    @Test
    fun autoOpenIsEnabledByDefaultAndCanBeToggled() {
        val repository = BoringRepository(FakeKeyValueStorage())

        assertTrue(repository.isAutoOpenEnabled())

        repository.setAutoOpenEnabled(false)
        assertFalse(repository.isAutoOpenEnabled())

        repository.setAutoOpenEnabled(true)
        assertTrue(repository.isAutoOpenEnabled())
    }

    @Test
    fun dismissCountStartsAtZeroAndIncrementsWithinSameDay() {
        val currentDay = LocalDate.of(2026, 12, 24)
        val repository = BoringRepository(FakeKeyValueStorage()) { currentDay }

        assertEquals(0, repository.getTodayDismissCount())
        assertEquals(1, repository.incrementTodayDismissCount())
        assertEquals(2, repository.incrementTodayDismissCount())
        assertEquals(2, repository.getTodayDismissCount())
    }

    @Test
    fun dismissCountResetsAutomaticallyOnNextDay() {
        var currentDay = LocalDate.of(2026, 12, 24)
        val repository = BoringRepository(FakeKeyValueStorage()) { currentDay }

        repository.incrementTodayDismissCount()
        repository.incrementTodayDismissCount()
        assertEquals(2, repository.getTodayDismissCount())

        // Roll over past midnight
        currentDay = LocalDate.of(2026, 12, 25)
        assertEquals(0, repository.getTodayDismissCount())
        assertEquals(1, repository.incrementTodayDismissCount())
        assertEquals(1, repository.getTodayDismissCount())
    }

    @Test
    fun incrementAfterDayRolloverStartsFreshFromOne() {
        var currentDay = LocalDate.of(2026, 12, 24)
        val repository = BoringRepository(FakeKeyValueStorage()) { currentDay }

        repository.incrementTodayDismissCount()
        repository.incrementTodayDismissCount()
        repository.incrementTodayDismissCount()

        // Increment directly on the next day without reading first
        currentDay = LocalDate.of(2026, 12, 25)
        assertEquals(1, repository.incrementTodayDismissCount())
    }
}
