package com.unicorniosoftware.eltoquetasas

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Cliente de la API oficial de elTOQUE (TRMI).
 *
 * El token pertenece a la cuenta de elTOQUE del propietario de la app y queda
 * incluido dentro del APK. No se usan servidores intermediarios ni scrapers.
 */
object ElToqueApi {

    private const val BASE_URL = "https://tasas.eltoque.com/v1/trmi"

    /**
     * El token se inyecta en tiempo de compilación desde local.properties
     * (eltoque.token) o desde la variable de entorno ELTOQUE_API_TOKEN.
     * Nunca se guarda en el repositorio.
     */
    private val TOKEN: String = BuildConfig.ELTOQUE_API_TOKEN

    private const val USER_AGENT = "TasasElToque/1.0 (Android)"

    class ApiException(message: String, val statusCode: Int = 0) : IOException(message)

    fun fetchCurrent(): JSONObject = request(BASE_URL)

    fun fetchDay(day: String): JSONObject {
        val from = URLEncoder.encode("$day 00:00:01", "UTF-8")
        val to = URLEncoder.encode("$day 23:59:01", "UTF-8")
        return request("$BASE_URL?date_from=$from&date_to=$to")
    }

    private fun request(url: String): JSONObject {
        if (TOKEN.isBlank()) {
            throw ApiException("No hay token de elTOQUE configurado", 401)
        }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $TOKEN")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
        }

        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
                    .take(300)
                throw ApiException("HTTP $status $detail", status)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
