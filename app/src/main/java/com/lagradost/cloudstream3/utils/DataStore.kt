package com.lagradost.cloudstream3.utils

import android.content.Context
import android.content.SharedPreferences

@Suppress("unused")
object DataStore {
    private const val PREF_NAME = "cloudstream_plugin_datastore"

    fun getSharedPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }
}
