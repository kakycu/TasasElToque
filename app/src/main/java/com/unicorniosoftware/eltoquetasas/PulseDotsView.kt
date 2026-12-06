package com.unicorniosoftware.eltoquetasas

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.sin

/**
 * Tres puntos cian que laten de forma escalonada. Se usa como indicador
 * animado del diálogo de actualización.
 */
class PulseDotsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accent = ThemeManager.color(context, R.attr.accent)
    private var phase = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1_050L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedFraction
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val radius = height * 0.20f
        val gap = width / 4f
        val centerY = height / 2f

        for (index in 0 until 3) {
            val local = (phase + index * 0.18f) % 1f
            val wave = sin(local * PI).toFloat()
            val scale = 0.62f + 0.38f * wave
            val alpha = (110 + 145 * wave).toInt().coerceIn(0, 255)

            paint.color = ColorUtils.setAlphaComponent(accent, alpha)
            canvas.drawCircle(gap * (index + 1), centerY, radius * scale, paint)
        }
    }
}
