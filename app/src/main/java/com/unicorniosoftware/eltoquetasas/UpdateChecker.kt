package com.unicorniosoftware.eltoquetasas

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val url: String?,
    val notes: String?,
    val pageUrl: String?
)

/**
 * Comprueba si hay una versión más reciente publicada en GitHub.
 *
 * Fuente principal: API de GitHub Releases del repositorio. Así la app conoce
 * la etiqueta (tag) de la última versión y el enlace directo al APK adjunto.
 * Fuente de respaldo: version.json en la rama main, por si la API de GitHub
 * limita las peticiones o no está disponible.
 */
object UpdateChecker {

    private const val OWNER = "kakycu"
    private const val REPO = "TasasElToque"

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

    private const val VERSION_MANIFEST =
        "https://raw.githubusercontent.com/$OWNER/$REPO/main/version.json"

    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        fetchLatestRelease() ?: fetchVersionManifest()
    }

    private fun fetchLatestRelease(): UpdateInfo? = runCatching {
        val json = getJson(LATEST_RELEASE_API) ?: return@runCatching null

        val version = json.optString("tag_name")
            .trim()
            .removePrefix("v")
            .removePrefix("V")
        if (version.isBlank()) return@runCatching null

        val pageUrl = json.optString("html_url").takeIf { it.isNotBlank() }
        val notes = json.optString("body").takeIf { it.isNotBlank() }

        var apkUrl: String? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                        .takeIf { it.isNotBlank() }
                    if (apkUrl != null) break
                }
            }
        }

        UpdateInfo(
            version = version,
            url = apkUrl,
            notes = notes,
            pageUrl = pageUrl
        )
    }.getOrNull()

    private fun fetchVersionManifest(): UpdateInfo? = runCatching {
        val json = getJson(VERSION_MANIFEST) ?: return@runCatching null

        val version = json.optString("version")
            .trim()
            .removePrefix("v")
            .removePrefix("V")
        if (version.isBlank()) return@runCatching null

        UpdateInfo(
            version = version,
            url = json.optString("url").takeIf { it.isNotBlank() },
            notes = json.optString("notes").takeIf { it.isNotBlank() },
            pageUrl = json.optString("page").takeIf { it.isNotBlank() }
        )
    }.getOrNull()

    private fun getJson(url: String): JSONObject? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "TasasElToque/1.0 (Android)")
        }

        return try {
            if (connection.responseCode !in 200..299) {
                null
            } else {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body)
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Compara versiones numéricas del tipo 1.2.3. Cualquier sufijo no numérico
     * se ignora para evitar falsos positivos.
     */
    fun isNewer(remote: String, current: String): Boolean {
        val remoteParts = remote.split('.', '-', '+')
            .map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val currentParts = current.split('.', '-', '+')
            .map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

        val size = maxOf(remoteParts.size, currentParts.size)
        for (index in 0 until size) {
            val remoteValue = remoteParts.getOrElse(index) { 0 }
            val currentValue = currentParts.getOrElse(index) { 0 }
            if (remoteValue != currentValue) return remoteValue > currentValue
        }
        return false
    }
}
