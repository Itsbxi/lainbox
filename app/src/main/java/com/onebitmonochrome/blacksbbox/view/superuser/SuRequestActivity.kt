package com.onebitmonochrome.blacksbbox.view.superuser

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.button.MaterialButton
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import top.niunaijun.blackbox.core.xposed.SuGrantPolicy
import top.niunaijun.blackbox.core.xposed.VirtualRootManager

class SuRequestActivity : BaseActivity() {
    private var requestId: String? = null
    private var timer: CountDownTimer? = null
    private var answered = false
    private var dialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val command = intent.getStringExtra(EXTRA_COMMAND).orEmpty().take(MAX_COMMAND_LENGTH)
        if (requestId.isNullOrEmpty() || packageName.isEmpty()) {
            finish()
            return
        }

        LainUi.apply(this)
        LainSounds.init(this)
        val dp = { v: Int -> LainUi.dp(this, v) }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(18))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = LainUi.heroDrawable(this@SuRequestActivity)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val headerLeft = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerLeft.addView(TextView(this).apply {
            text = "SU REQUEST"
            textSize = 10.5f
            letterSpacing = 0.06f
            typeface = LainUi.monoFont(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            setTextColor(LainUi.ON_LIME)
            background = LainUi.round(context, LainUi.LIME, 999)
            setPadding(dp(10), dp(3), dp(10), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        headerLeft.addView(TextView(this).apply {
            text = packageName
            textSize = 16.5f
            setTextColor(Color.WHITE)
            typeface = LainUi.font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, 0)
        })
        headerRow.addView(headerLeft)

        val timerBadge = TextView(this).apply {
            text = "30s"
            textSize = 12f
            typeface = LainUi.monoFont(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = LainUi.round(context, Color.argb(68, 255, 255, 255), 999)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        headerRow.addView(timerBadge)
        content.addView(headerRow)

        val cmdBox = TextView(this).apply {
            text = command.ifBlank { "su" }
            textSize = 13f
            setTextColor(LainUi.TEXT)
            typeface = LainUi.monoFont(context) ?: Typeface.MONOSPACE
            background = OrionChrome.orionCardDrawable(context, OrionChrome.CardRole.INDIGO_SOFT, 18)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(10)
            }
        }
        content.addView(cmdBox)

        val options = listOf(
            Triple("Deny", SuGrantPolicy.DENY, 0),
            Triple("Allow once", SuGrantPolicy.ONCE, 0),
            Triple("Allow 5 minutes", SuGrantPolicy.MINUTES, 5),
            Triple("Allow 15 minutes", SuGrantPolicy.MINUTES, 15),
            Triple("Allow 60 minutes", SuGrantPolicy.MINUTES, 60),
            Triple("Always allow", SuGrantPolicy.ALWAYS, 0)
        )
        options.forEach { (label, policy, minutes) ->
            val btn = MaterialButton(this).apply {
                text = label
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener { respond(policy, minutes) }
            }
            OrionChrome.stylePillButton(
                btn,
                primaryLime = policy == SuGrantPolicy.ALWAYS,
                danger = policy == SuGrantPolicy.DENY
            )
            content.addView(btn)
        }

        dialog = AlertDialog.Builder(this)
            .setView(content)
            .setOnCancelListener { respond(SuGrantPolicy.DENY, 0) }
            .setCancelable(true)
            .create()
        dialog?.show()
        dialog?.let { OrionChrome.styleAlertDialog(it) }

        timer = object : CountDownTimer(VirtualRootManager.SU_PROMPT_TIMEOUT_MILLIS, 1_000L) {
            override fun onTick(millisUntilFinished: Long) {
                timerBadge.text = "${millisUntilFinished / 1_000L}s"
            }

            override fun onFinish() {
                respond(SuGrantPolicy.DENY, 0)
            }
        }.start()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    private fun respond(policy: SuGrantPolicy, durationMinutes: Int) {
        if (answered) return
        answered = true
        timer?.cancel()
        LainSounds.play(this, if (policy == SuGrantPolicy.DENY) "delete" else "success")
        try {
            VirtualRootManager.resolveSuRequest(
                requestId ?: return,
                policy,
                durationMinutes
            )
        } catch (e: RuntimeException) {
            LainSounds.play(this, "error")
            Toast.makeText(this, "Could not save su decision: ${e.message}", Toast.LENGTH_LONG).show()
        }
        dialog?.dismiss()
        finish()
    }

    companion object {
        const val EXTRA_REQUEST_ID = "requestId"
        const val EXTRA_PACKAGE_NAME = "packageName"
        const val EXTRA_COMMAND = "command"
        private const val MAX_COMMAND_LENGTH = 180
    }
}
