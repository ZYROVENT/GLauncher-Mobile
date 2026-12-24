package com.zyrovent.glauncher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class GitHubRelease(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val apkName: String?,
    val sizeBytes: Long = 0L
)

object GitHubUpdater {
    private const val GITHUB_API_URL = "https://api.github.com/repos/ZYROVENT/GLauncher-Mobile/releases/latest"

    /**
     * Consulta la última release publicada en GitHub.
     */
    suspend fun checkLatestRelease(): GitHubRelease? = withContext(Dispatchers.IO) {
        try {
            val url = URL(GITHUB_API_URL)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12000
                readTimeout = 12000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "GLauncher-Mobile-App")
            }

            if (conn.responseCode != 200) {
                return@withContext null
            }

            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            val tagName = json.optString("tag_name", "").removePrefix("v").trim()
            val name = json.optString("name", "v$tagName")
            val body = json.optString("body", "")
            val htmlUrl = json.optString("html_url", "https://github.com/ZYROVENT/GLauncher-Mobile/releases")

            val assets = json.optJSONArray("assets") ?: JSONArray()
            val preferredAbi = getDevicePreferredAbi()

            var bestApkUrl: String? = null
            var bestApkName: String? = null
            var bestSize: Long = 0L
            var fallbackApkUrl: String? = null
            var fallbackApkName: String? = null
            var fallbackSize: Long = 0L

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                val size = asset.optLong("size", 0L)

                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    if (assetName.contains(preferredAbi, ignoreCase = true)) {
                        bestApkUrl = downloadUrl
                        bestApkName = assetName
                        bestSize = size
                        break
                    }
                    if (assetName.contains("universal", ignoreCase = true)) {
                        fallbackApkUrl = downloadUrl
                        fallbackApkName = assetName
                        fallbackSize = size
                    } else if (fallbackApkUrl == null) {
                        fallbackApkUrl = downloadUrl
                        fallbackApkName = assetName
                        fallbackSize = size
                    }
                }
            }

            val chosenUrl = bestApkUrl ?: fallbackApkUrl
            val chosenName = bestApkName ?: fallbackApkName
            val chosenSize = if (bestApkUrl != null) bestSize else fallbackSize

            GitHubRelease(
                tagName = tagName,
                name = name,
                body = body,
                htmlUrl = htmlUrl,
                apkUrl = chosenUrl,
                apkName = chosenName,
                sizeBytes = chosenSize
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Determina la ABI nativa prioritaria del dispositivo para bajar el APK correcto.
     */
    private fun getDevicePreferredAbi(): String {
        val supported = Build.SUPPORTED_ABIS
        if (supported != null && supported.isNotEmpty()) {
            val primary = supported[0]
            if (primary.contains("arm64", ignoreCase = true)) return "arm64-v8a"
            if (primary.contains("armeabi", ignoreCase = true) || primary.contains("arm", ignoreCase = true)) return "armeabi-v7a"
            if (primary.contains("x86_64", ignoreCase = true)) return "x86_64"
        }
        return "universal"
    }

    /**
     * Descarga el APK con seguimiento de progreso (0..100).
     */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        onProgress: (Int) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        try {
            val url = URL(downloadUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "GLauncher-Mobile-App")
            }

            val totalBytes = conn.contentLength.coerceAtLeast(1)
            val updatesDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "updates").apply { mkdirs() }
            val targetFile = File(updatesDir, fileName)

            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var totalRead = 0L

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        val pct = ((totalRead * 100) / totalBytes).toInt().coerceIn(0, 100)
                        onProgress(pct)
                    }
                    output.flush()
                }
            }

            targetFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Lanza el Intent para instalar el archivo APK descargado mediante FileProvider.
     */
    fun installApk(context: Context, apkFile: File) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        context.startActivity(intent)
    }

    /**
     * Compara semánticamente dos strings de versión (ej: "1.2" vs "1.1").
     * Retorna true si remote > current.
     */
    fun isNewerVersion(remote: String, current: String): Boolean {
        val rClean = remote.removePrefix("v").trim()
        val cClean = current.removePrefix("v").trim()
        if (rClean == cClean) return false

        val rParts = rClean.split(".").mapNotNull { it.toIntOrNull() }
        val cParts = cClean.split(".").mapNotNull { it.toIntOrNull() }

        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rVal = rParts.getOrElse(i) { 0 }
            val cVal = cParts.getOrElse(i) { 0 }
            if (rVal > cVal) return true
            if (rVal < cVal) return false
        }
        return false
    }
}
