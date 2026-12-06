package com.galaxyn.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class BookmarkItem(
    val url: String,
    val title: String,
    val timestamp: Long
)

internal data class HistoryItem(
    val url: String,
    val title: String,
    val timestamp: Long
)

internal data class DownloadItem(
    val id: Long,
    val fileName: String,
    val url: String,
    val timestamp: Long
)

internal data class SearchEngineOption(
    val id: String,
    val name: String,
    val queryTemplate: String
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
        val raw = prefs.getString("bookmarks", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val out = mutableListOf<BookmarkItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(BookmarkItem(o.optString("url"), o.optString("title"), o.optLong("ts")))
        }
        return out
    }

    fun toggleBookmark(url: String, title: String): List<BookmarkItem> {
        val list = loadBookmarks().toMutableList()
        val existing = list.indexOfFirst { it.url == url }
        if (existing >= 0) {
            list.removeAt(existing)
        } else {
            list.add(0, BookmarkItem(url, title.ifBlank { url }, System.currentTimeMillis()))
        }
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
        list.forEach { b ->
            arr.put(JSONObject().put("url", b.url).put("title", b.title).put("ts", b.timestamp))
        }
        prefs.edit().putString("bookmarks", arr.toString()).apply()
    }

    fun loadHistory(): List<HistoryItem> {
        val raw = prefs.getString("history", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val out = mutableListOf<HistoryItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(HistoryItem(o.optString("url"), o.optString("title"), o.optLong("ts")))
        }
        return out
    }

    fun addHistory(url: String, title: String): List<HistoryItem> {
        if (url.isBlank() || url.startsWith("about:")) return loadHistory()
        val list = loadHistory().filterNot { it.url == url }.toMutableList()
        list.add(0, HistoryItem(url, title.ifBlank { url }, System.currentTimeMillis()))
        val trimmed = list.take(200)
        val arr = JSONArray()
        trimmed.forEach { h ->
            arr.put(JSONObject().put("url", h.url).put("title", h.title).put("ts", h.timestamp))
        }
        prefs.edit().putString("history", arr.toString()).apply()
        return trimmed
    }

    fun clearHistory(): List<HistoryItem> {
        prefs.edit().putString("history", "[]").apply()
        return emptyList()
    }

    fun loadDownloads(): List<DownloadItem> {
        val raw = prefs.getString("downloads", "[]") ?: "[]"
        val arr = JSONArray(raw)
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
        list.forEach { d ->
            arr.put(JSONObject().put("id", d.id).put("name", d.fileName).put("url", d.url).put("ts", d.timestamp))
        }
        prefs.edit().putString("downloads", arr.toString()).apply()
    }
}
// FIN_GALAXYN_DATA
