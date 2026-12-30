package com.onebitmonochrome.blacksbbox.view.patch

import android.content.Context
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.google.android.material.switchmaterial.SwitchMaterial

/**
 * Shared Discovery style, adapted to the phone theme: dark cards
 * (#0B0D10 / #15181E) in dark mode, light Google-style cards in light
 * mode. Call [apply] with the activity context before reading colors;
 * every builder below calls it too.
 */
object LainUi {
    private var dark: Boolean = true
    /** material | orion_light | orion_dusk | orion_dark | orion_oled */
    var theme: String = "orion_light"
        private set
    /** orion | ocean | forest | sunset | rose | crimson | violet | cyber | amber | mono */
    var palette: String = "orion"
        private set
    val isDark: Boolean get() = dark
    val orion: Boolean get() = theme.startsWith("orion")
    private var stagger = 0

    fun paletteLabel(key: String = palette): String = when (key) {
        "ocean" -> "Ocean"
        "forest" -> "Forest"
        "sunset" -> "Sunset"
        "rose" -> "Rose"
        "crimson" -> "Crimson"
        "violet" -> "Violet"
        "cyber" -> "Cyber"
        "amber" -> "Amber"
        "mono" -> "Mono"
        else -> "Orion"
    }

    fun themeLabel(key: String = theme): String = when (key) {
        "orion_light" -> "Lain Light"
        "orion_dusk" -> "Lain Dusk"
        "orion_dark" -> "Lain Dark"
        "orion_oled" -> "Lain OLED"
        else -> "Material You"
    }

    private fun blend(c1: Int, c2: Int, ratio: Float): Int =
        androidx.core.graphics.ColorUtils.blendARGB(c1, c2, ratio.coerceIn(0f, 1f))

    fun apply(context: Context) {
        dark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        theme = try {
            val sp = androidx.preference.PreferenceManager
                .getDefaultSharedPreferences(context)
            palette = sp.getString("ui_palette", "orion") ?: "orion"
            sp.getString("ui_theme", "orion_light") ?: "orion_light"
        } catch (_: Exception) { "orion_light" }
        if (theme == "orion_light") dark = false
        if (theme.startsWith("orion") && theme != "orion_light") dark = true
    }

    /** Runtime theme overlay for XML/preference/dialog screens, so the
     *  chosen Lain variant + palette recolor the whole app, not only
     *  programmatic LainUi screens. Internal ids keep old names. */
    fun overlayRes(context: Context): IntArray {
        apply(context)
        val r = com.onebitmonochrome.blacksbbox.R.style::class.java
        fun id(name: String): Int = try { r.getField(name).getInt(null) }
            catch (_: Exception) { 0 }
        val base = when (theme) {
            "orion_light" -> id("ThemeOverlay_Lain_Light")
            "orion_dusk" -> id("ThemeOverlay_Lain_Dusk")
            "orion_dark" -> id("ThemeOverlay_Lain_Dark")
            "orion_oled" -> id("ThemeOverlay_Lain_OLED")
            else -> 0
        }
        // Palette overlays also tint surface/container colors (incl.
        // the overflow popup menu), so XML surfaces follow the palette
        // instead of staying the base theme's purple. Dark themes need
        // the dark surface variant of the same palette.
        val palName = when (palette) {
            "ocean" -> "ThemeOverlay_Lain_PaletteOcean"
            "forest" -> "ThemeOverlay_Lain_PaletteForest"
            "sunset" -> "ThemeOverlay_Lain_PaletteSunset"
            "rose" -> "ThemeOverlay_Lain_PaletteRose"
            "crimson" -> "ThemeOverlay_Lain_PaletteCrimson"
            "violet" -> "ThemeOverlay_Lain_PaletteViolet"
            "cyber" -> "ThemeOverlay_Lain_PaletteCyber"
            "amber" -> "ThemeOverlay_Lain_PaletteAmber"
            "mono" -> "ThemeOverlay_Lain_PaletteMono"
            else -> null
        }
        val pal = if (palName == null) 0
            else id(if (dark) palName + "Dark" else palName)
        return intArrayOf(base, pal).filter { it != 0 }.toIntArray()
    }

