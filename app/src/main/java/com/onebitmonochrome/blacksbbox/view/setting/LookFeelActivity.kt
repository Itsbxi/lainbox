package com.onebitmonochrome.blacksbbox.view.setting

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import com.onebitmonochrome.blacksbbox.view.ui.MorphingLoaderView

/**
 * Orion Store style "Look & feel" page, matching the reference:
 * header with blob watermark, Language / Theme phone previews /
 * Palette circles / Color & type / Performance pills / Motion &
 * feel rows / App icon / Dock style + size. Pill switches show
 * X (off) and check (on).
 */
class LookFeelActivity : com.onebitmonochrome.blacksbbox.view.base.BaseActivity() {

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, LookFeelActivity::class.java))
        }
    }

    private fun dp(v: Int) = LainUi.dp(this, v)
    private val sp get() = PreferenceManager.getDefaultSharedPreferences(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LainUi.apply(this)
        val current = sp.getString("ui_theme", "orion_light") ?: "orion_light"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(28))
        }

        fun text(t: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                text = t; textSize = size; setTextColor(color)
                val f = LainUi.font(this@LookFeelActivity)
                typeface = if (bold && f != null) Typeface.create(f, Typeface.BOLD)
                    else f ?: typeface
                if (android.os.Build.VERSION.SDK_INT >= 26)
                    fontFeatureSettings = "tnum"
            }
        fun section(t: String) = text(t, 15f, LainUi.ACCENT, true).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20); bottomMargin = dp(10)
            }
        }
        fun groupCard(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(LainUi.CARD_INNER)
                setStroke(dp(1), LainUi.STROKE)
            }
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        fun divider(): View = View(this).apply {
            setBackgroundColor(LainUi.STROKE)
            alpha = 0.45f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                leftMargin = dp(74); rightMargin = dp(14)
            }
        }
        fun row(glyph: String, title: String, sub: String): LinearLayout {
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(56)
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            line.addView(TextView(this).apply {
                text = glyph; textSize = 17f; gravity = Gravity.CENTER
                setTextColor(LainUi.ON_LIME)
                background = com.onebitmonochrome.blacksbbox.view.ui.SquircleDrawable(
                    LainUi.LIME, 4, false
                )
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            })
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), 0, dp(8), 0)
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(text(title, 16f, LainUi.TEXT, true))
            texts.addView(text(sub, 12.5f, LainUi.MUTED))
            line.addView(texts)
            return line
        }
        fun chevron(endText: String? = null): TextView =
            text(if (endText != null) "$endText  ›" else "›", 17f,
                if (endText != null) LainUi.ACCENT else LainUi.MUTED)
        fun pillSwitch(key: String, def: Boolean,
                       onChange: ((Boolean) -> Unit)? = null): SwitchMaterial =
            SwitchMaterial(this).apply {
                isChecked = sp.getBoolean(key, def)
                LainUi.styleOption(this)
                setOnCheckedChangeListener { _, checked ->
                    sp.edit().putBoolean(key, checked).apply()
                    if (sp.getBoolean("haptic_feedback", true))
                        performHapticFeedback(
                            android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    animate().scaleX(1.1f).scaleY(1.1f).setDuration(110L)
                        .withEndAction {
                            animate().scaleX(1f).scaleY(1f).setDuration(220L)
                                .setInterpolator(LainUi.spring).start()
                        }.start()
                    onChange?.invoke(checked)
                }
            }

        // ---- Language ----
        root.addView(section("Language & Type").apply {
            (layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = dp(4)
        })
        val langCard = groupCard()
        val langNames = linkedMapOf(
            "" to "System default", "en" to "English",
            "ar" to "العربية", "fr" to "Français")
        val curLang = sp.getString("app_language", "") ?: ""
        val langRow = row("文A", "Language", langNames[curLang] ?: "System default")
        langRow.addView(chevron())
        langRow.isClickable = true
        langRow.isFocusable = true
        LainUi.press(langRow)
        langRow.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "tap")
            val keys = langNames.keys.toList()
            val dlg = AlertDialog.Builder(this).setTitle("Language")
                .setItems(langNames.values.toTypedArray()) { _, which ->
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "success")
                    val tag = keys[which]
                    sp.edit().putString("app_language", tag).apply()
                    try {
                        AppCompatDelegate.setApplicationLocales(
                            if (tag.isEmpty())
                                androidx.core.os.LocaleListCompat.getEmptyLocaleList()
                            else androidx.core.os.LocaleListCompat
                                .forLanguageTags(tag))
                    } catch (_: Exception) { recreate() }
                }.show()
            com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg)
        }
        langCard.addView(langRow)
        langCard.addView(divider())
        val fontPct = sp.getInt("font_size_pct", 100)
        val fontRow = row("Tt", "Font size",
            if (fontPct == 100) "Default" else "Scaled")
        fontRow.addView(chevron("$fontPct%"))
        fontRow.isClickable = true
        fontRow.isFocusable = true
        LainUi.press(fontRow)
        fontRow.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "tap")
            val options = intArrayOf(85, 100, 115, 130)
            val dlg = AlertDialog.Builder(this).setTitle("Font size")
                .setItems(options.map { "$it%" }.toTypedArray()) { _, which ->
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "success")
                    sp.edit().putInt("font_size_pct", options[which]).apply()
                    recreate()
                }.show()
            com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg)
        }
        langCard.addView(fontRow)
        root.addView(langCard)
        LainUi.enter(langCard, 80L)

        // ---- Theme phone previews ----
        root.addView(section("Theme"))
        val themeCard = groupCard().apply {
            setPadding(dp(12), dp(16), dp(12), dp(12))
        }
        val themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val themes = listOf(
            Triple("material", "System", Color.rgb(24, 22, 44)),
            Triple("orion_light", "Light", Color.rgb(250, 248, 255)),
            Triple("orion_dusk", "Dusk", Color.rgb(52, 40, 92)),
            Triple("orion_dark", "Dark", Color.rgb(24, 22, 48)),
            Triple("orion_oled", "OLED", Color.BLACK))
        themes.forEach { (value, label, phoneBg) ->
            val selected = value == current
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                minimumHeight = dp(48)
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                isClickable = true
                isFocusable = true
                setOnClickListener { if (!selected) applyTheme(value) }
            }
            val phone = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(phoneBg)
                    setStroke(dp(if (selected) 3 else 1),
                        if (selected) LainUi.LIME else LainUi.STROKE)
                }
                setPadding(dp(7), dp(10), dp(7), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(88))
            }
            val tiles = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            tiles.addView(View(this).apply {
                background = LainUi.round(this@LookFeelActivity, LainUi.BLUE, 6)
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
            })
            tiles.addView(View(this).apply {
                background = LainUi.round(this@LookFeelActivity, LainUi.LIME, 6)
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                    leftMargin = dp(4)
                }
            })
            phone.addView(tiles)
            repeat(2) {
                phone.addView(View(this).apply {
                    background = LainUi.round(this@LookFeelActivity,
                        Color.argb(140, 150, 148, 175), 4)
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(5))
                        .apply { topMargin = dp(7) }
                })
            }
            phone.addView(View(this).apply {
                background = LainUi.round(this@LookFeelActivity,
                    Color.rgb(201, 197, 250), 8)
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(12))
                    .apply { topMargin = dp(10) }
            })
            cell.addView(phone)
            cell.addView(text(
                if (selected) "$label ✓" else label, 12.5f,
                if (selected) LainUi.ACCENT else LainUi.MUTED, selected).apply {
                setPadding(0, dp(8), 0, 0)
            })
            LainUi.press(cell)
            themeRow.addView(cell)
        }
        themeCard.addView(themeRow)
        root.addView(themeCard)
        LainUi.enter(themeCard, 140L)

        // ---- Palette ----
        val curPalette = sp.getString("ui_palette", "orion") ?: "orion"
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(20); bottomMargin = dp(10)
            }
            addView(text("Palette", 15f, LainUi.ACCENT, true).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
            })
            addView(text(LainUi.paletteLabel(curPalette), 11.5f, LainUi.ON_LIME, true).apply {
                background = LainUi.round(this@LookFeelActivity, LainUi.LIME, 999)
                setPadding(dp(10), dp(4), dp(10), dp(4))
            })
        })
        val paletteCard = groupCard().apply {
            setPadding(dp(10), dp(16), dp(10), dp(14))
        }
        val palettes = listOf(
            Triple("orion", "Orion",
                intArrayOf(Color.rgb(75, 70, 229), Color.rgb(226, 223, 255),
                    Color.rgb(183, 243, 77), Color.rgb(226, 223, 255))),
            Triple("ocean", "Ocean",
                intArrayOf(Color.rgb(14, 116, 144), Color.rgb(207, 239, 248),
                    Color.rgb(122, 228, 245), Color.rgb(207, 239, 248))),
            Triple("forest", "Forest",
                intArrayOf(Color.rgb(33, 96, 54), Color.rgb(215, 241, 223),
                    Color.rgb(118, 232, 152), Color.rgb(215, 241, 223))),
            Triple("sunset", "Sunset",
                intArrayOf(Color.rgb(190, 90, 30), Color.rgb(251, 228, 205),
                    Color.rgb(255, 204, 102), Color.rgb(251, 228, 205))),
            Triple("rose", "Rose",
                intArrayOf(Color.rgb(178, 60, 120), Color.rgb(245, 216, 246),
                    Color.rgb(255, 168, 214), Color.rgb(245, 216, 246))),
            Triple("crimson", "Crimson",
                intArrayOf(Color.rgb(200, 35, 60), Color.rgb(255, 217, 223),
                    Color.rgb(255, 148, 114), Color.rgb(255, 217, 223))),
            Triple("violet", "Violet",
                intArrayOf(Color.rgb(124, 58, 237), Color.rgb(237, 229, 255),
                    Color.rgb(226, 168, 255), Color.rgb(237, 229, 255))),
            Triple("cyber", "Cyber",
                intArrayOf(Color.rgb(0, 119, 182), Color.rgb(211, 244, 255),
                    Color.rgb(77, 255, 184), Color.rgb(211, 244, 255))),
            Triple("amber", "Amber",
                intArrayOf(Color.rgb(180, 83, 9), Color.rgb(254, 240, 199),
                    Color.rgb(253, 224, 71), Color.rgb(254, 240, 199))),
            Triple("mono", "Mono",
                intArrayOf(Color.rgb(46, 49, 66), Color.rgb(228, 230, 238),
                    Color.rgb(222, 228, 242), Color.rgb(228, 230, 238)))
        )
        palettes.chunked(5).forEachIndexed { rowIdx, chunk ->
            val paletteRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                if (rowIdx > 0) {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(12) }
                }
            }
            chunk.forEach { (value, label, cols) ->
                val selected = value == curPalette
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    minimumHeight = dp(48)
                    layoutParams = LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    isClickable = true
                    isFocusable = true
                    contentDescription = "$label color palette"
                    setOnClickListener {
                        if (!selected) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds
                                .play(this@LookFeelActivity, "success")
                            sp.edit().putString("ui_palette", value).apply()
                            recreate()
                        }
                    }
                }
                cell.addView(View(this).apply {
                    background = PaletteDrawable(cols, selected)
                    layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
                })
                cell.addView(text(label, 12f,
                    if (selected) LainUi.ACCENT else LainUi.MUTED, selected).apply {
                    setPadding(0, dp(7), 0, 0)
                    maxLines = 1
                })
                LainUi.press(cell)
                paletteRow.addView(cell)
            }
            paletteCard.addView(paletteRow)
        }
        root.addView(paletteCard)
        LainUi.enter(paletteCard, 200L)

        // ---- Color & type ----
        root.addView(section("Color & type"))
        val colorCard = groupCard()
        val materialRow = row("✦", "Material You",
            "Dynamic wallpaper colors (Android 12+)")
        materialRow.addView(SwitchMaterial(this).apply {
            isChecked = current == "material"
            LainUi.styleOption(this)
            setOnCheckedChangeListener { _, checked ->
                applyTheme(if (checked) "material" else "orion_light")
            }
        })
        colorCard.addView(materialRow)
        colorCard.addView(divider())
        val fontRow2 = row("A", "Font", "Space Grotesk & JetBrains Mono")
        fontRow2.addView(text("Aa  ›", 17f, LainUi.MUTED))
        colorCard.addView(fontRow2)
        root.addView(colorCard)
        LainUi.enter(colorCard, 260L)

        // ---- Performance ----
        root.addView(section("Performance"))
        root.addView(text(
            "Auto picks Balanced for this phone. Lite stops decorative " +
                "motion, Boost keeps more images ready.",
            13f, LainUi.MUTED).apply {
            setPadding(0, 0, 0, dp(10))
        })
        val perfRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val curPerf = sp.getString("perf_mode", "auto") ?: "auto"
        listOf("auto" to "Auto", "lite" to "Lite",
            "balanced" to "Balanced", "boost" to "Boost").forEachIndexed { i, (v, label) ->
            val selected = v == curPerf
            perfRow.addView(TextView(this).apply {
                text = label; textSize = 14.5f; gravity = Gravity.CENTER
                setTextColor(if (selected) LainUi.ON_LIME else LainUi.TEXT)
                typeface = LainUi.font(this@LookFeelActivity)?.let {
                    if (selected) Typeface.create(it, Typeface.BOLD) else it
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(999).toFloat()
                    setColor(if (selected) LainUi.LIME else LainUi.CARD_INNER)
                    setStroke(dp(1), if (selected) LainUi.BLUE else LainUi.STROKE)
                }
                minimumHeight = dp(48)
                setPadding(dp(4), dp(12), dp(4), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i > 0) leftMargin = dp(8)
                }
                isClickable = true
                isFocusable = true
                LainUi.press(this)
                setOnClickListener {
                    com.onebitmonochrome.blacksbbox.util.LainSounds
                        .play(this@LookFeelActivity, "success")
                    sp.edit().putString("perf_mode", v)
                        .putBoolean("disable_animations", v == "lite")
                        .putBoolean("smooth_motion", v != "lite")
                        .apply()
                    recreate()
                }
            })
        }
        root.addView(perfRow)
        LainUi.enter(perfRow, 320L)

        // ---- Motion & feel ----
        root.addView(section("Motion & feel"))
        val motionCard = groupCard()
        fun motionRow(glyph: String, title: String, sub: String,
                      key: String, def: Boolean,
                      onChange: ((Boolean) -> Unit)? = null) {
            val r = row(glyph, title, sub)
            r.addView(pillSwitch(key, def, onChange))
            motionCard.addView(r)
            motionCard.addView(divider())
        }
        motionRow("⌁", "Haptic feedback",
            "Tactile taps on buttons and toggles", "haptic_feedback", true)
        val soundRow = row("♫", "Sound effects",
            "${sp.getInt("sound_volume", 75)}% volume · customize per action")
        soundRow.addView(chevron())
        soundRow.isClickable = true
        soundRow.isFocusable = true
        LainUi.press(soundRow)
        soundRow.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds
                .play(this, "navigation")
            SoundEffectsActivity.start(this)
        }
        motionCard.addView(soundRow)
        val soundSlider = Slider(this).apply {
            valueFrom = 0f; valueTo = 100f; stepSize = 5f
            value = sp.getInt("sound_volume", 75).toFloat()
            trackHeight = dp(10); thumbRadius = dp(12)
            trackActiveTintList =
                android.content.res.ColorStateList.valueOf(LainUi.BLUE)
            trackInactiveTintList =
                android.content.res.ColorStateList.valueOf(LainUi.CARD)
            thumbTintList =
                android.content.res.ColorStateList.valueOf(LainUi.LIME)
            thumbStrokeColor = android.content.res.ColorStateList.valueOf(LainUi.BLUE)
            thumbStrokeWidth = dp(2).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(74); rightMargin = dp(20)
            }
            addOnChangeListener { _, v, fromUser ->
                sp.edit().putInt("sound_volume", v.toInt()).apply()
                if (fromUser) com.onebitmonochrome.blacksbbox.util
                    .LainSounds.play(this@LookFeelActivity,
                        "volume_adjust")
            }
        }
        motionCard.addView(soundSlider)
        motionCard.addView(divider())
        motionRow("◠", "Smooth motion",
            "Prefer high refresh rate scrolling", "smooth_motion", true)
        motionRow("⊘", "Disable animations",
            "Every transition snaps instantly", "disable_animations", false)
        motionRow("⠿", "Glass dock",
            "Slightly translucent floating navigation", "glass_dock", true)
        motionRow("⤢", "Full screen",
            "Hide the status bar while LainBox is open. " +
                "Swipe down from the top to peek it",
            "full_screen", false) { recreate() }
        val compactRow = row("⇕", "Compact mode",
            "Smaller rows with denser spacing")
        compactRow.addView(pillSwitch("compact_mode", false))
        motionCard.addView(compactRow)
        root.addView(motionCard)
        LainUi.enter(motionCard, 380L)

        // ---- App icon ----
        root.addView(section("App icon"))
        val iconScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val iconRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val curIcon = when (sp.getString("app_icon", "girl")) {
            "orion", null -> "girl"
            else -> sp.getString("app_icon", "girl")
        }
        listOf<Array<Any>>(
            arrayOf<Any>("girl", "Lain Girl",
                com.onebitmonochrome.blacksbbox.R.mipmap.lainbox_ic_launcher,
                "IconGirlAlias"),
            arrayOf<Any>("classic", "Classic Lain",
                com.onebitmonochrome.blacksbbox.R.mipmap.ic_launcher,
                "IconClassicAlias"),
            arrayOf<Any>("midnight", "Midnight",
                com.onebitmonochrome.blacksbbox.R.mipmap.lainbox_ic_midnight,
                "IconMidnightAlias"),
            arrayOf<Any>("sunset", "Sunset",
                com.onebitmonochrome.blacksbbox.R.mipmap.lainbox_ic_sunset,
                "IconSunsetAlias"),
            arrayOf<Any>("mint", "Mint",
                com.onebitmonochrome.blacksbbox.R.mipmap.lainbox_ic_mint,
                "IconMintAlias"),
            arrayOf<Any>("box", "Box Girl",
                com.onebitmonochrome.blacksbbox.R.mipmap.lainbox_ic_box,
                "IconBoxAlias"),
            arrayOf<Any>("purple", "Purple Head",
                com.onebitmonochrome.blacksbbox.R.mipmap.lainbox_ic_purple,
                "IconPurpleAlias")
        ).forEachIndexed { i, spec ->
            val v = spec[0] as String
            val label = spec[1] as String
            val iconRes = spec[2] as Int
            val selected = v == curIcon
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(24).toFloat()
                    setColor(if (selected) LainUi.BLUE else LainUi.CARD_INNER)
                    setStroke(dp(1), if (selected) LainUi.LIME else LainUi.STROKE)
                }
                setPadding(dp(20), dp(18), dp(20), dp(16))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (i > 0) leftMargin = dp(10)
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (!selected) {
                        switchAppIcon(v)
                        sp.edit().putString("app_icon", v).apply()
                        com.onebitmonochrome.blacksbbox.util.LainSounds
                            .play(this@LookFeelActivity, "success")
                        recreate()
                    }
                }
            }
            card.addView(android.widget.ImageView(this).apply {
                setImageResource(iconRes)
                layoutParams = LinearLayout.LayoutParams(dp(60), dp(60))
            })
            card.addView(text(label, 15f,
                if (selected) Color.WHITE else LainUi.TEXT, selected).apply {
                setPadding(0, dp(10), 0, 0)
            })
            card.addView(text(if (selected) "In use" else "Tap to use",
                12f, if (selected) LainUi.LIME else LainUi.MUTED))
            LainUi.press(card)
            iconRow.addView(card)
        }
        iconScroll.addView(iconRow)
        root.addView(iconScroll)
        LainUi.enter(iconScroll, 440L)

        // ---- Dock style + size ----
        root.addView(section("Dock style"))
        val dockScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val dockRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val curDock = sp.getString("dock_style", "pill") ?: "pill"
        listOf("pill" to "Pill", "classic" to "Classic",
            "icons" to "Icons").forEachIndexed { i, (v, label) ->
            val selected = v == curDock
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(24).toFloat()
                    setColor(if (selected) LainUi.LIME else LainUi.CARD_INNER)
                    setStroke(dp(1), if (selected) LainUi.BLUE else LainUi.STROKE)
                }
                setPadding(dp(26), dp(18), dp(26), dp(16))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (i > 0) leftMargin = dp(10)
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    com.onebitmonochrome.blacksbbox.util.LainSounds
                        .play(this@LookFeelActivity, "success")
                    sp.edit().putString("dock_style", v).apply()
                    recreate()
                }
            }
            val fg = if (selected) LainUi.ON_LIME else LainUi.TEXT
            val fgSub = if (selected) LainUi.ON_LIME else LainUi.MUTED
            card.addView(text("▦  ▭  ▭  ⟨⟩", 14.5f, fgSub))
            card.addView(text(label, 15.5f, fg, selected).apply {
                setPadding(0, dp(14), 0, 0)
            })
            card.addView(text(if (selected) "In use" else "Tap to use",
                12f, fgSub))
            LainUi.press(card)
            dockRow.addView(card)
        }
        dockScroll.addView(dockRow)
        root.addView(dockScroll)

        root.addView(section("Dock size"))
        val dockCard = groupCard().apply {
            setPadding(dp(18), dp(16), dp(18), dp(14))
        }
        val dockPct = text("", 14f, LainUi.TEXT, true).apply {
            gravity = Gravity.CENTER
        }
        val dockSlider = Slider(this).apply {
            valueFrom = 60f; valueTo = 110f; stepSize = 5f
            value = sp.getInt("dock_size_pct", 85).toFloat()
            trackHeight = dp(12); thumbRadius = dp(14)
            trackActiveTintList =
                android.content.res.ColorStateList.valueOf(LainUi.BLUE)
            trackInactiveTintList =
                android.content.res.ColorStateList.valueOf(LainUi.CARD)
            thumbTintList =
                android.content.res.ColorStateList.valueOf(LainUi.LIME)
            thumbStrokeColor = android.content.res.ColorStateList.valueOf(LainUi.BLUE)
            thumbStrokeWidth = dp(2).toFloat()
            addOnChangeListener { _, v, fromUser ->
                dockPct.text = "${v.toInt()}%"
                sp.edit().putInt("dock_size_pct", v.toInt()).apply()
                if (fromUser) com.onebitmonochrome.blacksbbox.util.LainSounds
                    .play(this@LookFeelActivity, "volume_adjust")
            }
        }
        dockPct.text = "${dockSlider.value.toInt()}%"
        dockCard.addView(dockSlider)
        val dockLabels = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        dockLabels.addView(text("Compact", 13f, LainUi.MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        dockLabels.addView(dockPct)
        dockLabels.addView(text("Large", 13f, LainUi.MUTED).apply {
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        dockCard.addView(dockLabels)
        root.addView(dockCard)
        LainUi.enter(dockCard, 500L)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        }
        setContentView(
            com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.wrapProgrammaticScreen(
                activity = this,
                title = "Look & feel",
                badgeText = "ORION STUDIO",
                heroTitle = "Look & feel",
                heroSubtitle = "Theme, palette, icons & retro audio",
                content = scroll,
                "♫" to { SoundEffectsActivity.start(this) }
            )
        )
    }

    /** Enable exactly one launcher alias; launcher icon changes
     *  without killing the app. */
    private fun switchAppIcon(value: String) {
        val aliases = mapOf(
            "girl" to "IconGirlAlias",
            "classic" to "IconClassicAlias",
            "midnight" to "IconMidnightAlias",
            "sunset" to "IconSunsetAlias",
            "mint" to "IconMintAlias",
            "box" to "IconBoxAlias",
            "purple" to "IconPurpleAlias")
        try {
            val pm = packageManager
            fun component(name: String) = android.content.ComponentName(
                packageName,
                "com.onebitmonochrome.blacksbbox.view.main.$name")
            // Enable the new one first so a launcher entry always exists.
            aliases[value]?.let {
                pm.setComponentEnabledSetting(component(it),
                    android.content.pm.PackageManager
                        .COMPONENT_ENABLED_STATE_ENABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP)
            }
            for ((key, name) in aliases) {
                if (key != value) pm.setComponentEnabledSetting(
                    component(name),
                    android.content.pm.PackageManager
                        .COMPONENT_ENABLED_STATE_DISABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP)
            }
        } catch (_: Exception) { }
    }

    private fun applyTheme(value: String) {
        com.onebitmonochrome.blacksbbox.util.LainSounds
            .play(this, "success")
        sp.edit().putString("ui_theme", value).apply()
        val mode = when (value) {
            "orion_light" -> AppCompatDelegate.MODE_NIGHT_NO
            "orion_dusk", "orion_dark", "orion_oled" ->
                AppCompatDelegate.MODE_NIGHT_YES
            else -> when (sp.getString("theme_mode", "auto")) {
                "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        }
        if (isFinishing || isDestroyed) return
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode)
        } else {
            recreate()
        }
    }

    /** Quadrant palette circle; scalloped with a check when selected. */
    private class PaletteDrawable(
        private val cols: IntArray, private val selected: Boolean
    ) : android.graphics.drawable.Drawable() {
        private val paint = android.graphics.Paint(
            android.graphics.Paint.ANTI_ALIAS_FLAG)
        override fun draw(canvas: android.graphics.Canvas) {
            val b = bounds
            val cx = b.exactCenterX(); val cy = b.exactCenterY()
            val r = kotlin.math.min(b.width(), b.height()) / 2f
            val rect = android.graphics.RectF(cx - r, cy - r, cx + r, cy + r)
            // top, bottom-left, bottom-right, (top split)
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = cols[0]
            canvas.drawArc(rect, 180f, 180f, true, paint)
            paint.color = cols[1]
            canvas.drawArc(rect, 90f, 90f, true, paint)
            paint.color = cols[2]
            canvas.drawArc(rect, 0f, 90f, true, paint)
            if (selected) {
                // Scalloped ring + white check badge, like the reference.
                paint.color = cols[0]
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = r * 0.14f
                val path = android.graphics.Path()
                for (i in 0..72) {
                    val a = i / 72.0 * Math.PI * 2
                    val rr = r * (0.94f +
                        0.08f * kotlin.math.cos(9 * a).toFloat())
                    val x = cx + rr * kotlin.math.cos(a).toFloat()
                    val y = cy + rr * kotlin.math.sin(a).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
                paint.style = android.graphics.Paint.Style.FILL
                paint.color = Color.WHITE
                canvas.drawCircle(cx, cy, r * 0.34f, paint)
                paint.color = cols[0]
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = r * 0.09f
                paint.strokeCap = android.graphics.Paint.Cap.ROUND
                canvas.drawLine(cx - r * 0.16f, cy, cx - r * 0.04f,
                    cy + r * 0.13f, paint)
                canvas.drawLine(cx - r * 0.04f, cy + r * 0.13f,
                    cx + r * 0.18f, cy - r * 0.14f, paint)
            }
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(cf: android.graphics.ColorFilter?) {
            paint.colorFilter = cf
        }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int =
            android.graphics.PixelFormat.TRANSLUCENT
    }
}
