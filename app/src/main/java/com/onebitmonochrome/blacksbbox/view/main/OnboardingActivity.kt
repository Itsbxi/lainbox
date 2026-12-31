package com.onebitmonochrome.blacksbbox.view.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.patch.LainUi

/**
 * First-launch welcome flow, Lain theme (same colors/font/cards as the
 * rest of the app), layout following the reference: big icon, title,
 * subtitle, card(s), page dots bottom-left, round next button
 * bottom-right. Page 1 choose theme + palette, page 2 permissions,
 * page 3 all set + community links. Shown once (welcome_done_v1).
 */
class OnboardingActivity : BaseActivity() {

    companion object {
        const val KEY_DONE = "welcome_done_v1"
        const val KEY_TELEGRAM_POPUP = "telegram_popup_shown_v1"
        const val TELEGRAM_CHAT = "https://t.me/lainboxchat"

        fun isDone(context: Context): Boolean = try {
            PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_DONE, false)
        } catch (_: Exception) { true }

        fun start(context: Context) {
            context.startActivity(Intent(context, OnboardingActivity::class.java))
        }
    }

    private val sp get() = PreferenceManager.getDefaultSharedPreferences(this)
    private fun dp(v: Int) = LainUi.dp(this, v)
    private var page = 0
    private lateinit var content: LinearLayout
    private lateinit var dots: LinearLayout
    private lateinit var nextBtn: TextView
    private val statusViews = mutableListOf<Pair<String, TextView>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LainUi.apply(this)
        LainSounds.init(this)

        val root = FrameLayout(this).apply {
            background = LainUi.screenBackground(this@OnboardingActivity)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT)
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(40), dp(22), dp(120))
        }
        scroll.addView(content)
        root.addView(scroll)

        dots = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(56),
                Gravity.BOTTOM or Gravity.START).apply {
                leftMargin = dp(22); bottomMargin = dp(26)
            }
        }
        root.addView(dots)

        nextBtn = TextView(this).apply {
            text = "→"; textSize = 24f; gravity = Gravity.CENTER
            setTextColor(LainUi.ON_LIME)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(LainUi.LIME)
            }
            layoutParams = FrameLayout.LayoutParams(dp(64), dp(64),
                Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = dp(22); bottomMargin = dp(22)
            }
            contentDescription = "Next"
            setOnClickListener {
                LainSounds.play(this@OnboardingActivity, "navigation")
                if (page < 2) { page++; render() } else finishWelcome()
            }
        }
        LainUi.press(nextBtn)
        root.addView(nextBtn)

        setContentView(root)
        render()
    }

    override fun onResume() {
        super.onResume()
        // Permission rows refresh after returning from system settings.
        for ((key, view) in statusViews) {
            val granted = isGranted(key)
            view.text = if (granted) "✓" else "›"
            view.setTextColor(if (granted) LainUi.ACCENT else LainUi.MUTED)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (page > 0) { page--; render() } else super.onBackPressed()
    }

    private fun finishWelcome() {
        sp.edit().putBoolean(KEY_DONE, true).apply()
        LainSounds.play(this, "success")
        MainActivity.start(this)
        finish()
    }

    private fun text(t: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            val f = LainUi.font(this@OnboardingActivity)
            typeface = if (bold && f != null) Typeface.create(f, Typeface.BOLD)
                else f ?: typeface
        }

    private fun header(iconRes: Int, title: String, sub: String) {
        content.addView(ImageView(this).apply {
            setImageResource(iconRes)
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        })
        content.addView(text(title, 30f, LainUi.TEXT, true).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(22) }
        })
        content.addView(text(sub, 15f, LainUi.MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
        })
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(28).toFloat()
            setColor(LainUi.CARD_INNER)
            setStroke(dp(1), LainUi.STROKE)
        }
        setPadding(dp(18), dp(18), dp(18), dp(18))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(22) }
    }

    private fun render() {
        LainUi.apply(this)
        statusViews.clear()
        content.removeAllViews()
        when (page) {
            0 -> pageTheme()
            1 -> pagePermissions()
            else -> pageAllSet()
        }
        nextBtn.text = if (page == 2) "✓" else "→"
        nextBtn.contentDescription = if (page == 2) "Finish" else "Next"
        dots.removeAllViews()
        for (i in 0..2) {
            dots.addView(View(this).apply {
                background = LainUi.round(this@OnboardingActivity,
                    if (i == page) LainUi.ACCENT else LainUi.STROKE, 999)
                layoutParams = LinearLayout.LayoutParams(
                    dp(if (i == page) 26 else 9), dp(9)).apply {
                    rightMargin = dp(7)
                }
            })
        }
        LainUi.enter(content, 0L)
    }

    // ---------- Page 1: theme + palette ----------
    private fun pageTheme() {
        header(R.mipmap.lainbox_ic_launcher, "Welcome",
            "Welcome to LainBox Virtual. Set things up in a minute, " +
                "then start cloning and patching.")

        val curPalette = sp.getString("ui_palette", "orion") ?: "orion"
        val paletteCard = card()
        paletteCard.addView(text("Color scheme", 17f, LainUi.TEXT, true))
        val palettes = listOf(
            Triple("orion", "Lain", Color.rgb(75, 70, 229)),
            Triple("ocean", "Ocean", Color.rgb(14, 116, 144)),
            Triple("forest", "Forest", Color.rgb(33, 96, 54)),
            Triple("sunset", "Sunset", Color.rgb(190, 90, 30)),
            Triple("rose", "Rose", Color.rgb(178, 60, 120)),
            Triple("crimson", "Crimson", Color.rgb(200, 35, 60)),
            Triple("violet", "Violet", Color.rgb(124, 58, 237)),
            Triple("cyber", "Cyber", Color.rgb(0, 119, 182)),
            Triple("amber", "Amber", Color.rgb(180, 83, 9)),
            Triple("mono", "Mono", Color.rgb(46, 49, 66))
        )
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, 0)
        }
        for ((value, label, color) in palettes) {
            val selected = value == curPalette
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(dp(84),
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = dp(12)
                }
                isClickable = true; isFocusable = true
                contentDescription = "$label color scheme"
                setOnClickListener {
                    if (!selected) {
                        LainSounds.play(this@OnboardingActivity, "success")
                        sp.edit().putString("ui_palette", value).apply()
                        recreate()
                    }
                }
            }
            cell.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(18).toFloat()
                    setColor(LainUi.CARD)
                    setStroke(dp(if (selected) 3 else 1),
                        if (selected) LainUi.ACCENT else LainUi.STROKE)
                }
                setPadding(dp(12), dp(10), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(dp(84), dp(104))
                addView(text("Abc", 14f, LainUi.TEXT, true))
                addView(View(this@OnboardingActivity).apply {
                    background = LainUi.round(this@OnboardingActivity, color, 999)
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(9)).apply {
                        topMargin = dp(34)
                    }
                })
                addView(View(this@OnboardingActivity).apply {
                    background = LainUi.round(this@OnboardingActivity,
                        LainUi.STROKE, 999)
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(9)).apply {
                        topMargin = dp(7)
                    }
                })
            })
            cell.addView(text(label, 13f,
                if (selected) LainUi.ACCENT else LainUi.MUTED, selected).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            })
            LainUi.press(cell)
            row.addView(cell)
        }
        paletteCard.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        })
        content.addView(paletteCard)

        val curTheme = sp.getString("ui_theme", "orion_light") ?: "orion_light"
        val themeCard = card()
        themeCard.addView(text("Theme", 17f, LainUi.TEXT, true))
        val themes = listOf(
            "material" to "System",
            "orion_light" to "Light",
            "orion_dark" to "Dark",
            "orion_oled" to "OLED"
        )
        val themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, 0)
        }
        for ((value, label) in themes) {
            val selected = value == curTheme
            val pill = text(if (selected) "✓ $label" else label, 14.5f,
                if (selected) LainUi.ON_LIME else LainUi.TEXT, selected).apply {
                gravity = Gravity.CENTER
                background = LainUi.round(this@OnboardingActivity,
                    if (selected) LainUi.LIME else LainUi.PILL_BG, 999)
                setPadding(dp(6), dp(13), dp(6), dp(13))
                layoutParams = LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = dp(8)
                }
                isClickable = true; isFocusable = true
                setOnClickListener {
                    if (!selected) applyTheme(value)
                }
            }
            LainUi.press(pill)
            themeRow.addView(pill)
        }
        themeCard.addView(themeRow)
        themeCard.addView(text(
            "Dusk and more palettes live in Settings → Look & feel.",
            12.5f, LainUi.MUTED).apply { setPadding(0, dp(14), 0, 0) })
        content.addView(themeCard)
    }

    private fun applyTheme(value: String) {
        LainSounds.play(this, "success")
        sp.edit().putString("ui_theme", value).apply()
        val mode = when (value) {
            "orion_light" -> AppCompatDelegate.MODE_NIGHT_NO
            "orion_dusk", "orion_dark", "orion_oled" ->
                AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        if (isFinishing || isDestroyed) return
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode)
        } else {
            recreate()
        }
    }

    // ---------- Page 2: permissions ----------
    private fun isGranted(key: String): Boolean = try {
        when (key) {
            "notifications" -> Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(this,
                    Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            "install" -> Build.VERSION.SDK_INT < 26 ||
                packageManager.canRequestPackageInstalls()
            "battery" -> (getSystemService(POWER_SERVICE) as PowerManager)
                .isIgnoringBatteryOptimizations(packageName)
            "storage" -> Build.VERSION.SDK_INT < 30 ||
                Environment.isExternalStorageManager()
            else -> false
        }
    } catch (_: Exception) { false }

    private fun pagePermissions() {
        header(R.mipmap.lainbox_ic_launcher, "Permissions",
            "Give LainBox the access it needs, or continue and grant " +
                "them later. You can change everything in system settings.")

        val permCard = card().apply { setPadding(dp(6), dp(6), dp(6), dp(6)) }
        val rows = listOf(
            Triple("notifications", "🔔", "Allow notifications"),
            Triple("install", "📦", "Allow installs from LainBox"),
            Triple("battery", "🔋", "Disable battery optimization"),
            Triple("storage", "🗂", "All-files access (File Manager)")
        )
        rows.forEachIndexed { index, (key, glyph, title) ->
            if (index > 0) permCard.addView(View(this).apply {
                setBackgroundColor(LainUi.STROKE); alpha = 0.45f
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                    leftMargin = dp(62); rightMargin = dp(14)
                }
            })
            val granted = isGranted(key)
            val status = text(if (granted) "✓" else "›", 19f,
                if (granted) LainUi.ACCENT else LainUi.MUTED, granted)
            statusViews.add(key to status)
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(58)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                isClickable = true; isFocusable = true
                setOnClickListener { requestPermission(key) }
            }
            line.addView(text(glyph, 18f, LainUi.TEXT).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            })
            line.addView(text(title, 15.5f, LainUi.TEXT).apply {
                layoutParams = LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = dp(8)
                }
            })
            line.addView(status)
            LainUi.press(line)
            permCard.addView(line)
        }
        content.addView(permCard)
        content.addView(text(
            "Clone apps stay on virtual storage either way — all-files " +
                "access is only for the built-in File Manager.",
            12.5f, LainUi.MUTED).apply { setPadding(dp(4), dp(16), dp(4), 0) })
    }

    private fun requestPermission(key: String) {
        LainSounds.play(this, "navigation")
        try {
            when (key) {
                "notifications" -> if (Build.VERSION.SDK_INT >= 33) {
                    ActivityCompat.requestPermissions(this,
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7001)
                }
                "install" -> if (Build.VERSION.SDK_INT >= 26) {
                    startActivity(Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:$packageName")))
                }
                "battery" -> startActivity(Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")))
                "storage" -> if (Build.VERSION.SDK_INT >= 30) {
                    startActivity(Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")))
                }
            }
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")))
            } catch (_: Exception) { }
        }
    }

    // ---------- Page 3: all set ----------
    private fun pageAllSet() {
        header(R.mipmap.lainbox_ic_launcher, "All set",
            "Join the Telegram channel for the latest updates, and the " +
                "feedback & chat group to talk with us.")
        val linkCard = card()
        val links = listOf(
            Triple("✈", "Join Telegram channel", TELEGRAM_CHAT),
            Triple("💬", "Feedback & chat", TELEGRAM_CHAT),
            Triple("🐙", "Source code on GitHub",
                "https://github.com/Itsbxi/lainbox"),
            Triple("📸", "My Instagram @it3sbxi",
                "https://www.instagram.com/it3sbxi")
        )
        for ((glyph, label, url) in links) {
            val btn = text("$glyph  $label", 15.5f,
                LainUi.contrastOn(LainUi.BLUE), true).apply {
                gravity = Gravity.CENTER
                background = LainUi.round(this@OnboardingActivity,
                    LainUi.BLUE, 999)
                setPadding(dp(16), dp(15), dp(16), dp(15))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(10)
                }
                isClickable = true; isFocusable = true
                setOnClickListener {
                    LainSounds.play(this@OnboardingActivity, "navigation")
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: Exception) {
                        LainSounds.play(this@OnboardingActivity, "error")
                    }
                }
            }
            LainUi.press(btn)
            linkCard.addView(btn)
        }
        content.addView(linkCard)
    }
}
