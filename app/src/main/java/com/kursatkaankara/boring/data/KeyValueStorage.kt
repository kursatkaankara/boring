package com.kursatkaankara.boring.data

import android.content.Context
import android.content.SharedPreferences

interface KeyValueStorage {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getInt(key: String, defaultValue: Int): Int
    fun getString(key: String, defaultValue: String?): String?
    fun putIntAndString(intKey: String, intValue: Int, stringKey: String, stringValue: String)
}

class SharedPreferencesStorage(
    private val prefs: SharedPreferences,
) : KeyValueStorage {

    constructor(context: Context, name: String = PREFS_NAME) : this(
        context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE),
    )

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        prefs.getInt(key, defaultValue)

    override fun getString(key: String, defaultValue: String?): String? =
        prefs.getString(key, defaultValue)

    override fun putIntAndString(
        intKey: String,
        intValue: Int,
        stringKey: String,
        stringValue: String,
    ) {
        prefs.edit()
            .putInt(intKey, intValue)
            .putString(stringKey, stringValue)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "boring_prefs"
    }
}
