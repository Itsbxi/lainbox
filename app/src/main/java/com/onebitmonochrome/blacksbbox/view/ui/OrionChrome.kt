package com.onebitmonochrome.blacksbbox.view.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.card.MaterialCardView
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import kotlin.math.max

/**
 * Shared Orion Indigo & Acid Lime structural chrome: Hero Banner Cards,
 * 32dp Rounded Sheet containers, Bento cards, pill actions, and universal
 * retro SFX wiring across both XML ViewBinding and programmatic screens.
 */
object OrionChrome {

    enum class CardRole {
        SURFACE,
        INDIGO_SOFT,
        INDIGO,
        LIME_SOFT
    }

    fun orionCardDrawable(
        context: Context,
        role: CardRole = CardRole.SURFACE,
        radiusDp: Int = 26,
        animated: Boolean = false
    ): Drawable {
        LainUi.apply(context)
        val motion = animated &&
            LainUi.prefBool(context, "smooth_motion", true) &&
            !LainUi.prefBool(context, "disable_animations", false)
        val r = LainUi.dp(context, radiusDp).toFloat()
        return when (role) {
            CardRole.INDIGO -> BlobDrawable(
                LainUi.BLUE,
                Color.argb(76, Color.red(LainUi.LIME), Color.green(LainUi.LIME), Color.blue(LainUi.LIME)),
                r,
                Color.argb(95, 255, 255, 255),
                animated = motion
            )
            CardRole.INDIGO_SOFT -> BlobDrawable(
                LainUi.CARD_INNER,
                Color.argb(if (LainUi.isDark) 48 else 56, Color.red(LainUi.BLUE), Color.green(LainUi.BLUE), Color.blue(LainUi.BLUE)),
                r,
                LainUi.STROKE,
                animated = motion
            )
            CardRole.LIME_SOFT -> BlobDrawable(
                LainUi.LIME_SOFT,
                Color.argb(if (LainUi.isDark) 52 else 66, Color.red(LainUi.BLUE), Color.green(LainUi.BLUE), Color.blue(LainUi.BLUE)),
                r,
                Color.argb(120, Color.red(LainUi.LIME), Color.green(LainUi.LIME), Color.blue(LainUi.LIME)),
                animated = motion
            )
            CardRole.SURFACE -> BlobDrawable(
                LainUi.CARD,
                Color.argb(if (LainUi.isDark) 28 else 24, Color.red(LainUi.BLUE), Color.green(LainUi.BLUE), Color.blue(LainUi.BLUE)),
                r,
                LainUi.STROKE,
                animated = false
            )
        }
    }

    fun styleCard(
        card: MaterialCardView,
        role: CardRole = CardRole.SURFACE,
        cornerDp: Int = 24
    ) {
        val ctx = card.context
        LainUi.apply(ctx)
        card.cardElevation = 0f
        card.radius = LainUi.dp(ctx, cornerDp).toFloat()
        card.strokeWidth = LainUi.dp(ctx, 1)
        when (role) {
            CardRole.INDIGO -> {
                card.setCardBackgroundColor(LainUi.BLUE)
                card.strokeColor = Color.argb(95, 255, 255, 255)
            }
            CardRole.INDIGO_SOFT -> {
                card.setCardBackgroundColor(LainUi.CARD_INNER)
                card.strokeColor = LainUi.STROKE
            }
            CardRole.LIME_SOFT -> {
                card.setCardBackgroundColor(LainUi.LIME_SOFT)
                card.strokeColor = Color.argb(120, Color.red(LainUi.LIME), Color.green(LainUi.LIME), Color.blue(LainUi.LIME))
            }
            CardRole.SURFACE -> {
                card.setCardBackgroundColor(LainUi.CARD)
                card.strokeColor = LainUi.STROKE
            }
        }
    }

    fun styleSheet(sheet: MaterialCardView, cornerDp: Int = 32) {
        val ctx = sheet.context
        LainUi.apply(ctx)
        sheet.setCardBackgroundColor(LainUi.CARD)
        sheet.radius = LainUi.dp(ctx, cornerDp).toFloat()
        sheet.strokeWidth = LainUi.dp(ctx, 1)
        sheet.strokeColor = LainUi.STROKE
        sheet.cardElevation = 0f
    }

