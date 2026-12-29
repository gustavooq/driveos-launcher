package com.driveos.launcher.data.updates

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val htmlUrl: String?,
    val isUpdateAvailable: Boolean
)

/**
 * Checks GitHub Releases for newer DriveOS Launcher APKs, downloads the APK into
 * app cache, and launches the standard Android package installer via FileProvider.
 */
object AppUpdateChecker {

    const val REPO_LATEST_RELEASE_API =
        "https://api.github.com/repos/gustavooq/driveos-launcher/releases/latest"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000

    val builtInChangelog: List<Pair<String, List<String>>> = listOf(
        "v1.0.0 — DriveOS Launcher" to listOf(
            "GPS Nativo monocromático (MapLibre) com modo offline, perfis Auto / 20 / 30 / 60 FPS e base híbrida de radares (OSM Brasil + MapaRadar/iGO .txt).",
            "App de Música nativo responsivo para multimídias compactas, barra lateral corrigida e botões de avançar/voltar pasta no player.",
            "Player da Tela Inicial protegido contra falsos-positivos de notificação e fallback automático para o player configurado (nativo por padrão).",
            "OBD-II integrado com configuração individual para ligar/desligar cada tipo de alerta (temperatura, voltagem, alternador, RPM frio e MIL/DTC).",
            "Configurações reorganizadas com abas Painel, Música, OBD-II, GPS, Aparência, Veículo, Temas e Informações."
        )
    )

    suspend fun checkLatestRelease(
        currentVersionName: String,
        endpointUrl: String = REPO_LATEST_RELEASE_API
    ): Result<AppReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DriveOSLauncher/$currentVersionName")
            }
            try {
                when (val code = conn.responseCode) {
                    in 200..299 -> {
                        val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8))
                            .use { it.readText() }
                        parseReleaseJson(body, currentVersionName)
                    }
                    404 -> error("Nenhuma atualização publicada ainda.")
                    else -> error("Não foi possível verificar agora (HTTP $code).")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    internal fun parseReleaseJson(jsonText: String, currentVersionName: String): AppReleaseInfo {
        val root = JSONObject(jsonText)
        val tagName = root.optString("tag_name", "").trim()
        val versionName = normalizeVersion(tagName).ifBlank { currentVersionName }
        val notes = root.optString("body", "").trim()
        val htmlUrl = root.optString("html_url", "").takeIf { it.isNotBlank() }

        var apkUrl: String? = null
        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                    break
                }
            }
        }

        val isNewer = tagName.isNotBlank() && isNewerVersion(versionName, currentVersionName)
        return AppReleaseInfo(
            tagName = tagName.ifBlank { "v$versionName" },
            versionName = versionName,
            releaseNotes = notes,
            apkDownloadUrl = apkUrl,
            htmlUrl = htmlUrl,
            isUpdateAvailable = isNewer
        )
    }

    fun isNewerVersion(remote: String, local: String): Boolean {
        val remoteParts = parseNumericParts(remote)
        val localParts = parseNumericParts(local)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    suspend fun downloadApk(
        context: Context,
        urlString: String,
        versionName: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
            val safeVer = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val finalFile = File(updatesDir, "driveos-$safeVer.apk")
            val tmpFile = File(updatesDir, "driveos-$safeVer.apk.tmp")

            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "DriveOSLauncher")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    error("Falha ao baixar atualização (HTTP ${conn.responseCode}).")
                }
                val totalBytes = conn.contentLengthLong.coerceAtLeast(0L)
                conn.inputStream.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0L) {
                                val pct = ((copied * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct / 100f)
                                }
                            }
                        }
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tmpFile.renameTo(finalFile)) {
                    tmpFile.copyTo(finalFile, overwrite = true)
                    tmpFile.delete()
                }
                onProgress(1f)
                finalFile
            } finally {
                conn.disconnect()
            }
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    private fun parseNumericParts(raw: String): List<Int> {
        val clean = normalizeVersion(raw).substringBefore('-')
        if (clean.isBlank()) return emptyList()
        return clean.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    }
}
