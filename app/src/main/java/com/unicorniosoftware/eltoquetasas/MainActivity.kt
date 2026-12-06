package com.unicorniosoftware.eltoquetasas

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var scroll: NestedScrollView
    private lateinit var menuBtn: TextView
    private lateinit var infoBtn: TextView
    private lateinit var refreshTop: TextView
    private lateinit var checkTop: TextView
    private lateinit var refreshBtn: View
    private lateinit var doneBtn: View
    private lateinit var closeBtn: TextView
    private lateinit var meta: TextView
    private lateinit var sourceName: TextView
    private lateinit var ratesContainer: LinearLayout
    private lateinit var statusBox: View
    private lateinit var statusText: TextView
    private lateinit var statusIcon: TextView

    private lateinit var repository: RatesRepository
    private var snapshot: RatesSnapshot? = null
    private var loading = false
    private var loadingDialog: Dialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContentView(R.layout.activity_main)
        FontUtils.apply(findViewById(R.id.root))
        bindViews()

        repository = RatesRepository(this)

        applyWindowInsets()
        applySystemBars()
        setupSwipeRefresh()
        setupListeners()

        findViewById<TextView>(R.id.version).text =
            getString(R.string.version_label, BuildConfig.VERSION_NAME)

        // Se pinta de inmediato lo último guardado (o los datos incluidos) para
        // que la pantalla nunca quede vacía mientras responde el servicio.
        showSnapshot(repository.cachedOrBundled())
        loadRates(fromSwipe = false, showLoader = false)
    }

    override fun onDestroy() {
        dismissLoadingDialog()
        super.onDestroy()
    }

    private fun bindViews() {
        swipe = findViewById(R.id.swipe)
        scroll = findViewById(R.id.scroll)
        menuBtn = findViewById(R.id.menuBtn)
        infoBtn = findViewById(R.id.infoBtn)
        refreshTop = findViewById(R.id.refreshTop)
        checkTop = findViewById(R.id.checkTop)
        refreshBtn = findViewById(R.id.refreshBtn)
        doneBtn = findViewById(R.id.doneBtn)
        closeBtn = findViewById(R.id.closeBtn)
        meta = findViewById(R.id.meta)
        sourceName = findViewById(R.id.sourceName)
        ratesContainer = findViewById(R.id.ratesContainer)
        statusBox = findViewById(R.id.statusBox)
        statusText = findViewById(R.id.statusText)
        statusIcon = findViewById(R.id.statusIcon)
    }

    private fun applyWindowInsets() {
        val root = findViewById<FrameLayout>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            scroll.updatePadding(
                top = bars.top + dp(6),
                bottom = bars.bottom + dp(18)
            )
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun applySystemBars() {
        val light = ThemeManager.isLight(this)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }

    private fun setupSwipeRefresh() {
        swipe.setColorSchemeColors(ThemeManager.color(this, R.attr.accent))
        swipe.setProgressBackgroundColorSchemeColor(
            ThemeManager.color(this, R.attr.cardGradientStart)
        )
        swipe.setOnRefreshListener { loadRates(fromSwipe = true) }
    }

    private fun setupListeners() {
        menuBtn.setOnClickListener { showMenu() }
        infoBtn.setOnClickListener {
            showInfoDialog(
                R.string.info_title,
                getString(R.string.info_body),
                getString(R.string.fa_help)
            )
        }
        refreshTop.setOnClickListener { loadRates(fromSwipe = false) }
        refreshBtn.setOnClickListener { loadRates(fromSwipe = false) }
        checkTop.setOnClickListener { moveTaskToBack(true) }
        doneBtn.setOnClickListener { moveTaskToBack(true) }
        closeBtn.setOnClickListener { moveTaskToBack(true) }
    }

    private fun loadRates(fromSwipe: Boolean, showLoader: Boolean = true) {
        if (loading) {
            if (fromSwipe) swipe.isRefreshing = false
            return
        }
        loading = true

        if (showLoader) showLoadingDialog()
        meta.setText(R.string.loading_meta)
        refreshTop.animate().rotationBy(360f).setDuration(600).start()

        lifecycleScope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            val result = repository.refresh()
            loading = false
            swipe.isRefreshing = false

            if (showLoader) {
                val remaining = MIN_LOADING_MS - (SystemClock.elapsedRealtime() - startedAt)
                if (remaining > 0) delay(remaining)
                dismissLoadingDialog()
            }

            result.onSuccess { fresh ->
                showSnapshot(fresh)
            }.onFailure { error ->
                val fallback = repository.cachedOrBundled()
                showSnapshot(fallback)

                val message = when {
                    error is ElToqueClient.ElToqueException && error.statusCode == 401 ->
                        getString(R.string.auth_error)
                    error is java.io.IOException -> getString(R.string.network_error)
                    else -> getString(R.string.offline_rates)
                }
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showDateDialog() {
        val dateInput = EditText(this).apply {
            hint = getString(R.string.date_dialog_hint)
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        val hourInput = EditText(this).apply {
            hint = "Hora (0-23, opcional)"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = dp(20)
            setPadding(padding, dp(8), padding, 0)
            addView(dateInput)
            addView(hourInput)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.date_dialog_title)
            .setView(container)
            .setPositiveButton(R.string.accept) { _, _ ->
                val day = dateInput.text.toString().trim()
                if (day.isBlank()) {
                    Toast.makeText(this, R.string.date_dialog_empty, Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                if (!day.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                    Toast.makeText(this, R.string.date_dialog_invalid, Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val hourText = hourInput.text.toString().trim()
                if (hourText.isBlank()) {
                    loadRatesDay(day)
                } else {
                    val hour = hourText.toIntOrNull()
                    if (hour == null || hour !in 0..23) {
                        Toast.makeText(this, "Hora inválida (0-23).", Toast.LENGTH_LONG).show()
                        return@setPositiveButton
                    }
                    loadRatesHour(day, hour)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun loadRatesHour(day: String, hour: Int) {
        if (loading) return
        loading = true
        showLoadingDialog()
        meta.setText(R.string.loading_meta)

        lifecycleScope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            val result = repository.refreshHour(day, hour)
            loading = false

            val remaining = MIN_LOADING_MS - (SystemClock.elapsedRealtime() - startedAt)
            if (remaining > 0) delay(remaining)
            dismissLoadingDialog()

            result.onSuccess { fresh ->
                showSnapshot(fresh)
            }.onFailure { error ->
                val message = when {
                    error is ElToqueClient.ElToqueException && error.statusCode == 401 ->
                        getString(R.string.auth_error)
                    error is java.io.IOException -> getString(R.string.network_error)
                    else -> getString(R.string.offline_rates)
                }
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun loadRatesDay(day: String) {
        if (loading) return
        loading = true
        showLoadingDialog()
        meta.setText(R.string.loading_meta)

        lifecycleScope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            val result = repository.refreshDay(day)
            loading = false

            val remaining = MIN_LOADING_MS - (SystemClock.elapsedRealtime() - startedAt)
            if (remaining > 0) delay(remaining)
            dismissLoadingDialog()

            result.onSuccess { fresh ->
                showSnapshot(fresh)
            }.onFailure { error ->
                val message = when {
                    error is ElToqueClient.ElToqueException && error.statusCode == 401 ->
                        getString(R.string.auth_error)
                    error is java.io.IOException -> getString(R.string.network_error)
                    else -> getString(R.string.offline_rates)
                }
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showLoadingDialog() {
        if (loadingDialog?.isShowing == true) return

        val view = layoutInflater.inflate(R.layout.dialog_loading, null)
        FontUtils.apply(view)

        val dialog = Dialog(this)
        dialog.setContentView(view)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(0.66f)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()

        val width = (resources.displayMetrics.widthPixels - dp(56))
            .coerceAtMost(dp(340))
            .coerceAtLeast(dp(260))
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)

        view.alpha = 0f
        view.scaleX = 0.9f
        view.scaleY = 0.9f
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(240)
            .setInterpolator(DecelerateInterpolator())
            .start()

        loadingDialog = dialog
    }

    private fun dismissLoadingDialog() {
        val dialog = loadingDialog ?: return
        loadingDialog = null
        if (dialog.isShowing) dialog.dismiss()
    }

    private fun showSnapshot(snapshot: RatesSnapshot) {
        this.snapshot = snapshot

        val entries = snapshot.entries(this)
        ratesContainer.removeAllViews()

        entries.forEachIndexed { index, entry ->
            val item = layoutInflater.inflate(R.layout.item_rate, ratesContainer, false)
            val icon = item.findViewById<ImageView>(R.id.icon)
            val code = item.findViewById<TextView>(R.id.code)
            val label = item.findViewById<TextView>(R.id.label)
            val rate = item.findViewById<TextView>(R.id.rate)
            val delta = item.findViewById<TextView>(R.id.delta)
            val divider = item.findViewById<View>(R.id.divider)

            code.text = entry.code
            label.text = entry.label
            rate.text = RateFormatter.rate(entry.value)
            delta.text = RateFormatter.delta(entry.change)
            delta.setTextColor(deltaColor(entry.change))

            val size = if (entry.isCoin) dp(24) else dp(26)
            icon.layoutParams = icon.layoutParams.apply {
                width = size
                height = if (entry.isCoin) size else dp(18)
            }
            icon.setBackgroundResource(
                if (entry.isCoin) R.drawable.bg_coin else R.drawable.bg_flag
            )
            icon.setImageResource(entry.iconRes)

            divider.visibility = if (index == entries.lastIndex) View.GONE else View.VISIBLE
            ratesContainer.addView(item)
        }

        sourceName.text = when (snapshot.source) {
            RateSource.ONLINE -> getString(R.string.source_name)
            RateSource.CACHE -> getString(R.string.source_cache)
            RateSource.BUNDLED -> getString(R.string.source_bundled)
        }

        val timestamp = RateFormatter.timestamp(snapshot)
        meta.text = if (timestamp.isBlank()) {
            getString(R.string.loading_meta)
        } else {
            getString(R.string.meta_updated, timestamp)
        }

        when {
            entries.isEmpty() -> showStatus(R.string.status_error)
            snapshot.source == RateSource.ONLINE -> hideStatus()
            snapshot.source == RateSource.CACHE -> showStatus(R.string.status_cached)
            else -> showStatus(R.string.status_bundled)
        }
    }

    private fun deltaColor(change: Double?): Int = when {
        change == null || change > -0.005 && change < 0.005 ->
            ThemeManager.color(this, R.attr.flatColor)
        change > 0 -> ThemeManager.color(this, R.attr.upColor)
        else -> ThemeManager.color(this, R.attr.downColor)
    }

    private fun showStatus(@StringRes message: Int) {
        statusBox.visibility = View.VISIBLE
        statusText.setText(message)
        statusIcon.setText(R.string.fa_warning)
    }

    private fun hideStatus() {
        statusBox.visibility = View.GONE
    }

    // ------------------------------------------------------------------ Menú

    private data class MenuEntry(
        @StringRes val label: Int,
        @StringRes val icon: Int,
        val value: String? = null,
        val action: () -> Unit
    )

    private fun showMenu() {
        val dialog = BottomSheetDialog(this)
        val sheet = layoutInflater.inflate(R.layout.dialog_menu, null) as LinearLayout
        val container = sheet.findViewById<LinearLayout>(R.id.menuContainer)
        dialog.setContentView(sheet)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.behavior.skipCollapsed = true

        val themeValue = getString(ThemeManager.labelRes(ThemeManager.current(this)))

        val entries = listOf(
            MenuEntry(R.string.menu_refresh, R.string.fa_refresh) {
                loadRates(fromSwipe = false)
            },
            MenuEntry(R.string.menu_date, R.string.fa_clock) {
                showDateDialog()
            },
            MenuEntry(R.string.menu_update, R.string.fa_download) {
                checkForUpdates()
            },
            MenuEntry(R.string.menu_theme, R.string.fa_palette, themeValue) {
                showThemeDialog()
            },
            MenuEntry(R.string.menu_about, R.string.fa_info) {
                showInfoDialog(
                    R.string.about_title,
                    getString(R.string.about_body, BuildConfig.VERSION_NAME),
                    getString(R.string.fa_info)
                )
            },
            MenuEntry(R.string.menu_help, R.string.fa_help) {
                showInfoDialog(
                    R.string.help_title,
                    getString(R.string.help_body),
                    getString(R.string.fa_help)
                )
            },
            MenuEntry(R.string.menu_close, R.string.fa_power) {
                moveTaskToBack(true)
            },
            MenuEntry(R.string.menu_exit, R.string.fa_exit) {
                confirmExit()
            }
        )

        for (entry in entries) {
            val item = layoutInflater.inflate(R.layout.item_menu, container, false)
            val icon = item.findViewById<TextView>(R.id.menuIcon)
            val label = item.findViewById<TextView>(R.id.menuLabel)
            val value = item.findViewById<TextView>(R.id.menuValue)

            icon.setText(entry.icon)
            label.setText(entry.label)
            if (entry.value.isNullOrBlank()) {
                value.visibility = View.GONE
            } else {
                value.visibility = View.VISIBLE
                value.text = entry.value
            }
            item.setOnClickListener {
                dialog.dismiss()
                it.postDelayed({ entry.action() }, 180L)
            }
            container.addView(item)
        }

        FontUtils.apply(sheet)
        dialog.show()
    }

    // ------------------------------------------------------------------ Temas

    private fun showThemeDialog() {
        val themes = arrayOf(ThemeManager.DARK, ThemeManager.LIGHT, ThemeManager.BLUE)
        val labels = themes.map { getString(ThemeManager.labelRes(it)) }.toTypedArray()
        val selected = themes.indexOf(ThemeManager.current(this)).coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.theme_title)
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                dialog.dismiss()
                applyTheme(themes[which])
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun applyTheme(theme: String) {
        if (ThemeManager.current(this) == theme) return
        ThemeManager.set(this, theme)
        recreate()
    }

    // -------------------------------------------------------------- Diálogos

    private fun showInfoDialog(@StringRes title: Int, body: String, icon: String) {
        val view = layoutInflater.inflate(R.layout.dialog_info, null)
        view.findViewById<TextView>(R.id.infoTitle).setText(title)
        view.findViewById<TextView>(R.id.infoBody).text = body
        view.findViewById<TextView>(R.id.infoIcon).text = icon
        FontUtils.apply(view)

        val dialog = Dialog(this)
        dialog.setContentView(view)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(0.62f)

        view.findViewById<View>(R.id.infoDone).setOnClickListener { dialog.dismiss() }

        dialog.show()

        val width = (resources.displayMetrics.widthPixels - dp(40)).coerceAtLeast(dp(280))
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun confirmExit() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.exit_confirm_title)
            .setMessage(R.string.exit_confirm_message)
            .setPositiveButton(R.string.exit) { _, _ -> finishAffinity() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun checkForUpdates() {
        val progress = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.update_title)
            .setMessage(R.string.update_checking)
            .setCancelable(false)
            .create()
        progress.show()

        lifecycleScope.launch {
            val info = UpdateChecker.check()
            progress.dismiss()

            when {
                info == null -> showSimpleDialog(
                    R.string.update_title,
                    getString(R.string.update_error)
                )

                !UpdateChecker.isNewer(info.version, BuildConfig.VERSION_NAME) -> showSimpleDialog(
                    R.string.update_title,
                    getString(R.string.update_none, BuildConfig.VERSION_NAME)
                )

                info.url.isNullOrBlank() -> {
                    val page = info.pageUrl
                    if (page.isNullOrBlank()) {
                        showSimpleDialog(
                            R.string.update_available_title,
                            updateMessage(info) + "\n\n" + getString(R.string.update_no_url)
                        )
                    } else {
                        MaterialAlertDialogBuilder(this@MainActivity)
                            .setTitle(R.string.update_available_title)
                            .setMessage(updateMessage(info))
                            .setPositiveButton(R.string.update_open_github) { _, _ -> openUrl(page) }
                            .setNegativeButton(R.string.update_later, null)
                            .show()
                    }
                }

                else -> MaterialAlertDialogBuilder(this@MainActivity)
                    .setTitle(R.string.update_available_title)
                    .setMessage(updateMessage(info))
                    .setPositiveButton(R.string.update_download) { _, _ -> startUpdateDownload(info) }
                    .setNegativeButton(R.string.update_later, null)
                    .show()
            }
        }
    }

    private fun updateMessage(info: UpdateInfo): String {
        val notes = info.notes?.trim()?.take(700)
        return buildString {
            append(getString(R.string.update_available_message, info.version))
            if (!notes.isNullOrBlank()) {
                append("\n\n").append(notes)
            }
        }
    }

    private fun startUpdateDownload(info: UpdateInfo) {
        val url = info.url ?: return

        val view = layoutInflater.inflate(R.layout.dialog_download, null)
        val progressBar = view.findViewById<ProgressBar>(R.id.downloadProgress)
        val percent = view.findViewById<TextView>(R.id.downloadPercent)

        view.findViewById<TextView>(R.id.downloadTitle).setText(R.string.update_available_title)
        view.findViewById<TextView>(R.id.downloadMessage).text =
            getString(R.string.update_downloading, info.version)
        FontUtils.apply(view)
        progressBar.isIndeterminate = true
        percent.text = ""

        val dialog = Dialog(this)
        dialog.setContentView(view)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(0.62f)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()

        val width = (resources.displayMetrics.widthPixels - dp(40)).coerceAtLeast(dp(280))
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)

        lifecycleScope.launch {
            try {
                val apk = UpdateDownloader.download(this@MainActivity, url) { value ->
                    view.post {
                        progressBar.isIndeterminate = false
                        progressBar.progress = value
                        percent.text = getString(R.string.update_percent, value)
                    }
                }
                dialog.dismiss()

                try {
                    UpdateDownloader.install(this@MainActivity, apk)
                } catch (_: Exception) {
                    showSimpleDialog(
                        R.string.update_title,
                        getString(R.string.update_install_error)
                    )
                }
            } catch (_: Exception) {
                dialog.dismiss()
                showSimpleDialog(
                    R.string.update_title,
                    getString(R.string.update_download_error)
                )
            }
        }
    }

    private fun showSimpleDialog(@StringRes title: Int, message: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(R.string.understood, null)
            .show()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.update_error, Toast.LENGTH_LONG).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val MIN_LOADING_MS = 900L
    }
}
