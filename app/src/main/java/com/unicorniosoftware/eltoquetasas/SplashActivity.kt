package com.unicorniosoftware.eltoquetasas

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

class SplashActivity : AppCompatActivity() {

    private lateinit var enterButton: MetallicButton
    private val handler = Handler(Looper.getMainLooper())
    private var entering = false

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContentView(R.layout.activity_splash)
        FontUtils.apply(findViewById(R.id.root))

        val root = findViewById<FrameLayout>(R.id.root)
        val content = findViewById<LinearLayout>(R.id.splashContent)
        val logo = findViewById<ImageView>(R.id.logo)
        val version = findViewById<TextView>(R.id.splashVersion)
        val progress = findViewById<ProgressBar>(R.id.splashProgress)
        val hint = findViewById<TextView>(R.id.enterHint)
        enterButton = findViewById(R.id.enterButton)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }

        version.text = getString(R.string.version_label, BuildConfig.VERSION_NAME)

        content.alpha = 0f
        logo.scaleX = 0.82f
        logo.scaleY = 0.82f
        logo.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(500)
            .start()
        content.animate()
            .alpha(1f)
            .setDuration(600)
            .start()

        enterButton.visibility = View.VISIBLE
        enterButton.alpha = 0f
        enterButton.scaleX = 0.84f
        enterButton.scaleY = 0.84f

        handler.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed

            progress.animate()
                .alpha(0f)
                .setDuration(220)
                .withEndAction { progress.visibility = View.GONE }
                .start()

            enterButton.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(460)
                .setInterpolator(OvershootInterpolator(1.35f))
                .withEndAction { enterButton.startShimmer() }
                .start()

            hint.animate().alpha(1f).setDuration(520).start()
        }, SPLASH_DURATION_MS)

        enterButton.setOnClickListener { enterApp() }
    }

    private fun enterApp() {
        if (entering) return
        entering = true
        enterButton.stopShimmer()
        startActivity(Intent(this, MainActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val SPLASH_DURATION_MS = 3_200L
    }
}
