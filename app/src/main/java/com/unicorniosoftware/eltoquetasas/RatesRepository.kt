package com.unicorniosoftware.eltoquetasas

import android.content.Context
import android.util.Log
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
 * Obtiene las tasas de elTOQUE, calcula las variaciones frente al día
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
            val apiResult = runCatching {
                val current = fetchWithRetry("tasas actuales") { ElToqueClient.fetchCurrent() }
                val values = parseValues(current.optJSONObject("tasas"))
                if (values.isEmpty()) throw ElToqueClient.ElToqueException("elTOQUE no devolvió tasas")
                val date = current.optString("date").ifBlank { today() }
                val changes = fetchChanges(date, values)
                RatesSnapshot(
                    date = date,
                    hour = current.optInt("hour", 0),
                    minute = current.optInt("minutes", 0),
                    values = values,
                    changes = changes,
                    fetchedAt = System.currentTimeMillis(),
                    source = RateSource.ONLINE
                )
            }

            val snapshot = if (apiResult.isSuccess) {
                apiResult.getOrThrow()
            } else {
                // Respaldo para redes que bloquean tasas.eltoque.com: scrapea la
                // página pública a través del proxy de Google Translate (igual que
                // el proyecto web de referencia).
                val html = fetchWithRetry("página pública") { ElToqueClient.fetchPublicPage() }
                val scraped = scrapePublicPage(html)
                    ?: throw (apiResult.exceptionOrNull()
                        ?: ElToqueClient.ElToqueException("No se pudieron obtener tasas"))
                val base = cached() ?: bundled()
                val values = LinkedHashMap(scraped.rates)
                for (code in listOf("USDT_TRC20", "BTC", "BNB", "TRX", "USD", "EUR", "MLC")) {
                    if (!values.containsKey(code)) base.values[code]?.let { values[code] = it }
                }
                val changes = LinkedHashMap(scraped.changes)
                for ((code, value) in base.changes) {
                    if (!changes.containsKey(code)) changes[code] = value
                }
                RatesSnapshot(
                    date = scraped.date.ifBlank { today() },
                    hour = scraped.hour,
                    minute = scraped.minute,
                    values = values,
                    changes = changes,
                    fetchedAt = System.currentTimeMillis(),
                    source = RateSource.ONLINE
                )
            }
            prefs.edit { putString(KEY_SNAPSHOT, snapshot.toJson().toString()) }
            snapshot
        }.onFailure {
            Log.e(TAG, "No se pudieron actualizar las tasas: ${it.message}", it)
        }
    }

    suspend fun refreshDay(day: String): Result<RatesSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val json = fetchWithRetry("tasas del $day") { ElToqueClient.fetchDay(day) }
            val values = parseValues(json.optJSONObject("tasas"))
            if (values.isEmpty()) throw ElToqueClient.ElToqueException("elTOQUE no devolvió tasas")
            val snapshot = RatesSnapshot(
                date = json.optString("date").ifBlank { day },
                hour = json.optInt("hour", 0),
                minute = json.optInt("minutes", 0),
                values = values,
                changes = emptyMap(),
                fetchedAt = System.currentTimeMillis(),
                source = RateSource.ONLINE
            )
            snapshot
        }.onFailure {
            Log.e(TAG, "No se pudieron obtener las tasas del $day: ${it.message}", it)
        }
    }

    suspend fun refreshHour(day: String, hour: Int): Result<RatesSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val json = fetchWithRetry("tasas del $day $hour:00") { ElToqueClient.fetchHour(day, hour) }
            val values = parseValues(json.optJSONObject("tasas"))
            if (values.isEmpty()) throw ElToqueClient.ElToqueException("elTOQUE no devolvió tasas")
            RatesSnapshot(
                date = json.optString("date").ifBlank { day },
                hour = json.optInt("hour", hour),
                minute = json.optInt("minutes", 0),
                values = values,
                changes = emptyMap(),
                fetchedAt = System.currentTimeMillis(),
                source = RateSource.ONLINE
            )
        }.onFailure {
            Log.e(TAG, "No se pudieron obtener las tasas del $day $hour: ${it.message}", it)
        }
    }

    /**
     * Reintenta una consulta de red una sola vez. Los cortes de TLS de algunas
     * redes móviles/WiFi son intermitentes, así que un segundo intento suele
     * bastar sin molestar al usuario.
     */
    private fun <T> fetchWithRetry(label: String, block: () -> T): T {
        var lastError: Throwable? = null
        for (attempt in 1..MAX_ATTEMPTS) {
            try {
                return block()
            } catch (error: Throwable) {
                lastError = error
                Log.w(TAG, "Intento $attempt/$MAX_ATTEMPTS falló ($label): ${error.message}")
                if (attempt < MAX_ATTEMPTS) {
                    runCatching { Thread.sleep(RETRY_DELAY_MS) }
                }
            }
        }
        throw lastError ?: IllegalStateException("Consulta fallida: $label")
    }

    private fun fetchChanges(date: String, values: Map<String, Double>): Map<String, Double> {
        val previousDate = previousDay(date) ?: return emptyMap()

        val previous = readPreviousCache(previousDate)
            ?: runCatching { fetchWithRetry("día anterior") { ElToqueClient.fetchDay(previousDate) } }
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
        private const val MAX_ATTEMPTS = 4
        private const val RETRY_DELAY_MS = 1_500L
        private const val TAG = "RatesRepository"

        /**
         * El servicio usa la clave ECU para el euro. Se normaliza a EUR para que el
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

        data class ScrapedRates(
            val rates: LinkedHashMap<String, Double>,
            val changes: LinkedHashMap<String, Double>,
            val date: String,
            val hour: Int,
            val minute: Int
        )

        /**
         * Parsea la página pública de elTOQUE (servida vía Google Translate) igual
         * que el proxy PHP de referencia. Devuelve null si no se pudo extraer.
         */
        fun scrapePublicPage(html: String): ScrapedRates? {
            val wanted = setOf("USD", "EUR", "MLC", "CAD", "MXN", "ZELLE", "CLA")
            val rates = linkedMapOf<String, Double>()
            val changes = linkedMapOf<String, Double>()
            val rowRegex = Regex("<tr\\b[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            val codeRegex = Regex("1&nbsp;([A-Z]{2,10})", RegexOption.IGNORE_CASE)
            val rateRegex = Regex("font-extrabold text-lg[^>]*>\\s*([0-9][0-9.,]*)\\s*&nbsp;CUP", RegexOption.IGNORE_CASE)
            val changeRegex = Regex("<span data-astro-cid-p2ynkxt5>\\s*([+-]?[0-9][0-9.,]*)\\s*</span>", RegexOption.IGNORE_CASE)

            for (match in rowRegex.findAll(html)) {
                val row = match.groupValues[1]
                val codeMatch = codeRegex.find(row) ?: continue
                val code = codeMatch.groupValues[1].uppercase(Locale.US)
                if (code !in wanted) continue
                val rateMatch = rateRegex.find(row) ?: continue
                val rate = parseNumber(rateMatch.groupValues[1]) ?: continue
                if (rate <= 0.0) continue

                val changeMatch = changeRegex.find(row)
                var change: Double? = null
                if (changeMatch != null) {
                    var c = parseNumber(changeMatch.groupValues[1])
                    if (c != null) {
                        if (changeMatch.groupValues[1].contains("-")) c = -abs(c)
                        change = c
                    }
                }

                // Normaliza ECU -> EUR (igual que el API).
                val normalized = if (code == "ECU") "EUR" else code
                rates[normalized] = rate
                if (change != null) changes[normalized] = change
            }

            if (rates.size < 3) return null

            // Fecha/hora.
            val months = mapOf(
                "enero" to 1, "febrero" to 2, "marzo" to 3, "abril" to 4, "mayo" to 5, "junio" to 6,
                "julio" to 7, "agosto" to 8, "septiembre" to 9, "octubre" to 10, "noviembre" to 11, "diciembre" to 12
            )
            var date = ""
            var hour = 0
            var minute = 0
            val timeRegex = Regex("(\\d{1,2}) de ([a-záéíóú]+) de (\\d{4}) a las (\\d{1,2}):(\\d{2})\\s*([ap])\\.?\\s*m\\.?", RegexOption.IGNORE_CASE)
            val tm = timeRegex.find(html)
            if (tm != null) {
                val day = tm.groupValues[1].toIntOrNull() ?: 0
                val monthName = tm.groupValues[2].lowercase(Locale.US)
                val year = tm.groupValues[3].toIntOrNull() ?: 0
                val month = months[monthName]
                if (month != null && day in 1..31 && year > 2000) {
                    date = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
                    var h = (tm.groupValues[4].toIntOrNull() ?: 0) % 12
                    if (tm.groupValues[6].lowercase(Locale.US) == "p") h += 12
                    hour = h
                    minute = tm.groupValues[5].toIntOrNull() ?: 0
                }
            }
            if (date.isBlank()) date = today()

            return ScrapedRates(rates, changes, date, hour, minute)
        }

        private fun parseNumber(s: String): Double? {
            val cleaned = s.replace(" ", "").replace(",", "")
            return cleaned.toDoubleOrNull()
        }

        private fun today(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
