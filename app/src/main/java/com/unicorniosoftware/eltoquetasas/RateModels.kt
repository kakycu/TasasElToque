package com.unicorniosoftware.eltoquetasas

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Una fila de la tabla de tasas ya lista para pintar.
 */
data class RateEntry(
    val code: String,
    val label: String,
    val value: Double,
    val change: Double?,
    @DrawableRes val iconRes: Int,
    val isCoin: Boolean
)

enum class RateSource { ONLINE, CACHE, BUNDLED }

/**
 * Instantánea de tasas: valores actuales, variaciones y fecha de publicación.
 */
data class RatesSnapshot(
    val date: String,
    val hour: Int,
    val minute: Int,
    val values: Map<String, Double>,
    val changes: Map<String, Double>,
    val fetchedAt: Long,
    val source: RateSource
) {
    fun entries(context: Context): List<RateEntry> = CurrencyCatalog.build(context, this)

    fun toJson(): JSONObject {
        val root = JSONObject()
        root.put("date", date)
        root.put("hour", hour)
        root.put("minutes", minute)
        root.put("fetchedAt", fetchedAt)
        root.put("source", source.name)
        root.put("tasas", JSONObject().apply {
            values.forEach { (code, value) -> put(code, value) }
        })
        root.put("cambios", JSONObject().apply {
            changes.forEach { (code, value) -> put(code, value) }
        })
        return root
    }
}

/**
 * Catálogo con el orden, los textos y los iconos que usa el modal de elTOQUE.
 */
object CurrencyCatalog {

    data class Meta(
        val code: String,
        @StringRes val labelRes: Int,
        @DrawableRes val iconRes: Int,
        val isCoin: Boolean
    )

    private val order = listOf(
        "USD", "EUR", "MLC", "CAD", "MXN", "ZELLE", "CLA",
        "USDT_TRC20", "BTC", "BNB", "TRX"
    )

    private val metas: Map<String, Meta> = mapOf(
        "USD" to Meta("USD", R.string.currency_usd, R.drawable.flag_usd, false),
        "EUR" to Meta("EUR", R.string.currency_eur, R.drawable.flag_eur, false),
        "MLC" to Meta("MLC", R.string.currency_mlc, R.drawable.flag_mlc, false),
        "CAD" to Meta("CAD", R.string.currency_cad, R.drawable.flag_cad, false),
        "MXN" to Meta("MXN", R.string.currency_mxn, R.drawable.flag_mxn, false),
        "ZELLE" to Meta("ZELLE", R.string.currency_zelle, R.drawable.flag_zelle, false),
        "CLA" to Meta("CLA", R.string.currency_cla, R.drawable.flag_cla, false),
        "USDT_TRC20" to Meta("USDT_TRC20", R.string.currency_usdt, R.drawable.coin_usdt, true),
        "BTC" to Meta("BTC", R.string.currency_btc, R.drawable.coin_btc, true),
        "BNB" to Meta("BNB", R.string.currency_bnb, R.drawable.coin_bnb, true),
        "TRX" to Meta("TRX", R.string.currency_trx, R.drawable.coin_trx, true)
    )

    fun build(context: Context, snapshot: RatesSnapshot): List<RateEntry> {
        val result = mutableListOf<RateEntry>()
        val seen = mutableSetOf<String>()

        for (code in order) {
            val value = snapshot.values[code] ?: continue
            val meta = metas[code]
            result += RateEntry(
                code = code,
                label = context.getString(meta?.labelRes ?: R.string.currency_other),
                value = value,
                change = snapshot.changes[code],
                iconRes = meta?.iconRes ?: R.drawable.ic_coin_generic,
                isCoin = meta?.isCoin ?: false
            )
            seen += code
        }

        // Si el servicio incorpora nuevas monedas, se muestran al final sin romper la app.
        snapshot.values.keys
            .filterNot { it in seen }
            .sorted()
            .forEach { code ->
                result += RateEntry(
                    code = code,
                    label = context.getString(R.string.currency_other),
                    value = snapshot.values.getValue(code),
                    change = snapshot.changes[code],
                    iconRes = R.drawable.ic_coin_generic,
                    isCoin = true
                )
            }

        return result
    }
}

/**
 * Formato de números, variaciones y fecha con las convenciones de elTOQUE.
 */
object RateFormatter {

    private val numberFormat: NumberFormat = NumberFormat.getNumberInstance(Locale("es", "ES")).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 2
    }

    private val inputDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val outputDate = SimpleDateFormat("yyyy-MM-dd h:mm a", Locale("es", "ES"))

    fun rate(value: Double): String = "${numberFormat.format(value)} CUP"

    fun number(value: Double): String = numberFormat.format(value)

    fun delta(change: Double?): String = when {
        change == null -> "• 0"
        change > 0.004 -> "▲ +${number(change)}"
        change < -0.004 -> "▼ −${number(-change)}"
        else -> "• 0"
    }

    fun timestamp(snapshot: RatesSnapshot): String {
        if (snapshot.date.isBlank()) return ""
        val parsed = runCatching { inputDate.parse(snapshot.date) }.getOrNull() ?: Date()
        val calendar = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, snapshot.hour)
            set(Calendar.MINUTE, snapshot.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return outputDate.format(calendar.time)
    }
}
