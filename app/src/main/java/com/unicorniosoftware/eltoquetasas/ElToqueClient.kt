package com.unicorniosoftware.eltoquetasas

import android.util.Log
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Cliente de datos de elTOQUE (TRMI).
 *
 * La credencial pertenece a la cuenta de elTOQUE del propietario de la app y
 * queda incluida dentro del APK. No se usan servidores intermediarios.
 */
object ElToqueClient {

    private const val BASE_URL = "https://tasas.eltoque.com/v1/trmi"

    /**
     * La credencial se inyecta en tiempo de compilación desde local.properties
     * (eltoque.token) o desde la variable de entorno ELTOQUE_TOKEN.
     * Nunca se guarda en el repositorio.
     */
    private val TOKEN: String = BuildConfig.ELTOQUE_TOKEN

    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    class ElToqueException(message: String, val statusCode: Int = 0) : IOException(message)

    fun fetchCurrent(): JSONObject = request(BASE_URL)

    /**
     * Respaldo para redes que bloquean tasas.eltoque.com: descarga la página
     * pública de elTOQUE a través del proxy de Google Translate, igual que hace
     * el proyecto web de referencia.
     */
    fun fetchPublicPage(): String {
        val url = "https://eltoque-com.translate.goog/tasas-de-cambio-cuba?_x_tr_sl=es&_x_tr_tl=en&_x_tr_hl=es"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 25_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Connection", "close")
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty().take(300)
                throw ElToqueException("HTTP $status $detail", status)
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun fetchDay(day: String): JSONObject {
        val from = URLEncoder.encode("$day 00:00:01", "UTF-8")
        val to = URLEncoder.encode("$day 23:59:01", "UTF-8")
        return request("$BASE_URL?date_from=$from&date_to=$to")
    }

    fun fetchHour(day: String, hour: Int): JSONObject {
        val hh = String.format(java.util.Locale.US, "%02d", hour)
        val from = URLEncoder.encode("$day $hh:00:00", "UTF-8")
        val to = URLEncoder.encode("$day $hh:59:59", "UTF-8")
        return request("$BASE_URL?date_from=$from&date_to=$to")
    }

    private fun request(url: String): JSONObject {
        if (TOKEN.isBlank()) {
            throw ElToqueException("No hay credencial de elTOQUE configurada", 401)
        }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $TOKEN")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Connection", "close")
            setRequestProperty("Cache-Control", "no-cache")
        }

        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
                    .take(300)
                throw ElToqueException("HTTP $status $detail", status)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(body)
        } catch (error: Exception) {
            Log.e(TAG, "Error consultando $url: ${error.message}", error)
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private const val TAG = "ElToqueClient"
}
