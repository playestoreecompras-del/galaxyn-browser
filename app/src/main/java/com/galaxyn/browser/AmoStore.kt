package com.galaxyn.browser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class StoreAddon(
    val guid: String,
    val name: String,
    val summary: String,
    val iconUrl: String,
    val xpiUrl: String,
    val rating: Double,
    val users: Int
)

object AmoStore {
    suspend fun fetchAndroidAddons(query: String = ""): List<StoreAddon> = withContext(Dispatchers.IO) {
        val base = "https://addons.mozilla.org/api/v5/addons/search/?type=extension&app=android&sort=users&page_size=25"
        val urlStr = if (query.isBlank()) {
            base
        } else {
            "$base&q=${URLEncoder.encode(query.trim(), "UTF-8")}"
        }

        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("Accept", "application/json")
        }

        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val results = json.optJSONArray("results") ?: return@withContext emptyList()
            val list = mutableListOf<StoreAddon>()

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val guid = item.optString("guid", "")
                val name = readLocalized(item.opt("name"))
                val summary = readLocalized(item.opt("summary"))
                val iconUrl = item.optString("icon_url", "")
                val ratingObj = item.optJSONObject("ratings")
                val rating = ratingObj?.optDouble("average", 0.0) ?: 0.0
                val users = item.optInt("average_daily_users", 0)
                val currentVersion = item.optJSONObject("current_version")
                val fileObj = currentVersion?.optJSONObject("file")
                val xpiUrl = fileObj?.optString("url", "") ?: ""

                if (name.isNotBlank() && xpiUrl.isNotBlank()) {
                    list.add(
                        StoreAddon(
                            guid = guid,
                            name = name,
                            summary = summary.ifBlank { "Extensión oficial compatible con Galaxyn" },
                            iconUrl = iconUrl,
                            xpiUrl = xpiUrl,
                            rating = rating,
                            users = users
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    private fun readLocalized(raw: Any?): String {
        return when (raw) {
            is String -> raw
            is JSONObject -> {
                raw.optString("es", "")
                    .ifBlank { raw.optString("en-US", "") }
                    .ifBlank {
                        val keys = raw.keys()
                        if (keys.hasNext()) raw.optString(keys.next(), "") else ""
                    }
            }
            else -> ""
        }
    }
}
