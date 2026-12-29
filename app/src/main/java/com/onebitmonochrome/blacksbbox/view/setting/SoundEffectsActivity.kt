package com.onebitmonochrome.blacksbbox.view.setting

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.patch.LainUi

/** Sound effects: Retro 8-bit / Soft pack picker, master switch, volume, per-action test. */
class SoundEffectsActivity : BaseActivity() {
    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, SoundEffectsActivity::class.java))
        }
    }

    private fun dp(v: Int) = LainUi.dp(this, v)
    private val sp get() = PreferenceManager.getDefaultSharedPreferences(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LainUi.apply(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(42))
        }
        fun text(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            val f = LainUi.font(this@SoundEffectsActivity)
            typeface = if (bold && f != null) Typeface.create(f, Typeface.BOLD) else f ?: typeface
        }
        fun card() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(LainUi.CARD)
                setStroke(dp(1), LainUi.STROKE)
            }
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        fun divider() = View(this).apply {
            setBackgroundColor(LainUi.STROKE); alpha = 0.4f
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
                text = glyph; textSize = 16f; gravity = Gravity.CENTER
                setTextColor(LainUi.BLUE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(LainUi.CARD_INNER)
                }
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            })
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), 0, dp(8), 0)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(text(title, 16f, LainUi.TEXT, true))
            texts.addView(text(sub, 12.5f, LainUi.MUTED))
            line.addView(texts)
            return line
        }
        fun pill(key: String, def: Boolean): SwitchMaterial =
            SwitchMaterial(this).apply {
                isChecked = sp.getBoolean(key, def)
                LainUi.styleOption(this)
                setOnCheckedChangeListener { _, checked ->
                    sp.edit().putBoolean(key, checked).apply()
                    LainSounds.play(this@SoundEffectsActivity, if (checked) "toggle_on" else "toggle_off")
                }
            }

        root.addView(TextView(this).apply {
            text = "←"; textSize = 24f; setTextColor(LainUi.TEXT)
            gravity = Gravity.CENTER
            background = LainUi.round(this@SoundEffectsActivity, LainUi.CARD_INNER, 999)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { bottomMargin = dp(12) }
            isClickable = true
            LainUi.press(this)
            setOnClickListener {
                LainSounds.play(this@SoundEffectsActivity, "navigation")
                finish()
            }
        })
        root.addView(text("Sound effects", 32f, LainUi.TEXT, true))
        root.addView(text("Retro 8-bit chiptunes and volume controls", 14.5f, LainUi.MUTED))

        // Sound pack picker card
        root.addView(text("Sound pack", 14f, LainUi.ACCENT, true).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(22); bottomMargin = dp(8) }
        })
        val currentPack = LainSounds.currentPack(this)
        val packRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            Triple(LainSounds.PACK_RETRO, "Retro 8-bit", "Arcade blips & coin chimes"),
            Triple(LainSounds.PACK_SOFT, "Soft synth", "Gentle rounded tones")
        ).forEachIndexed { idx, (value, label, sub) ->
            val selected = currentPack == value
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(24).toFloat()
                    setColor(if (selected) LainUi.LIME else LainUi.CARD)
                    setStroke(dp(if (selected) 2 else 1), if (selected) LainUi.BLUE else LainUi.STROKE)
                }
                setPadding(dp(16), dp(14), dp(16), dp(14))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) leftMargin = dp(10)
                }
                isClickable = true
                LainUi.press(this)
                setOnClickListener {
                    LainSounds.setPack(this@SoundEffectsActivity, value)
                    LainSounds.play(this@SoundEffectsActivity, "success", preview = true)
                    recreate()
                }
            }
            chip.addView(text(if (selected) "$label ✓" else label, 15.5f,
                if (selected) LainUi.ON_LIME else LainUi.TEXT, true))
            chip.addView(text(sub, 12f,
                if (selected) LainUi.ON_LIME else LainUi.MUTED).apply {
                alpha = if (selected) 0.85f else 1f
                setPadding(0, dp(3), 0, 0)
            })
            packRow.addView(chip)
        }
        root.addView(packRow)

        val mainCard = card().apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }
        val master = row("♫", "Sound effects", "Play audio feedback across LainBox")
        master.addView(pill("sound_enabled", true))
        mainCard.addView(master)
        mainCard.addView(divider())
        val volLabel = text("", 13.5f, LainUi.TEXT, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(6))
        }
        val slider = Slider(this).apply {
            valueFrom = 0f; valueTo = 100f; stepSize = 5f
            value = sp.getInt("sound_volume", 75).toFloat()
            trackHeight = dp(12); thumbRadius = dp(14)
            trackActiveTintList = ColorStateList.valueOf(LainUi.BLUE)
            trackInactiveTintList = ColorStateList.valueOf(LainUi.CARD_INNER)
            thumbTintList = ColorStateList.valueOf(LainUi.LIME)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(16); rightMargin = dp(16); topMargin = dp(8) }
            addOnChangeListener { _, v, fromUser ->
                volLabel.text = "${v.toInt()}% volume"
                sp.edit().putInt("sound_volume", v.toInt()).apply()
                if (fromUser) LainSounds.play(this@SoundEffectsActivity, "volume_adjust", preview = true)
            }
        }
        volLabel.text = "${slider.value.toInt()}% volume"
        mainCard.addView(slider)
        mainCard.addView(volLabel)
        mainCard.addView(divider())
        val quiet = row("☾", "Respect silent mode", "Mute during silent, vibrate, or DND")
        quiet.addView(pill("sound_respect_silent", true))
        mainCard.addView(quiet)
        root.addView(mainCard)

        root.addView(text("Per action", 14f, LainUi.ACCENT, true).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(24); bottomMargin = dp(8) }
        })
        val actionsCard = card()
        val glyphs = mapOf(
            "tap" to "◉",
            "toggle_on" to "▲",
            "toggle_off" to "▼",
            "navigation" to "»",
            "launch" to "✦",
            "success" to "✓",
            "error" to "!",
            "delete" to "×",
            "volume_adjust" to "≡"
        )
        LainSounds.ACTIONS.forEachIndexed { i, (key, label) ->
            val r = row(glyphs[key] ?: "♪", label, "Tap row to preview sound")
            r.addView(pill("sound_$key", true))
            r.isClickable = true
            LainUi.press(r)
            r.setOnClickListener {
                LainSounds.play(this, key, preview = true)
            }
            actionsCard.addView(r)
            if (i < LainSounds.ACTIONS.size - 1) actionsCard.addView(divider())
        }
        root.addView(actionsCard)

        val scroll = ScrollView(this).apply {
            background = LainUi.screenBackground(this@SoundEffectsActivity)
            addView(root)
        }
        setContentView(scroll)
    }
}
