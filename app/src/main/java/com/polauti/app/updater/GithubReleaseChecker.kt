package com.polauti.app.updater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLDecoder
import java.net.UnknownHostException
import javax.net.ssl.SSLException

data class AvailableUpdate(
    val versionTag: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String = GithubReleaseChecker.LATEST_WEB_RELEASE_URL,
)

sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestTag: String,
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val currentVersion: String,
        val update: AvailableUpdate,
    ) : UpdateCheckResult

    data class Error(
        val message: String,
    ) : UpdateCheckResult
}

object GithubReleaseChecker {
    private const val LATEST_API_URL =
        "https://api.github.com/repos/1efeys1/pola-uti/releases/latest"
    const val LATEST_WEB_RELEASE_URL =
        "https://github.com/1efeys1/pola-uti/releases/latest"
    private const val RELEASE_TAG_BASE_URL =
        "https://github.com/1efeys1/pola-uti/releases/tag/"
    private const val RELEASE_DOWNLOAD_BASE_URL =
        "https://github.com/1efeys1/pola-uti/releases/download/"
    private const val SILENT_TIMEOUT_MS = 7_000
    private const val MANUAL_TIMEOUT_MS = 12_000

    suspend fun checkLatestRelease(currentVersion: String): AvailableUpdate? {
        return (checkLatestReleaseDetailed(currentVersion, SILENT_TIMEOUT_MS)
            as? UpdateCheckResult.UpdateAvailable)?.update
    }

    suspend fun checkLatestReleaseDetailed(
        currentVersion: String,
        timeoutMs: Int = MANUAL_TIMEOUT_MS,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val apiOutcome = queryGithubApi(currentVersion, timeoutMs)
            if (apiOutcome != null) return@withContext apiOutcome

            queryWebRedirectFallback(currentVersion, timeoutMs)
        } catch (e: SSLException) {
            UpdateCheckResult.Error(
                "Gagal koneksi aman (SSL). Pastikan tanggal & jam di pengaturan tablet sudah benar.",
            )
        } catch (e: SocketTimeoutException) {
            UpdateCheckResult.Error(
                "Koneksi ke GitHub terlalu lama (timeout). Coba lagi saat sinyal Wi-Fi stabil.",
            )
        } catch (e: UnknownHostException) {
            UpdateCheckResult.Error(
                "Tablet belum tersambung ke internet. Nyalakan Wi-Fi lalu coba lagi.",
            )
        } catch (e: ConnectException) {
            UpdateCheckResult.Error(
                "Tablet belum tersambung ke internet. Nyalakan Wi-Fi lalu coba lagi.",
            )
        } catch (e: Throwable) {
            UpdateCheckResult.Error(
                "Tidak dapat memeriksa versi saat ini (${e.javaClass.simpleName}).",
            )
        }
    }

    private fun queryGithubApi(currentVersion: String, timeoutMs: Int): UpdateCheckResult? {
        val conn = (URL(LATEST_API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "PolaUti-Android")
        }
        return try {
            // Fall through to the unthrottled HTML redirect when GitHub API rate-limits or errors.
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isEmpty()) return null

            if (!VersionComparator.isRemoteNewer(currentVersion, tagName)) {
                return UpdateCheckResult.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = tagName,
                )
            }

            val htmlUrl = json.optString("html_url").trim()
            val releasePageUrl = if (htmlUrl.startsWith("https://")) {
                htmlUrl
            } else {
                "$RELEASE_TAG_BASE_URL$tagName"
            }

            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                        apkUrl = url
                        break
                    }
                }
            }

            UpdateCheckResult.UpdateAvailable(
                currentVersion = currentVersion,
                update = AvailableUpdate(
                    versionTag = tagName,
                    apkDownloadUrl = apkUrl ?: "${RELEASE_DOWNLOAD_BASE_URL}$tagName/PolaUti-$tagName.apk",
                    releasePageUrl = releasePageUrl,
                ),
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun queryWebRedirectFallback(
        currentVersion: String,
        timeoutMs: Int,
    ): UpdateCheckResult {
        val conn = (URL(LATEST_WEB_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "PolaUti-Android")
        }
        return try {
            val code = conn.responseCode
            val isRedirect = code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            if (!isRedirect) {
                return UpdateCheckResult.Error(
                    "Gagal membaca info rilis dari GitHub (kode HTTP $code).",
                )
            }
            val location = conn.getHeaderField("Location")
            val tag = extractTagFromReleaseRedirect(location)
                ?: return UpdateCheckResult.Error(
                    "Gagal membaca info rilis dari GitHub (kode HTTP $code).",
                )

            if (!VersionComparator.isRemoteNewer(currentVersion, tag)) {
                return UpdateCheckResult.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = tag,
                )
            }

            UpdateCheckResult.UpdateAvailable(
                currentVersion = currentVersion,
                update = AvailableUpdate(
                    versionTag = tag,
                    apkDownloadUrl = "${RELEASE_DOWNLOAD_BASE_URL}$tag/PolaUti-$tag.apk",
                    releasePageUrl = "$RELEASE_TAG_BASE_URL$tag",
                ),
            )
        } finally {
            conn.disconnect()
        }
    }

    internal fun extractTagFromReleaseRedirect(locationHeader: String?): String? {
        if (locationHeader.isNullOrBlank()) return null
        val marker = "/releases/tag/"
        val idx = locationHeader.indexOf(marker)
        if (idx == -1) return null
        val raw = locationHeader.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore('/')
            .trim()
        if (raw.isEmpty() || raw.equals("latest", ignoreCase = true)) return null
        return runCatching { URLDecoder.decode(raw, Charsets.UTF_8.name()) }.getOrDefault(raw)
    }
}
