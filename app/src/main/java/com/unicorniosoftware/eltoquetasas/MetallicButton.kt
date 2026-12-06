package com.unicorniosoftware.eltoquetasas

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.animation.LinearInterpolator
import androidx.appcompat.widget.AppCompatTextView
import kotlin.math.roundToInt

/**
 * Botón con acabado metálico y una franja de luz que recorre su superficie
 * mientras está activo. Se detiene en cuanto el usuario lo toca.
 */
class MetallicButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatTextView(context, attrs, defStyleAttr) {

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private var shimmerX = -10_000f
    private var shimmerAnimator: ValueAnimator? = null
    private var shimmering = false

    private val corner = dp(17f)
    private val stroke = dp(1.3f)
    private val bandWidth = dp(120f)

    private val bodyColors = intArrayOf(
        0xFFFDFEFF.toInt(),
        0xFFE7EEF6.toInt(),
        0xFFB9C9D9.toInt(),
        0xFF8EA3B8.toInt(),
        0xFFDCE8F3.toInt(),
        0xFFFDFEFF.toInt()
    )
    private val bodyStops = floatArrayOf(0f, 0.20f, 0.45f, 0.58f, 0.78f, 1f)

    init {
        isClickable = true
        isFocusable = true
        includeFontPadding = false
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rect.set(stroke, stroke, w - stroke, h - stroke)
        if (shimmerX < -1000f) shimmerX = -bandWidth
    }

    override fun onDraw(canvas: Canvas) {
        val r = rect
        if (r.width() <= 0f || r.height() <= 0f) {
            super.onDraw(canvas)
            return
        }

        // Halo cian suave alrededor del botón.
        glowPaint.color = 0x3300D4FF
        glowPaint.maskFilter = BlurMaskFilter(dp(14f), BlurMaskFilter.Blur.NORMAL)
        canvas.drawRoundRect(r, corner, corner, glowPaint)
        glowPaint.maskFilter = null

        // Cuerpo metálico.
        bodyPaint.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            bodyColors, bodyStops, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(r, corner, corner, bodyPaint)

        // Reflejo superior.
        innerPaint.style = Paint.Style.STROKE
        innerPaint.strokeWidth = dp(1.2f)
        innerPaint.color = 0xCCFFFFFF.toInt()
        canvas.drawRoundRect(
            RectF(r.left + dp(1f), r.top + dp(1f), r.right - dp(1f), r.bottom - dp(1f)),
            corner, corner, innerPaint
        )

        // Franja de luz que recorre el botón.
        if (shimmering) {
            val save = canvas.save()
            val clip = android.graphics.Path().apply {
                addRoundRect(r, corner, corner, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clip)

            val matrix = Matrix()
            matrix.setRotate(-18f, r.centerX(), r.centerY())
            shinePaint.shader = LinearGradient(
                shimmerX - bandWidth / 2f, r.top,
                shimmerX + bandWidth / 2f, r.bottom,
                intArrayOf(
                    0x00FFFFFF,
                    0x22FFFFFF,
                    0xB3FFFFFF.toInt(),
                    0x22FFFFFF,
                    0x00FFFFFF
                ),
                floatArrayOf(0f, 0.28f, 0.5f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            shinePaint.shader.setLocalMatrix(matrix)
            canvas.drawRoundRect(r, corner, corner, shinePaint)
            canvas.restoreToCount(save)
        }

        // Borde metálico.
        borderPaint.style = Paint.Style.STROKE
        borderPaint.strokeWidth = stroke
        borderPaint.color = 0xE6FFFFFF.toInt()
        canvas.drawRoundRect(r, corner, corner, borderPaint)

        // Sombra interior inferior para dar volumen.
        innerPaint.color = 0x33040A12
        innerPaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(
            RectF(r.left + dp(2f), r.top + dp(2f), r.right - dp(2f), r.bottom - dp(2f)),
            corner - dp(1f), corner - dp(1f), innerPaint
        )

        super.onDraw(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animate().scaleX(0.972f).scaleY(0.972f).setDuration(90L).start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                animate().scaleX(1f).scaleY(1f).setDuration(150L).start()
            }
        }
        return super.onTouchEvent(event)
    }

    fun startShimmer() {
        if (shimmering) return
        shimmering = true
        shimmerX = -bandWidth
        shimmerAnimator = ValueAnimator.ofFloat(-bandWidth, width + bandWidth).apply {
            duration = 1_650L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                shimmerX = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopShimmer() {
        shimmering = false
        shimmerAnimator?.cancel()
        shimmerAnimator = null
        shimmerX = -10_000f
        invalidate()
    }

    override fun onDetachedFromWindow() {
        stopShimmer()
        super.onDetachedFromWindow()
    }

    private fun dp(value: Float): Float =
        (value * resources.displayMetrics.density).roundToInt().toFloat()
}
