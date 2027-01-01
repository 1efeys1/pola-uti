package com.polauti.app.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object ApkUpdateInstaller {
    private const val MAX_REDIRECTS = 5
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 45_000
    private const val MIN_APK_BYTES = 1_000_000L

    suspend fun downloadApk(
        context: Context,
        update: AvailableUpdate,
        onProgress: (percent: Int) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val safeTag = update.versionTag.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val partFile = File(dir, "pola-uti-$safeTag.apk.part")
            val target = File(dir, "pola-uti-$safeTag.apk")
            if (partFile.exists()) partFile.delete()

            val conn = openConnectionFollowingRedirects(update.apkDownloadUrl)
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    error("Server mengembalikan kode ${conn.responseCode}")
                }
                val totalBytes = conn.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                var lastPct = -1

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }

                val sizeValid = partFile.length() > MIN_APK_BYTES &&
                    (totalBytes <= 0L || downloaded == totalBytes)
                if (!sizeValid || !hasZipMagicHeader(partFile)) {
                    partFile.delete()
                    error("File APK tidak lengkap atau rusak.")
                }

                if (target.exists()) target.delete()
                if (!partFile.renameTo(target)) {
                    partFile.copyTo(target, overwrite = true)
                    partFile.delete()
                }
                onProgress(100)
                target
            } catch (e: Throwable) {
                partFile.delete()
                throw e
            } finally {
                conn.disconnect()
            }
        }
    }

    // Some older Android HttpURLConnection builds fail on cross-host HTTPS redirects.
    private fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = URL(initialUrl)
        repeat(MAX_REDIRECTS + 1) { hop ->
            require(currentUrl.protocol.equals("https", ignoreCase = true)) {
                "Tautan unduhan tidak aman."
            }
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "PolaUti-Android")
            }
            val code = conn.responseCode
            val isRedirect = code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            if (!isRedirect) return conn

            val location = conn.getHeaderField("Location")
            conn.disconnect()
            if (location.isNullOrBlank() || hop == MAX_REDIRECTS) {
                error("Terlalu banyak pengalihan tautan unduhan.")
            }
            currentUrl = URL(currentUrl, location)
        }
        error("Terlalu banyak pengalihan tautan unduhan.")
    }

    private fun hasZipMagicHeader(file: File): Boolean {
        val header = ByteArray(4)
        val read = FileInputStream(file).use { it.read(header) }
        return read == 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun launchInstallPermissionSettings(context: Context): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openReleaseInBrowser(context: Context, url: String): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
