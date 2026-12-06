package com.galaxyn.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class BookmarkItem(val url: String, val title: String, val timestamp: Long)
internal data class HistoryItem(val url: String, val title: String, val timestamp: Long)
internal data class DownloadItem(val id: Long, val fileName: String, val url: String, val timestamp: Long)
internal data class SearchEngineOption(val id: String, val name: String, val queryTemplate: String)
internal data class ClearPeriod(val label: String, val millisAgo: Long?)

internal val ClearPeriods = listOf(
    ClearPeriod("Últimos 15 minutos", 15 * 60_000L),
    ClearPeriod("Última hora", 60 * 60_000L),
    ClearPeriod("Últimas 24 horas", 24 * 60 * 60_000L),
    ClearPeriod("Últimos 7 días", 7 * 24 * 60 * 60_000L),
    ClearPeriod("Últimas 4 semanas", 28 * 24 * 60 * 60_000L),
    ClearPeriod("Todos", null)
)

internal val SearchEngines = listOf(
    SearchEngineOption("startpage", "Galaxyn Web (Privado)", "https://www.startpage.com/sp/search?query="),
    SearchEngineOption("mojeek", "Mojeek (Independiente)", "https://www.mojeek.com/search?q="),
    SearchEngineOption("bing", "Bing", "https://www.bing.com/search?q="),
    SearchEngineOption("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    SearchEngineOption("google", "Google", "https://www.google.com/search?q=")
)

internal data class GalaxynSettings(
    val searchEngineId: String = "startpage",
    val bottomBar: Boolean = true,
    val httpsOnly: Boolean = false,
    val trackingProtection: Boolean = true,
    val forceDarkWeb: Boolean = false
)

internal class GalaxynStorage(context: Context) {
    private val prefs = context.getSharedPreferences("galaxyn_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): GalaxynSettings = GalaxynSettings(
        searchEngineId = prefs.getString("search_engine", "startpage") ?: "startpage",
        bottomBar = prefs.getBoolean("bottom_bar", true),
        httpsOnly = prefs.getBoolean("https_only", false),
        trackingProtection = prefs.getBoolean("tracking_prot", true),
        forceDarkWeb = prefs.getBoolean("force_dark_web", false)
    )

    fun saveSettings(s: GalaxynSettings) {
        prefs.edit()
            .putString("search_engine", s.searchEngineId)
            .putBoolean("bottom_bar", s.bottomBar)
            .putBoolean("https_only", s.httpsOnly)
            .putBoolean("tracking_prot", s.trackingProtection)
            .putBoolean("force_dark_web", s.forceDarkWeb)
            .apply()
    }

    fun currentSearchEngine(s: GalaxynSettings): SearchEngineOption =
        SearchEngines.firstOrNull { it.id == s.searchEngineId } ?: SearchEngines.first()

    fun loadBookmarks(): List<BookmarkItem> {
        val arr = JSONArray(prefs.getString("bookmarks", "[]") ?: "[]")
        val out = mutableListOf<BookmarkItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(BookmarkItem(o.optString("url"), o.optString("title"), o.optLong("ts")))
        }
        return out
    }

    fun toggleBookmark(url: String, title: String): List<BookmarkItem> {
        val list = loadBookmarks().toMutableList()
        val idx = list.indexOfFirst { it.url == url }
        if (idx >= 0) list.removeAt(idx)
        else list.add(0, BookmarkItem(url, title.ifBlank { url }, System.currentTimeMillis()))
        saveBookmarks(list)
        return list
    }

    fun removeBookmark(url: String): List<BookmarkItem> {
        val list = loadBookmarks().filterNot { it.url == url }
        saveBookmarks(list)
        return list
    }

    private fun saveBookmarks(list: List<BookmarkItem>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("url", it.url).put("title", it.title).put("ts", it.timestamp)) }
        prefs.edit().putString("bookmarks", arr.toString()).apply()
    }

    fun loadHistory(): List<HistoryItem> {
        val arr = JSONArray(prefs.getString("history", "[]") ?: "[]")
        val out = mutableListOf<HistoryItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(HistoryItem(o.optString("url"), o.optString("title"), o.optLong("ts")))
        }
        return out
    }

    private fun saveHistoryList(list: List<HistoryItem>) {
        val arr = JSONArray()
        list.take(250).forEach { arr.put(JSONObject().put("url", it.url).put("title", it.title).put("ts", it.timestamp)) }
        prefs.edit().putString("history", arr.toString()).apply()
    }

    fun addHistory(url: String, title: String): List<HistoryItem> {
        if (url.isBlank() || url.startsWith("about:")) return loadHistory()
        val cleanTitle = if (url.contains("startpage.com")) "Búsqueda en Galaxyn" else title.ifBlank { url }
        val list = loadHistory().filterNot { it.url == url }.toMutableList()
        list.add(0, HistoryItem(url, cleanTitle, System.currentTimeMillis()))
        saveHistoryList(list)
        return list.take(250)
    }

    fun updateHistoryTitle(url: String, title: String): List<HistoryItem> {
        val list = loadHistory().toMutableList()
        val idx = list.indexOfFirst { it.url == url }
        if (idx >= 0 && title.isNotBlank() && !title.contains("Startpage", ignoreCase = true)) {
            list[idx] = list[idx].copy(title = title)
            saveHistoryList(list)
        }
        return list
    }

    fun removeHistoryItem(url: String, timestamp: Long): List<HistoryItem> {
        val list = loadHistory().filterNot { it.url == url && it.timestamp == timestamp }
        saveHistoryList(list)
        return list
    }

    fun clearHistoryPeriod(millisAgo: Long?): List<HistoryItem> {
        if (millisAgo == null) {
            saveHistoryList(emptyList())
            return emptyList()
        }
        val cutoff = System.currentTimeMillis() - millisAgo
        val remaining = loadHistory().filter { it.timestamp < cutoff }
        saveHistoryList(remaining)
        return remaining
    }

    fun loadDownloads(): List<DownloadItem> {
        val arr = JSONArray(prefs.getString("downloads", "[]") ?: "[]")
        val out = mutableListOf<DownloadItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(DownloadItem(o.optLong("id"), o.optString("name"), o.optString("url"), o.optLong("ts")))
        }
        return out
    }

    fun addDownload(id: Long, fileName: String, url: String): List<DownloadItem> {
        val list = loadDownloads().toMutableList()
        list.add(0, DownloadItem(id, fileName, url, System.currentTimeMillis()))
        saveDownloads(list.take(100))
        return loadDownloads()
    }

    fun clearDownloads(): List<DownloadItem> {
        prefs.edit().putString("downloads", "[]").apply()
        return emptyList()
    }

    private fun saveDownloads(list: List<DownloadItem>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.fileName).put("url", it.url).put("ts", it.timestamp)) }
        prefs.edit().putString("downloads", arr.toString()).apply()
    }
}
// FIN_GALAXYN_DATA
