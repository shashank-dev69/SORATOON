package com.soratoon.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ContinueWatchingItem(
    val id: String,
    val title: String,
    val posterUrl: String? = null,
    val data: String,
    val pageUrl: String = "",
    val mode: String = "EVERYTHING",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Serializable
data class SavedListItem(
    val url: String,
    val name: String,
    val posterUrl: String? = null,
    val mode: String = "EVERYTHING",
    val addedAt: Long = System.currentTimeMillis()
)

object WatchHistoryStore {
    private const val PREFS = "soratoon_watch_history"
    private const val KEY_CONTINUE = "continue_watching"
    private const val KEY_MY_LIST = "my_list"

    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var appContext: Context

    private val _continueWatching = MutableStateFlow<List<ContinueWatchingItem>>(emptyList())
    val continueWatching: StateFlow<List<ContinueWatchingItem>> = _continueWatching.asStateFlow()

    private val _myList = MutableStateFlow<List<SavedListItem>>(emptyList())
    val myList: StateFlow<List<SavedListItem>> = _myList.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        _continueWatching.value = readContinue()
        _myList.value = readMyList()
    }

    fun getSavedPosition(id: String): Long {
        val item = _continueWatching.value.firstOrNull { it.id == id } ?: return 0L
        if (item.durationMs > 0L && item.positionMs > item.durationMs * 0.95f) return 0L
        return item.positionMs.coerceAtLeast(0L)
    }

    fun saveProgress(
        id: String,
        title: String,
        posterUrl: String?,
        data: String,
        pageUrl: String,
        mode: String,
        positionMs: Long,
        durationMs: Long
    ) {
        if (!::appContext.isInitialized) return
        if (positionMs < 3_000L) return

        val finished = durationMs > 0L && positionMs >= durationMs * 0.96f
        val current = _continueWatching.value.filterNot { it.id == id }
        val updated = if (finished) {
            current
        } else {
            listOf(
                ContinueWatchingItem(
                    id = id,
                    title = title,
                    posterUrl = posterUrl,
                    data = data,
                    pageUrl = pageUrl,
                    mode = mode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAt = System.currentTimeMillis()
                )
            ) + current
        }.take(20)

        _continueWatching.value = updated
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_CONTINUE, json.encodeToString(updated)).apply()
    }

    fun removeContinueItem(id: String) {
        if (!::appContext.isInitialized) return
        val updated = _continueWatching.value.filterNot { it.id == id }
        _continueWatching.value = updated
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_CONTINUE, json.encodeToString(updated)).apply()
    }

    fun isInMyList(url: String): Boolean = _myList.value.any { it.url == url }

    fun toggleMyList(url: String, name: String, posterUrl: String?, mode: String) {
        if (!::appContext.isInitialized) return
        val exists = _myList.value.any { it.url == url }
        val updated = if (exists) {
            _myList.value.filterNot { it.url == url }
        } else {
            listOf(
                SavedListItem(
                    url = url,
                    name = name,
                    posterUrl = posterUrl,
                    mode = mode
                )
            ) + _myList.value
        }
        _myList.value = updated
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MY_LIST, json.encodeToString(updated)).apply()
    }

    private fun readContinue(): List<ContinueWatchingItem> {
        val raw = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CONTINUE, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ContinueWatchingItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun readMyList(): List<SavedListItem> {
        val raw = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MY_LIST, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedListItem>>(raw) }.getOrDefault(emptyList())
    }
}
