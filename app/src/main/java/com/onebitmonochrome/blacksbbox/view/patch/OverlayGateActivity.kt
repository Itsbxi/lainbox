package com.onebitmonochrome.blacksbbox.view.patch

import android.app.NotificationManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.ui.MorphingLoaderView
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.patch.PatchEngineUpdater
import kotlin.math.abs

/**
 * Overlay launch-gate popup styled with Orion Electric Indigo & Acid Lime card chrome.
 */
class OverlayGateActivity : BaseActivity() {

    private var pkg: String = ""
    private var userId: Int = 0
    private var dialog: AlertDialog? = null
    private var messageView: TextView? = null
    private var percentBadge: TextView? = null
    private var progressBar: ProgressBar? = null
    private var state: String = "building"
    private var cachedLabel: String? = null
    @Volatile private var checking = false
    private var doneSeenAt = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val poll = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) return
            updateProgress()
            if (state == "building") checkState()
            handler.postDelayed(this, 750L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LainUi.apply(this)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        pkg = intent?.getStringExtra("pkg") ?: ""
        userId = intent?.getIntExtra("userId", 0) ?: 0
        val mode = intent?.getStringExtra("mode") ?: "building"
        if (pkg.isEmpty()) {
            finish()
            return
        }
        cancelNotification()
        doneSeenAt = 0L
        state = when (mode) {
            "finished" -> "ready"
            "failed" -> "failed"
            else -> "building"
        }
        showDialog()
        try {
            LainSounds.play(
                this,
                if (state == "ready") "success" else if (state == "failed") "error" else "tap"
            )
        } catch (_: Throwable) {
        }
        handler.removeCallbacks(poll)
        if (state == "building") {
            ensureBuild()
            handler.post(poll)
        }
    }

    private fun appLabel(): String {
        cachedLabel?.let { return it }
        val label = try {
            val info = BlackBoxCore.getBPackageManager()
                .getApplicationInfo(pkg, 0, userId)
            if (info != null) {
                packageManager.getApplicationLabel(info).toString()
            } else pkg
        } catch (_: Throwable) {
            pkg
        }
        cachedLabel = label
        return label
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun showDialog() {
        dialog?.dismiss()
        LainUi.apply(this)
        val label = appLabel()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(8))
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = LainUi.heroDrawable(this@OverlayGateActivity)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val heroTexts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val badgeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        badgeRow.addView(TextView(this).apply {
            text = when (state) {
                "ready" -> "READY"
                "failed" -> "FAILED"
                else -> "OVERLAY GATE"
            }
            textSize = 10.5f
            letterSpacing = 0.06f
            typeface = LainUi.monoFont(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            setTextColor(if (state == "failed") Color.WHITE else LainUi.ON_LIME)
            background = LainUi.round(
                context,
                if (state == "failed") Color.rgb(186, 26, 26) else LainUi.LIME,
                999
            )
            setPadding(dp(10), dp(3), dp(10), dp(3))
        })
        val pct = TextView(this).apply {
            text = if (state == "ready") "100%" else if (state == "failed") "ERR" else "0%"
            textSize = 10.5f
            typeface = LainUi.monoFont(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = LainUi.round(context, Color.argb(65, 255, 255, 255), 999)
            setPadding(dp(10), dp(3), dp(10), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
        }
        percentBadge = pct
        badgeRow.addView(pct)
        heroTexts.addView(badgeRow)
        heroTexts.addView(TextView(this).apply {
            text = when (state) {
                "ready" -> "Overlay finished"
                "failed" -> "Overlay build failed"
                else -> "Building overlay…"
            }
            textSize = 19f
            setTextColor(Color.WHITE)
            typeface = LainUi.font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, 0)
        })
        hero.addView(heroTexts)
        if (state == "building") {
            hero.addView(MorphingLoaderView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                    marginStart = dp(8)
                }
            })
        }
        layout.addView(hero)

        val msg = TextView(this).apply {
            textSize = 14.5f
            setTextColor(LainUi.TEXT)
            typeface = LainUi.font(context)
            background = OrionChrome.orionCardDrawable(
                context,
                if (state == "ready") OrionChrome.CardRole.LIME_SOFT else OrionChrome.CardRole.INDIGO_SOFT,
                18
            )
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        messageView = msg
        layout.addView(msg)

        val bar = ProgressBar(
            this, null, android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            isIndeterminate = false
            progressTintList = ColorStateList.valueOf(LainUi.BLUE)
            progressBackgroundTintList = ColorStateList.valueOf(LainUi.CARD_INNER)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(10)
            ).apply { topMargin = dp(12) }
        }
        progressBar = bar
        layout.addView(bar)

        val builder = AlertDialog.Builder(this)
            .setView(layout)
            .setCancelable(false)
        when (state) {
            "ready" -> {
                messageView?.text = "$label is patched and ready to launch."
                progressBar?.progress = 100
                builder.setPositiveButton("▶ Launch now") { _, _ ->
                    LainSounds.play(this, "launch")
                    launchNow()
                }
                builder.setNegativeButton("Close") { _, _ ->
                    LainSounds.play(this, "tap")
                    finish()
                }
            }
            "failed" -> {
                messageView?.text =
                    "The overlay for $label didn't finish, so it " +
                        "can't open yet. Check the Patch screen log, " +
                        "then retry."
                progressBar?.visibility = View.GONE
                builder.setPositiveButton("Retry build") { _, _ ->
                    LainSounds.play(this, "tap")
                    state = "building"
                    doneSeenAt = 0L
                    showDialog()
                    ensureBuild()
                    handler.removeCallbacks(poll)
                    handler.post(poll)
                }
                builder.setNegativeButton("Close") { _, _ ->
                    LainSounds.play(this, "tap")
                    finish()
                }
            }
            else -> {
                messageView?.text =
                    "$label can't open yet — its overlay is still " +
                        "building. It will be ready to launch when " +
                        "this reaches 100%."
                builder.setNegativeButton("Close") { _, _ ->
                    LainSounds.play(this, "tap")
                    finish()
                }
                builder.setNeutralButton("Cancel build") { _, _ ->
                    LainSounds.play(this, "delete")
                    try {
                        PatchEngineUpdater.engine(this)
                            .requestCancelBuild()
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        val dlg = builder.create()
        dialog = dlg
        dlg.show()
        OrionChrome.styleAlertDialog(dlg, isError = state == "failed")
        if (state == "building") updateProgress()
    }

    private fun updateProgress() {
        if (state != "building") return
        try {
            val progress = PatchEngineUpdater.engine(this)
                .overlayGateProgress(userId, pkg)
            progressBar?.progress = progress.percent
            percentBadge?.text = "${progress.percent}%"
            val phase = progress.phase.ifEmpty { "Building overlay" }
            messageView?.text =
                "${appLabel()} can't open yet — overlay " +
                    "${progress.percent}% · $phase"
            when (progress.state) {
                "done" -> {
                    if (doneSeenAt == 0L) {
                        doneSeenAt = System.currentTimeMillis()
                        checkState()
                    } else if (System.currentTimeMillis() -
                        doneSeenAt > 2500L
                    ) {
                        transition("ready")
                    }
                }
                "failed", "cancelled" -> checkState()
                else -> if (progress.percent < 100) doneSeenAt = 0L
            }
        } catch (_: Throwable) {
        }
    }

    private fun transition(next: String) {
        if (isFinishing || isDestroyed || state == next) return
        state = next
        handler.removeCallbacks(poll)
        cancelNotification()
        showDialog()
        try {
            LainSounds.play(
                this,
                if (next == "ready") "success" else "error"
            )
        } catch (_: Throwable) {
        }
    }

    private fun ensureBuild() {
        Thread {
            try {
                val info = BlackBoxCore.getBPackageManager()
                    .getApplicationInfo(pkg, 0, userId)
                if (info != null) {
                    PatchEngineUpdater.engine(this)
                        .overlayGateState(
                            info, pkg, userId, this, true
                        )
                }
            } catch (_: Throwable) {
            }
        }.apply { isDaemon = true }.start()
    }

    private fun checkState() {
        if (checking || state != "building") return
        checking = true
        Thread {
            val next = try {
                val info = BlackBoxCore.getBPackageManager()
                    .getApplicationInfo(pkg, 0, userId)
                if (info == null) "ready" else {
                    PatchEngineUpdater.engine(this)
                        .overlayGateState(
                            info, pkg, userId, this, false
                        )
                }
            } catch (_: Throwable) {
                "building"
            }
            checking = false
            if (next == "needed") ensureBuild()
            if (next == "ready" || next == "failed") {
                handler.post { transition(next) }
            }
        }.apply { isDaemon = true }.start()
    }

    private fun launchNow() {
        val pending = BlackBoxCore.takePendingGateLaunch(pkg, userId)
        Thread {
            try {
                if (pending != null) {
                    BlackBoxCore.get().startActivity(pending, userId)
                } else {
                    BlackBoxCore.get().launchApk(pkg, userId)
                }
            } catch (_: Throwable) {
            }
        }.apply { isDaemon = true }.start()
        finish()
    }

    private fun cancelNotification() {
        try {
            val nm = getSystemService(
                NotificationManager::class.java
            )
            nm?.cancel(
                4200 + abs(("$userId:$pkg").hashCode() % 1000)
            )
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(poll)
        dialog?.dismiss()
        super.onDestroy()
    }
}