    /**
     * Build a reusable Orion Electric Indigo Hero Banner Card matching MainActivity.
     */
    fun createHeroBanner(
        context: Context,
        badgeText: String,
        title: String,
        subtitle: String,
        secondaryBadge: String? = null,
        showLoader: Boolean = true,
        onSecondaryClick: (() -> Unit)? = null
    ): LinearLayout {
        LainUi.apply(context)
        val dp = { v: Int -> LainUi.dp(context, v) }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = LainUi.heroDrawable(context)
            setPadding(dp(20), dp(16), dp(18), dp(16))
        }
        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val pillRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val badge = TextView(context).apply {
            text = badgeText.uppercase()
            textSize = 10.5f
            letterSpacing = 0.06f
            typeface = LainUi.monoFont(context)?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.DEFAULT_BOLD
            setTextColor(LainUi.ON_LIME)
            background = LainUi.round(context, LainUi.LIME, 999)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        pillRow.addView(badge)

        if (!secondaryBadge.isNullOrBlank()) {
            val sec = TextView(context).apply {
                text = secondaryBadge
                textSize = 10f
                letterSpacing = 0.04f
                typeface = LainUi.monoFont(context)?.let { Typeface.create(it, Typeface.BOLD) }
                    ?: Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = LainUi.round(context, Color.argb(60, 255, 255, 255), 999)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
                if (onSecondaryClick != null) {
                    minimumHeight = dp(48)
                    gravity = Gravity.CENTER
                    isClickable = true
                    isFocusable = true
                    LainUi.press(this)
                    setOnClickListener {
                        LainSounds.play(context, "tap")
                        onSecondaryClick()
                    }
                }
            }
            pillRow.addView(sec)
        }
        textCol.addView(pillRow)

        val titleView = TextView(context).apply {
            text = title
            textSize = 23f
            setTextColor(Color.WHITE)
            includeFontPadding = false
            typeface = LainUi.font(context)?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, 0)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(titleView)

        val subtitleView = TextView(context).apply {
            text = subtitle
            textSize = 12.5f
            setTextColor(Color.argb(226, 255, 255, 255))
            typeface = LainUi.font(context)
            setPadding(0, dp(3), 0, 0)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(subtitleView)
        root.addView(textCol)

        // Tap hero to expand/collapse full title + subtitle
        // (ellipsized to 2 lines by default).
        var heroExpanded = false
        root.isClickable = true
        root.isFocusable = true
        root.contentDescription = "$title. $subtitle"
        root.setOnClickListener {
            heroExpanded = !heroExpanded
            titleView.maxLines = if (heroExpanded) Int.MAX_VALUE else 2
            subtitleView.maxLines = if (heroExpanded) Int.MAX_VALUE else 2
            titleView.ellipsize = if (heroExpanded) null else TextUtils.TruncateAt.END
            subtitleView.ellipsize = if (heroExpanded) null else TextUtils.TruncateAt.END
            LainSounds.play(context, "tap")
        }

        if (showLoader) {
            val loader = MorphingLoaderView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                    marginStart = dp(10)
                }
            }
            root.addView(loader)
        }
        return root
    }

    /**
     * Style an existing XML Hero Banner container + optional 32dp Rounded Sheet.
     */
    fun applyHeroAndSheet(
        root: View,
        toolbar: Toolbar? = null,
        heroCard: View? = null,
        heroBadge: TextView? = null,
        heroTitle: TextView? = null,
        heroSubtitle: TextView? = null,
        heroExtraPill: TextView? = null,
        sheetCard: MaterialCardView? = null,
        applyBottomInsetTo: View? = sheetCard ?: root
    ) {
        val ctx = root.context
        LainUi.apply(ctx)
        LainSounds.init(ctx)
        root.background = LainUi.screenBackground(ctx)

        heroCard?.let {
            it.background = LainUi.heroDrawable(ctx)
            LainUi.enter(it, 35L)
        }
        heroBadge?.let {
            it.background = LainUi.round(ctx, LainUi.LIME, 999)
            it.setTextColor(LainUi.ON_LIME)
            it.typeface = LainUi.monoFont(ctx)?.let { f -> Typeface.create(f, Typeface.BOLD) }
                ?: it.typeface
        }
        heroExtraPill?.let {
            it.background = LainUi.round(ctx, Color.argb(62, 255, 255, 255), 999)
            it.setTextColor(Color.WHITE)
            it.typeface = LainUi.monoFont(ctx)?.let { f -> Typeface.create(f, Typeface.BOLD) }
                ?: it.typeface
        }
        heroTitle?.let {
            it.setTextColor(Color.WHITE)
            it.typeface = LainUi.font(ctx)?.let { f -> Typeface.create(f, Typeface.BOLD) }
                ?: it.typeface
        }
        heroSubtitle?.let {
            it.setTextColor(Color.argb(226, 255, 255, 255))
            it.typeface = LainUi.font(ctx) ?: it.typeface
        }
        sheetCard?.let {
            styleSheet(it, 32)
            LainUi.enter(it, 95L)
        }

        val topTarget = toolbar?.parent as? View ?: toolbar ?: root
        val baseTop = topTarget.paddingTop
        val bottomTarget = applyBottomInsetTo
        val baseBottomPad = bottomTarget?.paddingBottom ?: 0
        val baseBottomMargin = (bottomTarget?.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
        val useMarginForBottom = bottomTarget is MaterialCardView

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topTarget.setPadding(
                topTarget.paddingLeft,
                baseTop + bars.top,
                topTarget.paddingRight,
                topTarget.paddingBottom
            )
            if (bottomTarget != null) {
                if (useMarginForBottom) {
                    (bottomTarget.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                        lp.bottomMargin = max(baseBottomMargin, LainUi.dp(ctx, 12)) + bars.bottom
                        bottomTarget.layoutParams = lp
                    }
                } else {
                    bottomTarget.setPadding(
                        bottomTarget.paddingLeft,
                        bottomTarget.paddingTop,
                        bottomTarget.paddingRight,
                        baseBottomPad + bars.bottom
                    )
                }
            }
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    /**
     * Wrap any programmatic content View (scroll or layout) in the standard
     * TopBar + Orion Hero Banner Card + 32dp Rounded Sheet Container shell.
     */
    fun wrapProgrammaticScreen(
        activity: Activity,
        title: String,
        badgeText: String,
        heroTitle: String,
        heroSubtitle: String,
        content: View,
        vararg topActions: Pair<String, () -> Unit>,
        secondaryBadge: String? = null,
        onSecondaryClick: (() -> Unit)? = null
    ): LinearLayout {
        LainUi.apply(activity)
        LainSounds.init(activity)
        val dp = { v: Int -> LainUi.dp(activity, v) }

        val outer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = LainUi.screenBackground(activity)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val topBar = LainUi.topBar(
            activity,
            title,
            onBack = {
                LainSounds.play(activity, "navigation")
                activity.finish()
            },
            *topActions
        ).apply {
            setPadding(dp(14), dp(10), dp(14), dp(6))
        }
        outer.addView(topBar)

        val hero = createHeroBanner(
            activity,
            badgeText = badgeText,
            title = heroTitle,
            subtitle = heroSubtitle,
            secondaryBadge = secondaryBadge,
            showLoader = true,
            onSecondaryClick = onSecondaryClick
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(16), dp(2), dp(16), dp(12))
            }
        }
        outer.addView(hero)
        LainUi.enter(hero, 35L)

        val sheet = MaterialCardView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                setMargins(dp(16), 0, dp(16), dp(14))
            }
        }
        styleSheet(sheet, 32)
        sheet.addView(content, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        outer.addView(sheet)
        LainUi.enter(sheet, 90L)

        val baseTopPad = topBar.paddingTop
        val sheetLp = sheet.layoutParams as ViewGroup.MarginLayoutParams
        val baseSheetBottom = sheetLp.bottomMargin
        ViewCompat.setOnApplyWindowInsetsListener(outer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.setPadding(
                topBar.paddingLeft,
                baseTopPad + bars.top,
                topBar.paddingRight,
                topBar.paddingBottom
            )
            (sheet.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.bottomMargin = baseSheetBottom + bars.bottom
                sheet.layoutParams = lp
            }
            insets
        }
        ViewCompat.requestApplyInsets(outer)
        return outer
    }

    /**
     * Pill CTA button styled in Acid Lime (primary), Electric Indigo, or Tonal Indigo Soft.
     */
    fun stylePillButton(
        button: Button,
        primaryLime: Boolean = false,
        primaryIndigo: Boolean = false,
        danger: Boolean = false
    ) {
        val ctx = button.context
        LainUi.apply(ctx)
        val dp = { v: Int -> LainUi.dp(ctx, v) }
        val (bg, fg) = when {
            danger -> Color.rgb(186, 26, 26) to Color.WHITE
            primaryLime -> LainUi.LIME to LainUi.ON_LIME
            primaryIndigo -> LainUi.BLUE to Color.WHITE
            else -> LainUi.CARD_INNER to LainUi.TEXT
        }
        button.backgroundTintList = ColorStateList.valueOf(bg)
        button.setTextColor(fg)
        button.isAllCaps = false
        button.stateListAnimator = null
        button.minimumHeight = dp(48)
        button.typeface = LainUi.font(ctx)?.let { Typeface.create(it, Typeface.BOLD) }
            ?: button.typeface
        if (button is com.google.android.material.button.MaterialButton) {
            button.cornerRadius = dp(999)
            button.iconTint = ColorStateList.valueOf(fg)
            if (!primaryLime && !primaryIndigo && !danger) {
                button.strokeWidth = dp(1)
                button.strokeColor = ColorStateList.valueOf(LainUi.STROKE)
            } else {
                button.strokeWidth = 0
            }
        } else {
            button.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(bg)
                if (!primaryLime && !primaryIndigo && !danger) {
                    setStroke(dp(1), LainUi.STROKE)
                }
            }
        }
        wirePressAndSound(button, "tap")
    }

    fun styleInput(editText: EditText) {
        val ctx = editText.context
        LainUi.apply(ctx)
        val dp = { v: Int -> LainUi.dp(ctx, v) }
        editText.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(LainUi.PILL_BG)
            setStroke(dp(1), LainUi.STROKE)
        }
        editText.setTextColor(LainUi.TEXT)
        editText.setHintTextColor(LainUi.MUTED)
        editText.typeface = LainUi.font(ctx) ?: editText.typeface
        editText.minimumHeight = dp(48)
        editText.setPadding(dp(16), dp(12), dp(16), dp(12))
    }

    fun styleAlertDialog(dialog: AlertDialog, isError: Boolean = false) {
        val ctx = dialog.context
        LainUi.apply(ctx)
        dialog.window?.setBackgroundDrawable(
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = LainUi.dp(ctx, 28).toFloat()
                setColor(LainUi.CARD)
                setStroke(
                    LainUi.dp(ctx, 1),
                    if (isError) Color.rgb(220, 68, 68) else LainUi.STROKE
                )
            }
        )
        dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.apply {
            setTextColor(LainUi.TEXT)
            typeface = LainUi.font(ctx)?.let { Typeface.create(it, Typeface.BOLD) } ?: typeface
        }
        dialog.findViewById<TextView>(android.R.id.message)?.apply {
            setTextColor(LainUi.MUTED)
            typeface = LainUi.font(ctx) ?: typeface
        }
        listOf(
            AlertDialog.BUTTON_POSITIVE,
            AlertDialog.BUTTON_NEGATIVE,
            AlertDialog.BUTTON_NEUTRAL
        ).forEach { which ->
            dialog.getButton(which)?.let { btn ->
                btn.isAllCaps = false
                btn.typeface = LainUi.font(ctx)?.let { Typeface.create(it, Typeface.BOLD) } ?: btn.typeface
                btn.setTextColor(
                    if (which == AlertDialog.BUTTON_POSITIVE) LainUi.ACCENT else LainUi.MUTED
                )
                wireSoundOnly(btn, "tap")
            }
        }
    }

    /**
     * Attach touch scale bounce + retro SFX once without overriding click listeners.
     */
    fun wirePressAndSound(view: View, action: String = "tap") {
        if (view.getTag(R.id.tag_orion_press_wired) == true) return
        view.setTag(R.id.tag_orion_press_wired, true)
        view.setTag(R.id.tag_orion_sfx_wired, true)
        view.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (LainUi.prefBool(v.context, "haptic_feedback", true)) {
                        v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    v.animate().scaleX(0.97f).scaleY(0.97f)
                        .setDuration(110L).setInterpolator(LainUi.spring).start()
                }
                MotionEvent.ACTION_UP -> {
                    val sound = if (v is CompoundButton) {
                        if (v.isChecked) "toggle_off" else "toggle_on"
                    } else {
                        action
                    }
                    LainSounds.play(v.context, sound)
                    v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(280L).setInterpolator(LainUi.spring).start()
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(280L).setInterpolator(LainUi.spring).start()
                }
            }
            false
        }
    }

    /**
     * Attach retro SFX only (no scale animation) without replacing OnClickListener.
     */
    fun wireSoundOnly(view: View, action: String = "tap") {
        if (view.getTag(R.id.tag_orion_sfx_wired) == true) return
        view.setTag(R.id.tag_orion_sfx_wired, true)
        view.setOnTouchListener { v, e ->
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                val sound = if (v is CompoundButton) {
                    if (v.isChecked) "toggle_off" else "toggle_on"
                } else {
                    action
                }
                LainSounds.play(v.context, sound)
            }
            false
        }
    }
}
