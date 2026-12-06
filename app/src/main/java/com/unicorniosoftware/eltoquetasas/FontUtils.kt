package com.unicorniosoftware.eltoquetasas

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat

/**
 * Aplica la fuente de iconos a los TextView que contienen un único carácter
 * del área privada Unicode (los códigos de Font Awesome). Se hace en código
 * porque algunos temas con fontFamily propio sobrescriben la fuente del layout.
 */
object FontUtils {

    private val iconRange = '\ue000'..'\uf8ff'

    fun apply(root: View) {
        when (root) {
            is TextView -> applyTo(root)
            is ViewGroup -> {
                for (index in 0 until root.childCount) {
                    apply(root.getChildAt(index))
                }
            }
        }
    }

    private fun applyTo(view: TextView) {
        val text = view.text?.toString() ?: return
        if (text.length != 1 || text[0] !in iconRange) return
        runCatching {
            view.typeface = ResourcesCompat.getFont(view.context, R.font.fa_solid)
        }
    }
}
