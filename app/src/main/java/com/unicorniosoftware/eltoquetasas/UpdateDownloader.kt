package com.unicorniosoftware.eltoquetasas

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarga el APK de una actualización desde GitHub y lanza el instalador del
 * sistema. El archivo se guarda en la caché privada de la app y se comparte con
 * el instalador mediante FileProvider.
 */
object UpdateDownloader {

    private const val FILE_NAME = "TasasElToque-update.apk"

    suspend fun download(
        context: Context,
        url: String,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(directory, FILE_NAME)
        if (target.exists()) target.delete()

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "TasasElToque/1.0 (Android)")
        }

        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("HTTP $status al descargar la actualización")
            }

            val total = connection.contentLengthLong
            var downloaded = 0L

            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }

            if (!isApk(target)) {
                target.delete()
                throw IOException("El archivo descargado no es un APK válido")
            }

            target
        } catch (error: Exception) {
            target.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    fun install(context: Context, apk: File) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, apk)

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun isApk(file: File): Boolean {
        if (!file.exists() || file.length() < 1024) return false
        val header = ByteArray(2)
        FileInputStream(file).use { it.read(header) }
        return header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
    }
}
