package com.zmx.liquidxposed

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val htmlUrl: String,
    val body: String
)

object UpdateChecker {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/zmxdhx0624/OppoHealthTool/releases/latest"

    fun fetchLatest(): Result<UpdateInfo> = runCatching {
        var lastError: Throwable? = null
        var info: UpdateInfo? = null
        for (attempt in 0 until 2) {
            try {
                info = fetchOnce()
                break
            } catch (t: Throwable) {
                lastError = t
                if (attempt == 0) {
                    try {
                        Thread.sleep(600L)
                    } catch (_: InterruptedException) {
                    }
                }
            }
        }
        info ?: throw (lastError ?: IllegalStateException("update check failed"))
    }

    private fun fetchOnce(): UpdateInfo {
        val connection = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("Cache-Control", "no-cache")
        connection.setRequestProperty("User-Agent", "OppoHealthTool")
        try {
            if (connection.responseCode !in 200..299) {
                error("HTTP ${connection.responseCode}")
            }
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            return UpdateInfo(
                version = json.optString("tag_name").removePrefix("v"),
                htmlUrl = json.optString("html_url"),
                body = json.optString("body")
            )
        } finally {
            connection.disconnect()
        }
    }

    fun isNewer(latest: String, current: String): Boolean {
        val l = latest.trim().split(".").map { it.toIntOrNull() ?: 0 }
        val c = current.trim().split(".").map { it.toIntOrNull() ?: 0 }
        val size = maxOf(l.size, c.size)
        for (i in 0 until size) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv != cv) return lv > cv
        }
        return false
    }
}
