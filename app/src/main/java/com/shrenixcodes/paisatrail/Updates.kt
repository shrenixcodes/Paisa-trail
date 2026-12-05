package com.shrenixcodes.paisatrail

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** The newest GitHub release: its version (no "v"), APK link and notes. */
data class Release(val version: String, val apkUrl: String, val notes: String)

private const val LATEST = "https://api.github.com/repos/shrenixcodes/Paisa-trail/releases/latest"

/** True when [remote] is a later version than [local]: "0.10.0" beats "0.9.1"; a leading v is ignored. */
fun isNewer(remote: String, local: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val a = parts(remote)
    val b = parts(local)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

fun installedVersion(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

private fun open(url: String, timeoutMs: Int) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = timeoutMs
    readTimeout = timeoutMs
    setRequestProperty("User-Agent", "PaisaTrail") // GitHub's API rejects requests without one
}

/**
 * The app's only network use: reading the latest release from GitHub and, when the user taps
 * Update, downloading its APK. No expense data is ever sent.
 */
suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
    val conn = open(LATEST, 10_000).apply { setRequestProperty("Accept", "application/vnd.github+json") }
    try {
        if (conn.responseCode != 200) return@withContext null
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".apk") } ?: return@withContext null
        Release(json.getString("tag_name").removePrefix("v"), apk.getString("browser_download_url"), json.optString("body"))
    } finally {
        conn.disconnect()
    }
}

suspend fun downloadApk(context: Context, url: String): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
    val file = File(dir, "paisa-trail.apk")
    val conn = open(url, 30_000)
    try {
        check(conn.responseCode == 200) { "Download failed (${conn.responseCode})" }
        conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
    } finally {
        conn.disconnect()
    }
    file
}

/**
 * Hands the APK to Android's installer, which asks the user to confirm and only accepts an APK
 * signed with this app's own key. Returns false after sending the user to allow installs first.
 */
fun installApk(context: Context, file: File): Boolean {
    if (!context.packageManager.canRequestPackageInstalls()) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return false
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    return true
}
