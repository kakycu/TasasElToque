package com.unicorniosoftware.eltoquetasas

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Obtiene las tasas de la API de elTOQUE, calcula las variaciones frente al día
 * anterior y guarda una copia local para poder abrir la app sin conexión.
 */
class RatesRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun cachedOrBundled(): RatesSnapshot = cached() ?: bundled()

    fun cached(): RatesSnapshot? = runCatching {
        prefs.getString(KEY_SNAPSHOT, null)
            ?.let { parseSnapshot(JSONObject(it), RateSource.CACHE) }
    }.getOrNull()

    fun bundled(): RatesSnapshot = runCatching {
        val raw = context.assets.open("rates.json").bufferedReader().use { it.readText() }
        parseSnapshot(JSONObject(raw), RateSource.BUNDLED)
    }.getOrElse {
        RatesSnapshot(
            date = "",
            hour = 0,
            minute = 0,
            values = emptyMap(),
            changes = emptyMap(),
            fetchedAt = 0L,
            source = RateSource.BUNDLED
        )
    }

    suspend fun refresh(): Result<RatesSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val current = ElToqueApi.fetchCurrent()
            val values = parseValues(current.optJSONObject("tasas"))
            if (values.isEmpty()) {
                throw ElToqueApi.ApiException("La API no devolvió tasas")
            }

            val date = current.optString("date").ifBlank { today() }
            val changes = fetchChanges(date, values)

            val snapshot = RatesSnapshot(
                date = date,
                hour = current.optInt("hour", 0),
                minute = current.optInt("minutes", 0),
                values = values,
                changes = changes,
                fetchedAt = System.currentTimeMillis(),
                source = RateSource.API
            )
            prefs.edit { putString(KEY_SNAPSHOT, snapshot.toJson().toString()) }
            snapshot
        }
    }

    private fun fetchChanges(date: String, values: Map<String, Double>): Map<String, Double> {
        val previousDate = previousDay(date) ?: return emptyMap()

        val previous = readPreviousCache(previousDate)
            ?: runCatching { ElToqueApi.fetchDay(previousDate) }
                .getOrNull()
                ?.also { writePreviousCache(previousDate, it) }
            ?: return emptyMap()

        val before = parseValues(previous.optJSONObject("tasas"))
        if (before.isEmpty()) return emptyMap()

        val result = linkedMapOf<String, Double>()
        for ((code, value) in values) {
            val oldValue = before[code] ?: continue
            val delta = value - oldValue
            result[code] = if (abs(delta) < 0.005) 0.0 else delta
        }
        return result
    }

    private fun readPreviousCache(day: String): JSONObject? {
        if (prefs.getString(KEY_PREV_DAY, null) != day) return null
        val savedAt = prefs.getLong(KEY_PREV_AT, 0L)
        if (System.currentTimeMillis() - savedAt > PREVIOUS_TTL_MS) return null
        return prefs.getString(KEY_PREV_JSON, null)
            ?.let { runCatching { JSONObject(it) }.getOrNull() }
    }

    private fun writePreviousCache(day: String, json: JSONObject) {
        prefs.edit {
            putString(KEY_PREV_DAY, day)
            putLong(KEY_PREV_AT, System.currentTimeMillis())
            putString(KEY_PREV_JSON, json.toString())
        }
    }

    private fun parseSnapshot(json: JSONObject, source: RateSource): RatesSnapshot {
        return RatesSnapshot(
            date = json.optString("date"),
            hour = json.optInt("hour", 0),
            minute = json.optInt("minutes", 0),
            values = parseValues(json.optJSONObject("tasas")),
            changes = parseChanges(json.optJSONObject("cambios")),
            fetchedAt = json.optLong("fetchedAt", 0L),
            source = source
        )
    }

    companion object {

        private const val PREFS = "eltoque_rates"
        private const val KEY_SNAPSHOT = "snapshot"
        private const val KEY_PREV_DAY = "previous_day"
        private const val KEY_PREV_AT = "previous_at"
        private const val KEY_PREV_JSON = "previous_json"
        private const val PREVIOUS_TTL_MS = 6 * 60 * 60 * 1000L

        /**
         * La API usa la clave ECU para el euro. Se normaliza a EUR para que el
         * catálogo y las variaciones funcionen con un único código.
         */
        fun parseValues(tasas: JSONObject?): LinkedHashMap<String, Double> {
            val values = linkedMapOf<String, Double>()
            if (tasas == null) return values

            val keys = tasas.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = tasas.optDouble(key, Double.NaN)
                if (!value.isFinite() || value <= 0.0) continue
                val code = if (key.equals("ECU", ignoreCase = true)) {
                    "EUR"
                } else {
                    key.uppercase(Locale.US)
                }
                values[code] = value
            }
            return values
        }

        private fun parseChanges(cambios: JSONObject?): Map<String, Double> {
            val changes = linkedMapOf<String, Double>()
            if (cambios == null) return changes

            val keys = cambios.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = cambios.optDouble(key, Double.NaN)
                if (!value.isFinite()) continue
                val code = if (key.equals("ECU", ignoreCase = true)) "EUR" else key.uppercase(Locale.US)
                changes[code] = value
            }
            return changes
        }

        private fun previousDay(date: String): String? {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = runCatching { format.parse(date) }.getOrNull() ?: return null
            val calendar = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.DAY_OF_MONTH, -1)
            }
            return format.format(calendar.time)
        }

        private fun today(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