    /** Opposite/contrast color for icons on a background: dark glyphs
     *  on light themes, light glyphs on black/dark themes. */
    fun contrastOn(bg: Int): Int {
        val lum = (0.299 * Color.red(bg) + 0.587 * Color.green(bg) +
            0.114 * Color.blue(bg)) / 255.0
        return if (lum > 0.55) Color.rgb(24, 22, 46) else Color.WHITE
    }
    val onBg: Int get() = contrastOn(BG)

    private fun pal(light: Int, darkC: Int, dusk: Int, oled: Int): Int = when (theme) {
        "orion_light" -> light; "orion_dusk" -> dusk
        "orion_oled" -> oled; "orion_dark" -> darkC
        else -> if (dark) darkC else light
    }
    private fun rgb(r: Int, g: Int, b: Int) = Color.rgb(r, g, b)

    /** Orion-style vertical gradient background tinted subtly by the active palette. */
    fun screenBackground(context: Context): GradientDrawable {
        apply(context)
        val colors = when (theme) {
            "orion_light" -> intArrayOf(
                blend(rgb(245, 244, 252), BLUE, 0.08f),
                blend(rgb(250, 249, 255), BLUE, 0.04f),
                blend(rgb(245, 250, 255), LIME, 0.10f)
            )
            "orion_dusk" -> intArrayOf(
                blend(rgb(30, 28, 34), BLUE, 0.30f),
                blend(rgb(20, 19, 24), BLUE, 0.22f),
                blend(rgb(14, 14, 18), LIME, 0.08f)
            )
            "orion_oled" -> intArrayOf(rgb(0, 0, 0), blend(rgb(6, 6, 12), BLUE, 0.06f), rgb(0, 0, 0))
            "orion_dark" -> intArrayOf(
                blend(rgb(16, 16, 20), BLUE, 0.24f),
                blend(rgb(12, 12, 16), BLUE, 0.16f),
                blend(rgb(10, 10, 14), LIME, 0.05f)
            )
            else -> intArrayOf(BG, BG)
        }
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors)
    }

    /** Expressive hero banner gradient with scalloped palette highlight blob. */
    fun heroDrawable(context: Context): android.graphics.drawable.Drawable {
        apply(context)
        val base = when (theme) {
            "orion_oled" -> blend(Color.BLACK, BLUE, 0.26f)
            "orion_dark" -> blend(rgb(14, 14, 18), BLUE, 0.62f)
            "orion_dusk" -> blend(rgb(22, 20, 26), BLUE, 0.78f)
            else -> BLUE
        }
        val blob = Color.argb(88, Color.red(LIME), Color.green(LIME), Color.blue(LIME))
        val stroke = if (theme == "orion_oled") {
            Color.argb(96, Color.red(LIME), Color.green(LIME), Color.blue(LIME))
        } else {
            0
        }
        return com.onebitmonochrome.blacksbbox.view.ui.BlobDrawable(
            base, blob, dp(context, 30).toFloat(), stroke,
            animated = prefBool(context, "smooth_motion", true) && !prefBool(context, "disable_animations", false)
        )
    }

    /** Glass card: translucent gradient + hairline stroke. */
    fun glass(context: Context, radiusDp: Int = 28): GradientDrawable {
        apply(context)
        val colors = when (theme) {
            "orion_light" -> intArrayOf(
                Color.argb(238, 255, 255, 255),
                Color.argb(222, Color.red(CARD_INNER), Color.green(CARD_INNER), Color.blue(CARD_INNER))
            )
            "orion_dusk" -> {
                val c1 = blend(rgb(58, 56, 64), BLUE, 0.34f)
                val c2 = blend(rgb(38, 36, 44), BLUE, 0.26f)
                intArrayOf(
                    Color.argb(228, Color.red(c1), Color.green(c1), Color.blue(c1)),
                    Color.argb(218, Color.red(c2), Color.green(c2), Color.blue(c2))
                )
            }
            "orion_oled" -> intArrayOf(Color.argb(255, Color.red(CARD), Color.green(CARD), Color.blue(CARD)), Color.argb(255, 8, 8, 10))
            "orion_dark" -> {
                val c1 = blend(rgb(28, 28, 34), BLUE, 0.26f)
                val c2 = blend(rgb(18, 18, 24), BLUE, 0.18f)
                intArrayOf(
                    Color.argb(235, Color.red(c1), Color.green(c1), Color.blue(c1)),
                    Color.argb(225, Color.red(c2), Color.green(c2), Color.blue(c2))
                )
            }
            else -> intArrayOf(CARD, CARD)
        }
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setStroke(dp(context, 1), STROKE)
        }
    }

    // Container colors blend a NEUTRAL base with the active palette
    // primary. The old bases were fixed purple, so pill/card containers
    // stayed purple under Crimson/Ocean/etc.
    val BG: Int get() = pal(
        blend(rgb(247, 247, 250), BLUE, 0.06f),
        blend(rgb(15, 15, 19), BLUE, 0.20f),
        blend(rgb(26, 24, 30), BLUE, 0.30f),
        rgb(0, 0, 0)
    )
    val CARD: Int get() = pal(
        blend(Color.WHITE, BLUE, 0.03f),
        blend(rgb(26, 26, 32), BLUE, 0.24f),
        blend(rgb(42, 40, 48), BLUE, 0.34f),
        blend(rgb(13, 13, 17), BLUE, 0.16f)
    )
    val CARD_INNER: Int get() = pal(
        blend(rgb(242, 242, 246), BLUE, 0.13f),
        blend(rgb(38, 38, 46), BLUE, 0.30f),
        blend(rgb(56, 52, 62), BLUE, 0.38f),
        blend(rgb(21, 21, 27), BLUE, 0.20f)
    )
    val PILL_BG: Int get() = pal(
        blend(rgb(240, 240, 244), BLUE, 0.11f),
        blend(rgb(35, 35, 43), BLUE, 0.28f),
        blend(rgb(52, 49, 59), BLUE, 0.36f),
        blend(rgb(19, 19, 25), BLUE, 0.18f)
    )
    val PILL_SEL: Int get() = BLUE
    val STROKE: Int get() = pal(
        blend(rgb(220, 220, 228), BLUE, 0.20f),
        blend(rgb(70, 70, 80), BLUE, 0.38f),
        blend(rgb(108, 104, 116), BLUE, 0.42f),
        blend(rgb(43, 43, 51), BLUE, 0.28f)
    )
    val TEXT: Int get() = pal(
        blend(rgb(24, 24, 30), BLUE, 0.16f),
        blend(rgb(243, 243, 247), BLUE, 0.06f),
        blend(rgb(246, 245, 248), BLUE, 0.06f),
        rgb(247, 247, 250))
    val MUTED: Int get() = pal(
        blend(rgb(96, 96, 106), BLUE, 0.24f),
        blend(rgb(182, 182, 192), BLUE, 0.22f),
        blend(rgb(202, 200, 208), BLUE, 0.22f),
        blend(rgb(167, 167, 177), BLUE, 0.16f))
    val BLUE: Int get() = when (palette) {
        "ocean" -> rgb(14, 116, 144)
        "forest" -> rgb(33, 96, 54)
        "sunset" -> rgb(190, 90, 30)
        "rose" -> rgb(178, 60, 120)
        "crimson" -> rgb(200, 35, 60)
        "violet" -> rgb(124, 58, 237)
        "cyber" -> rgb(0, 119, 182)
        "amber" -> rgb(180, 83, 9)
        "mono" -> if (dark) rgb(82, 88, 110) else rgb(46, 49, 66)
        else -> rgb(75, 70, 229)
    }
    val LIME: Int get() = when (palette) {
        "ocean" -> rgb(122, 228, 245)
        "forest" -> if (dark) rgb(134, 244, 168) else rgb(118, 232, 152)
        "sunset" -> rgb(255, 204, 102)
        "rose" -> rgb(255, 168, 214)
        "crimson" -> rgb(255, 148, 114)
        "violet" -> rgb(226, 168, 255)
        "cyber" -> rgb(77, 255, 184)
        "amber" -> rgb(253, 224, 71)
        "mono" -> rgb(222, 228, 242)
        else -> if (dark) rgb(199, 255, 91) else rgb(183, 243, 77)
    }
    val ON_LIME: Int get() = contrastOn(LIME)
    val LIME_SOFT: Int get() = if (dark) {
        blend(CARD, LIME, 0.20f)
    } else {
        blend(Color.WHITE, LIME, 0.34f)
    }
    val ACCENT: Int get() = if (dark) LIME else BLUE
    val SWITCH_ON: Int get() = BLUE
    /** Palette-derived container/foreground pairs. */
    val PASTEL_BG: IntArray get() = intArrayOf(
        blend(CARD, BLUE, if (dark) 0.24f else 0.14f),
        CARD,
        LIME_SOFT,
        CARD_INNER
    )
    val PASTEL_FG: IntArray get() = intArrayOf(
        if (dark) TEXT else blend(Color.BLACK, BLUE, 0.72f),
        TEXT,
        contrastOn(LIME_SOFT),
        if (dark) TEXT else BLUE
    )
    fun pastelFg(seed: Int): Int {
        val idx = ((seed % 4) + 4) % 4
        if (!dark) return PASTEL_FG[idx]
        return if (idx == 2) LIME else TEXT
    }
    fun font(context:Context):Typeface? = try{ androidx.core.content.res.ResourcesCompat.getFont(context, com.onebitmonochrome.blacksbbox.R.font.space_grotesk) }catch(_:Throwable){null}
    fun monoFont(context:Context):Typeface? = try{ androidx.core.content.res.ResourcesCompat.getFont(context, com.onebitmonochrome.blacksbbox.R.font.jetbrains_mono) }catch(_:Throwable){null}
    /** Spring interpolator, damping ~0.72. */
    val spring = android.view.animation.Interpolator { x ->
        val d=0.72; val w=2*Math.PI*1.4
        (1-Math.exp(-d*w*x)*(Math.cos(w*Math.sqrt(1-d*d)*x)+d/Math.sqrt(1-d*d)*Math.sin(w*Math.sqrt(1-d*d)*x))).toFloat().coerceIn(0f,1.08f) }
    fun press(view:View){
        com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.wirePressAndSound(view, "tap")
    }

    /** Smooth entrance: fade + slight rise, respecting animator scale. */
    fun prefBool(context: Context, key: String, def: Boolean): Boolean = try {
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(key, def)
    } catch (_: Exception) { def }

    /** Palette-tinted Orion blob card background. */
    fun blobCard(context: Context, seed: Int, animated: Boolean = false): android.graphics.drawable.Drawable {
        apply(context)
        val i = ((seed % 4) + 4) % 4
        val role = when (i) {
            0 -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO_SOFT
            1 -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.SURFACE
            2 -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.LIME_SOFT
            else -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO_SOFT
        }
        return com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.orionCardDrawable(
            context, role, radiusDp = 28, animated = animated
        )
    }

    fun badge(context: Context, seed: Int, animated: Boolean = false): android.graphics.drawable.Drawable {
        apply(context)
        val i = ((seed % 4) + 4) % 4
        val color = when (i) {
            0 -> LIME
            1 -> BLUE
            2 -> blend(CARD_INNER, BLUE, if (dark) 0.35f else 0.16f)
            else -> LIME
        }
        return com.onebitmonochrome.blacksbbox.view.ui.SquircleDrawable(
            color, intArrayOf(4, 7, 5, 8)[i],
            animated && prefBool(context, "smooth_motion", true) &&
                !prefBool(context, "disable_animations", false))
    }

    fun badgeFg(seed: Int): Int = when (((seed % 4) + 4) % 4) {
        0, 3 -> ON_LIME
        1 -> Color.WHITE
        else -> if (dark) LIME else BLUE
    }

    fun enter(view: View, delayMs: Long = 0L) {
        if (!prefBool(view.context, "smooth_motion", true)) return
        val scale = try {
            android.provider.Settings.Global.getFloat(
                view.context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        } catch (_: Exception) { 1f }
        if (scale <= 0f) return
        view.alpha = 0f
        view.translationY = dp(view.context, 14).toFloat()
        view.animate().alpha(1f).translationY(0f)
            .setStartDelay(delayMs).setDuration(420L)
            .setInterpolator(spring)
            .start()
    }

    private fun stateList(checked: Int, unchecked: Int): ColorStateList =
        ColorStateList(
            arrayOf(
                intArrayOf(-android.R.attr.state_enabled),
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
            ),
            intArrayOf(STROKE, checked, unchecked)
        )

    /** Enabled = blue/white, disabled = muted, for any option control. */
    fun styleOption(view: CompoundButton) {
        apply(view.context)
        view.setTextColor(stateList(TEXT, MUTED))
        if (view is SwitchMaterial || view is SwitchCompat || view is Switch) {
            // Orion pill switch: gradient track, white thumb with check.
            val ctx = view.context
            fun pill(colors: IntArray) = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, colors).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(ctx, 20).toFloat()
                setSize(dp(ctx, 52), dp(ctx, 32))
                setStroke(dp(ctx, 2), STROKE)
            }
            fun thumb(checked: Boolean) = object : android.graphics.drawable.Drawable() {
                private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                override fun draw(c: android.graphics.Canvas) {
                    val b = bounds
                    p.color = Color.WHITE
                    p.style = android.graphics.Paint.Style.FILL
                    c.drawCircle(b.exactCenterX(), b.exactCenterY(),
                        kotlin.math.min(b.width(), b.height()) / 2f - 2f, p)
                    if (checked) {
                        p.color = BLUE
                        p.style = android.graphics.Paint.Style.STROKE
                        p.strokeWidth = 3f; p.strokeCap = android.graphics.Paint.Cap.ROUND
                        val cx = b.exactCenterX(); val cy = b.exactCenterY()
                        val r = kotlin.math.min(b.width(), b.height()) / 2f
                        c.drawLine(cx - r * 0.38f, cy, cx - r * 0.08f, cy + r * 0.34f, p)
                        c.drawLine(cx - r * 0.08f, cy + r * 0.34f, cx + r * 0.42f, cy - r * 0.36f, p)
                    } else {
                        // Off thumb: dark X on white, visible on OLED too.
                        p.color = blend(rgb(90, 90, 100), BLUE, 0.30f)
                        p.style = android.graphics.Paint.Style.STROKE
                        p.strokeWidth = 3f; p.strokeCap = android.graphics.Paint.Cap.ROUND
                        val cx = b.exactCenterX(); val cy = b.exactCenterY()
                        val r = kotlin.math.min(b.width(), b.height()) / 2f * 0.34f
                        c.drawLine(cx - r, cy - r, cx + r, cy + r, p)
                        c.drawLine(cx - r, cy + r, cx + r, cy - r, p)
                    }
                }
                override fun setAlpha(a: Int) { p.alpha = a }
                override fun setColorFilter(cf: android.graphics.ColorFilter?) { p.colorFilter = cf }
                @Deprecated("Deprecated in Java")
                override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
                override fun getIntrinsicWidth(): Int = dp(ctx, 28)
                override fun getIntrinsicHeight(): Int = dp(ctx, 28)
            }
            val trackD = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_checked),
                    pill(intArrayOf(BLUE, BLUE)))
                addState(intArrayOf(), pill(intArrayOf(PILL_BG, PILL_BG)))
            }
            val thumbD = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_checked), thumb(true))
                addState(intArrayOf(), thumb(false))
            }
            when (view) {
                is SwitchMaterial -> { view.trackDrawable = trackD; view.thumbDrawable = thumbD }
                is SwitchCompat -> { view.trackDrawable = trackD; view.thumbDrawable = thumbD }
                is Switch -> { view.trackDrawable = trackD; view.thumbDrawable = thumbD }
            }
            when (view) {
                is SwitchMaterial -> { view.thumbTintList = null; view.trackTintList = null }
                is SwitchCompat -> { view.thumbTintList = null; view.trackTintList = null }
                is Switch -> { view.thumbTintList = null; view.trackTintList = null }
            }
            view.visibility = View.VISIBLE
            view.alpha = 1f
            view.minimumWidth = dp(ctx, 64)
            view.minimumHeight = dp(ctx, 48)
            view.setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6))
            view.requestLayout()
            if (view.getTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired) != true) {
                view.setTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired, true)
                view.setOnTouchListener { v, e ->
                    if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN)
                        v.animate().scaleX(1.08f).scaleY(1.08f)
                            .setDuration(110L).start()
                    if (e.actionMasked == android.view.MotionEvent.ACTION_UP ||
                        e.actionMasked == android.view.MotionEvent.ACTION_CANCEL)
                        v.animate().scaleX(1f).scaleY(1f).setDuration(260L)
                            .setInterpolator(spring).start()
                    if (e.actionMasked == android.view.MotionEvent.ACTION_UP)
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                            v.context,
                            if ((v as CompoundButton).isChecked)
                                "toggle_off" else "toggle_on")
                    false
                }
            }
            return
        }
        view.minimumHeight = dp(view.context, 48)
        view.buttonTintList = stateList(ACCENT, MUTED)
        com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.wireSoundOnly(view, "toggle_on")
    }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun round(context: Context, color: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(color)
        }

    fun outline(context: Context, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(Color.TRANSPARENT)
            setStroke(dp(context, 1), STROKE)
        }

    fun card(context: Context): LinearLayout { apply(context); return LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        tag = stagger; background = blobCard(context, stagger)
        val pad = if (prefBool(context, "compact_mode", false)) 14 else 20
        setPadding(dp(context, pad), dp(context, pad), dp(context, pad), dp(context, pad))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(context, 12) }
        layoutTransition = android.animation.LayoutTransition().apply {
            enableTransitionType(android.animation.LayoutTransition.CHANGING)
            setDuration(220L)
        }
        enter(this, (stagger++ % 8) * 40L)
    } }

    fun topBar(
        context: Context, title: String, onBack: () -> Unit,
        vararg actions: Pair<String, () -> Unit>
    ): LinearLayout {
        apply(context)
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bar.addView(icon(context, "←", {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(context, "navigation")
            onBack()
        }))
        bar.addView(TextView(context).apply {
            text = title
            textSize = 22f
            setTextColor(TEXT)
            typeface = font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            setPadding(dp(context, 10), 0, dp(context, 8), 0)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        })
        for ((glyph, action) in actions) {
            bar.addView(icon(context, glyph, {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(context, "tap")
                action()
            }))
        }
        return bar
    }

    fun icon(context: Context, glyph: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = glyph
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(TEXT)
            typeface = font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(context, 999).toFloat()
                setColor(CARD_INNER)
                setStroke(dp(context, 1), STROKE)
            }
            layoutParams = LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)).apply {
                marginEnd = dp(context, 4)
            }
            isClickable = true
            isFocusable = true
            press(this)
            setOnClickListener { onClick() }
        }

    fun headerCard(context: Context, title: String, subtitle: String, badgeText: String = "ORION"): LinearLayout {
        return com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.createHeroBanner(
            context = context,
            badgeText = badgeText,
            title = title,
            subtitle = subtitle,
            showLoader = true
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 10) }
            enter(this, 35L)
        }
    }

    /** Recursively restyle an existing programmatic view tree in place. */
    fun styleTree(context: Context, view: View) {
        apply(context)
        when (view) {
            is Button -> {
                com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.stylePillButton(
                    view, primaryIndigo = true
                )
                view.setPadding(dp(context, 16), dp(context, 10),
                    dp(context, 16), dp(context, 10))
                (view.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
                    if (it.topMargin == 0) it.topMargin = dp(context, 8)
                }
            }
            is CompoundButton -> styleOption(view)
            is EditText -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleInput(view)
            is Spinner -> {
                view.background = round(context, PILL_BG, 20)
                view.minimumHeight = dp(context, 48)
                view.setPadding(dp(context, 12), dp(context, 10),
                    dp(context, 12), dp(context, 10))
                com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.wireSoundOnly(view, "tap")
            }
            is ProgressBar -> {
                view.progressTintList = ColorStateList.valueOf(BLUE)
                view.progressBackgroundTintList =
                    ColorStateList.valueOf(CARD_INNER)
                view.indeterminateTintList = ColorStateList.valueOf(BLUE)
            }
            is com.google.android.material.chip.Chip -> {
                view.chipCornerRadius = dp(context, 999).toFloat()
                view.chipBackgroundColor = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(BLUE, PILL_BG))
                view.setTextColor(ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(Color.WHITE, TEXT)))
                view.chipStrokeColor = ColorStateList.valueOf(STROKE)
                view.chipStrokeWidth = dp(context, 1).toFloat()
                press(view)
            }
            is com.google.android.material.slider.Slider -> {
                view.trackHeight = dp(context, 12); view.thumbRadius = dp(context, 14)
                view.trackActiveTintList = ColorStateList.valueOf(BLUE)
                view.trackInactiveTintList = ColorStateList.valueOf(PILL_BG)
                view.thumbTintList = ColorStateList.valueOf(LIME)
                view.thumbStrokeColor = ColorStateList.valueOf(BLUE)
                view.thumbStrokeWidth = dp(context, 2).toFloat()
                if (view.getTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired) != true) {
                    view.setTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired, true)
                    view.addOnChangeListener { _, _, fromUser ->
                        if (fromUser) com.onebitmonochrome.blacksbbox.util.LainSounds
                            .play(view.context, "volume_adjust")
                    }
                }
            }
            is android.widget.SeekBar -> {
                view.progressTintList = ColorStateList.valueOf(BLUE)
                view.progressBackgroundTintList = ColorStateList.valueOf(PILL_BG)
                view.thumbTintList = ColorStateList.valueOf(LIME)
            }
            is com.google.android.material.tabs.TabLayout -> {
                view.setBackgroundColor(Color.TRANSPARENT)
                view.setSelectedTabIndicatorColor(BLUE)
                view.tabRippleColor = ColorStateList.valueOf(PILL_BG)
                if (view.getTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired) != true) {
                    view.setTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired, true)
                    view.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
                        override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(view.context, "tap")
                        }
                        override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab) {}
                        override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(view.context, "tap")
                        }
                    })
                }
            }
            is TextView -> {
                font(context)?.let { f ->
                    val bold = view.typeface?.isBold == true
                    view.typeface = if (bold) Typeface.create(f, Typeface.BOLD) else f }
                if (android.os.Build.VERSION.SDK_INT >= 26 &&
                    view.text?.any { it.isDigit() } == true)
                    view.fontFeatureSettings = "tnum"
                val c = view.currentTextColor
                if (c == Color.BLACK || c == -16777216) view.setTextColor(TEXT)
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) styleTree(context, view.getChildAt(i))
        }
    }

    private val styledViews = java.util.Collections.newSetFromMap(java.util.WeakHashMap<View, Boolean>())

    /**
     * Restyle an XML-inflated tree in place: every switch/checkbox gets
     * the pill X/check style, toolbars get contrast three-dots, sliders/
     * chips/tabs/buttons follow the palette & wire retro SFX.
     */
    fun styleXmlTree(context: Context, view: View) {
        try { styleXmlTreeInner(context, view) } catch (_: Throwable) {}
    }
    private fun styleXmlTreeInner(context: Context, view: View) {
        apply(context)
        when (view) {
            is CompoundButton -> styleOption(view)
            is com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton -> {
                press(view)
            }
            is com.google.android.material.floatingactionbutton.FloatingActionButton -> {
                press(view)
            }
            is com.google.android.material.button.MaterialButton -> {
                view.isAllCaps = false
                if (view.minimumHeight < dp(context, 48)) view.minimumHeight = dp(context, 48)
                font(context)?.let { f ->
                    view.typeface = Typeface.create(f, Typeface.BOLD)
                }
                press(view)
            }
            is Button -> {
                view.isAllCaps = false
                if (view.minimumHeight < dp(context, 48)) view.minimumHeight = dp(context, 48)
                press(view)
            }
            is Spinner -> {
                if (view.minimumHeight < dp(context, 48)) view.minimumHeight = dp(context, 48)
                com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.wireSoundOnly(view, "tap")
            }
            is androidx.appcompat.widget.Toolbar -> {
                view.setTitleTextColor(TEXT)
                view.setSubtitleTextColor(MUTED)
                val existing = view.tag as? com.onebitmonochrome
                    .blacksbbox.view.ui.AnimatedDotsDrawable
                if (existing != null) {
                    existing.setTint(onBg)
                    view.overflowIcon = existing
                } else {
                    val dots = com.onebitmonochrome.blacksbbox.view.ui
                        .AnimatedDotsDrawable(onBg,
                            context.resources.displayMetrics.density)
                    view.overflowIcon = dots
                    view.tag = dots
                }
                view.navigationIcon?.setTint(onBg)
            }
            is com.google.android.material.chip.Chip -> {
                view.chipCornerRadius = dp(context, 999).toFloat()
                view.chipBackgroundColor = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked),
                        intArrayOf()),
                    intArrayOf(BLUE, PILL_BG))
                view.setTextColor(ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked),
                        intArrayOf()),
                    intArrayOf(Color.WHITE, TEXT)))
                view.chipStrokeColor = ColorStateList.valueOf(STROKE)
                view.chipStrokeWidth = dp(context, 1).toFloat()
                press(view)
            }
            is com.google.android.material.slider.Slider -> {
                view.trackHeight = dp(context, 12)
                view.thumbRadius = dp(context, 14)
                view.trackActiveTintList = ColorStateList.valueOf(BLUE)
                view.trackInactiveTintList =
                    ColorStateList.valueOf(PILL_BG)
                view.thumbTintList = ColorStateList.valueOf(LIME)
                view.thumbStrokeColor = ColorStateList.valueOf(BLUE)
                view.thumbStrokeWidth = dp(context, 2).toFloat()
                if (view.getTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired) != true) {
                    view.setTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired, true)
                    view.addOnChangeListener { _, _, fromUser ->
                        if (fromUser) com.onebitmonochrome.blacksbbox.util.LainSounds
                            .play(view.context, "volume_adjust")
                    }
                }
            }
            is android.widget.SeekBar -> {
                view.progressTintList = ColorStateList.valueOf(BLUE)
                view.progressBackgroundTintList =
                    ColorStateList.valueOf(PILL_BG)
                view.thumbTintList = ColorStateList.valueOf(LIME)
            }
            is com.google.android.material.tabs.TabLayout -> {
                view.setSelectedTabIndicatorColor(BLUE)
                if (view.getTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired) != true) {
                    view.setTag(com.onebitmonochrome.blacksbbox.R.id.tag_orion_sfx_wired, true)
                    view.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
                        override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(view.context, "tap")
                        }
                        override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab) {}
                        override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(view.context, "tap")
                        }
                    })
                }
            }
            is ProgressBar -> {
                view.progressTintList = ColorStateList.valueOf(BLUE)
                view.progressBackgroundTintList =
                    ColorStateList.valueOf(CARD_INNER)
                view.indeterminateTintList =
                    ColorStateList.valueOf(BLUE)
            }
            is EditText -> {
                view.setTextColor(TEXT)
                view.setHintTextColor(MUTED)
            }
            is TextView -> {
                val c = view.currentTextColor
                if (c == Color.BLACK)
                    view.setTextColor(TEXT)
            }
        }
        if (view is androidx.recyclerview.widget.RecyclerView &&
            styledViews.add(view)) {
            view.addOnChildAttachStateChangeListener(object :
                androidx.recyclerview.widget.RecyclerView
                    .OnChildAttachStateChangeListener {
                override fun onChildViewAttachedToWindow(child: View) {
                    styleXmlTree(context, child)
                }
                override fun onChildViewDetachedFromWindow(child: View) { }
            })
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount)
                styleXmlTree(context, view.getChildAt(i))
        }
    }
}
