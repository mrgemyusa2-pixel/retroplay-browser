package com.retroplay.browser.data

import android.content.Context
import com.retroplay.core.model.SiteEntry
import org.json.JSONArray
import org.json.JSONObject

class BrowserStorage(context: Context) {

    private val prefs = context.getSharedPreferences("retroplay_prefs", Context.MODE_PRIVATE)

    fun getFavorites(): List<SiteEntry> = readList(KEY_FAVORITES)

    fun addFavorite(entry: SiteEntry) {
        val current = getFavorites().filterNot { it.url == entry.url }.toMutableList()
        current.add(0, entry)
        writeList(KEY_FAVORITES, current.take(30))
    }

    fun removeFavorite(url: String) {
        val updated = getFavorites().filterNot { it.url == url }
        writeList(KEY_FAVORITES, updated)
    }

    fun isFavorite(url: String): Boolean = getFavorites().any { it.url == url }

    fun getHistory(): List<SiteEntry> = readList(KEY_HISTORY)

    fun addHistory(entry: SiteEntry) {
        val current = getHistory().filterNot { it.url == entry.url }.toMutableList()
        current.add(0, entry)
        writeList(KEY_HISTORY, current.take(50))
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    fun saveLastSessionUrl(url: String?) {
        prefs.edit().putString(KEY_LAST_URL, url).apply()
    }

    fun getLastSessionUrl(): String? = prefs.getString(KEY_LAST_URL, null)

    var desktopUserAgent: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_UA, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_UA, value).apply()

    private fun readList(key: String): List<SiteEntry> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        SiteEntry(
                            title = obj.optString("title", ""),
                            url = obj.optString("url", ""),
                            timestamp = obj.optLong("timestamp", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeList(key: String, list: List<SiteEntry>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("title", item.title)
                    put("url", item.url)
                    put("timestamp", item.timestamp)
                }
            )
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    companion object {
        private const val KEY_FAVORITES = "favorites_json"
        private const val KEY_HISTORY = "history_json"
        private const val KEY_LAST_URL = "last_session_url"
        private const val KEY_DESKTOP_UA = "desktop_ua"
    }
}
