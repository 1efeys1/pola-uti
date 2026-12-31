package com.polauti.app.updater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AvailableUpdate(
    val versionTag: String,
    val apkDownloadUrl: String,
)

object GithubReleaseChecker {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/1efeys1/pola-uti/releases/latest"
    private const val TIMEOUT_MS = 4_000

    // Silently returns null when offline, rate-limited, or no APK release exists.
    suspend fun checkLatestRelease(currentVersion: String): AvailableUpdate? =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "PolaUti-Android")
                }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name").trim()
                    if (tagName.isEmpty() || !VersionComparator.isRemoteNewer(currentVersion, tagName)) {
                        return@withContext null
                    }
                    val assets = json.optJSONArray("assets") ?: return@withContext null
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url")
                        if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                            return@withContext AvailableUpdate(
                                versionTag = tagName,
                                apkDownloadUrl = url,
                            )
                        }
                    }
                    null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
}
