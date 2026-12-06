package com.unicorniosoftware.eltoquetasas

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.StyleRes
import androidx.core.content.ContextCompat
import androidx.core.content.edit

/**
 * Guarda y aplica el tema visual elegido por el usuario.
 */
object ThemeManager {

    const val DARK = "dark"
    const val LIGHT = "light"
    const val BLUE = "blue"

    private const val PREFS = "eltoque_settings"
    private const val KEY_THEME = "theme"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(context: Context): String {
        val stored = prefs(context).getString(KEY_THEME, DARK) ?: DARK
        return when (stored) {
            LIGHT, BLUE -> stored
            else -> DARK
        }
    }

    fun set(context: Context, theme: String) {
        prefs(context).edit { putString(KEY_THEME, theme) }
    }

    @StyleRes
    fun styleFor(theme: String): Int = when (theme) {
        LIGHT -> R.style.Theme_EltoqueTasas_Light
        BLUE -> R.style.Theme_EltoqueTasas_Blue
        else -> R.style.Theme_EltoqueTasas_Dark
    }

    fun apply(activity: Activity) {
        activity.setTheme(styleFor(current(activity)))
    }

    fun isLight(context: Context): Boolean = current(context) == LIGHT

    @ColorInt
    fun color(context: Context, @AttrRes attr: Int): Int {
        val value = TypedValue()
        if (!context.theme.resolveAttribute(attr, value, true)) {
            return Color.WHITE
        }
        return if (value.resourceId != 0) {
            ContextCompat.getColor(context, value.resourceId)
        } else {
            value.data
        }
    }

    fun labelRes(theme: String): Int = when (theme) {
        LIGHT -> R.string.theme_light
        BLUE -> R.string.theme_blue
        else -> R.string.theme_dark
    }
}
