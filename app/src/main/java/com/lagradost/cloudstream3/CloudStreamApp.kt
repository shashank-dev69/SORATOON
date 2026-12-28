package com.lagradost.cloudstream3

import android.content.Context
import com.lagradost.cloudstream3.utils.DataStore

@Suppress("unused")
class CloudStreamApp {
    companion object {
        var context: Context? = null

        fun getKey(path: String): String? {
            val ctx = context ?: return null
            return DataStore.getSharedPrefs(ctx).getString(path, null)
        }

        fun setKey(path: String, value: Any?) {
            val ctx = context ?: return
            val prefs = DataStore.getSharedPrefs(ctx).edit()
            when (value) {
                null -> prefs.remove(path)
                is String -> prefs.putString(path, value)
                is Int -> prefs.putInt(path, value)
                is Long -> prefs.putLong(path, value)
                is Float -> prefs.putFloat(path, value)
                is Boolean -> prefs.putBoolean(path, value)
                else -> prefs.putString(path, mapper.writeValueAsString(value))
            }
            prefs.apply()
        }

        fun removeKey(path: String) {
            val ctx = context ?: return
            DataStore.getSharedPrefs(ctx).edit().remove(path).apply()
        }
    }
}
