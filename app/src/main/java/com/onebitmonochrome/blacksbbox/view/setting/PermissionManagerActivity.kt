package com.onebitmonochrome.blacksbbox.view.setting

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.env.ClonePermissions

/**
 * Permission Manager: pick a clone, toggle its virtual permissions.
 * An explicit toggle overrides the auto-grant defaults inside the clone;
 * real hardware access still needs LainBox's own host permission.
 */
class PermissionManagerActivity : BaseActivity() {

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, PermissionManagerActivity::class.java))
        }

        fun start(context: Context, userId: Int, pkg: String, name: String?) {
            context.startActivity(Intent(context, PermissionManagerActivity::class.java).apply {
                putExtra("userId", userId)
                putExtra("pkg", pkg)
                putExtra("name", name ?: pkg)
            })
        }
    }

    private lateinit var content: LinearLayout
    private fun dp(v: Int) = LainUi.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LainUi.apply(this)
        LainSounds.init(this)
        val scroll = ScrollView(this).apply {
            background = LainUi.screenBackground(this@PermissionManagerActivity)
            isFillViewport = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(36), dp(20), dp(36))
        }
        scroll.addView(content)
        setContentView(scroll)
        val pkg = intent.getStringExtra("pkg")
        if (pkg != null) {
            showToggles(intent.getIntExtra("userId", 0), pkg,
                intent.getStringExtra("name") ?: pkg, fromList = false)
        } else {
            showCloneList()
        }
    }

    private fun text(t: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            val f = LainUi.font(this@PermissionManagerActivity)
            typeface = if (bold && f != null) Typeface.create(f, Typeface.BOLD) else f ?: typeface
        }

    private fun header(title: String, sub: String) {
        content.addView(text(title, 28f, LainUi.TEXT, true))
        content.addView(text(sub, 14f, LainUi.MUTED).apply {
            setPadding(0, dp(8), 0, dp(6))
        })
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(26).toFloat()
            setColor(LainUi.CARD_INNER)
            setStroke(dp(1), LainUi.STROKE)
        }
        setPadding(dp(16), dp(8), dp(16), dp(8))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
    }

    private fun showCloneList() {
        content.removeAllViews()
        header("Permissions",
            "Choose a clone to manage its permissions. Toggles apply inside that clone only.")
        val card = card()
        var any = false
        try {
            for (user in BlackBoxCore.get().users) {
                val apps = try {
                    BlackBoxCore.get().getInstalledApplications(0, user.id)
                } catch (_: Throwable) { null } ?: continue
                for (app in apps) {
                    any = true
                    val label = try {
                        app.loadLabel(packageManager).toString()
                    } catch (_: Throwable) { app.packageName }
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(4), dp(12), dp(4), dp(12))
                        isClickable = true; isFocusable = true
                        setOnClickListener {
                            LainSounds.play(this@PermissionManagerActivity, "navigation")
                            showToggles(user.id, app.packageName, label, fromList = true)
                        }
                    }
                    row.addView(text(label, 16f, LainUi.TEXT, true))
                    row.addView(text("${app.packageName} · User ${user.id}",
                        12.5f, LainUi.MUTED))
                    LainUi.press(row)
                    card.addView(row)
                }
            }
        } catch (_: Throwable) { }
        if (!any) {
            card.addView(text("No clones yet. Clone an app first.",
                15f, LainUi.MUTED).apply { setPadding(dp(4), dp(14), dp(4), dp(14)) })
        }
        content.addView(card)
        LainUi.enter(content, 0L)
    }

    private fun showToggles(userId: Int, pkg: String, name: String, fromList: Boolean) {
        content.removeAllViews()
        if (fromList) {
            content.addView(text("‹  All clones", 15f, LainUi.ACCENT, true).apply {
                setPadding(0, 0, 0, dp(14))
                isClickable = true; isFocusable = true
                setOnClickListener { showCloneList() }
            })
        }
        header(name, "$pkg · User $userId\nOff = clone sees the permission denied. " +
            "Camera/mic/location also need LainBox's own permission on the phone.")
        val card = card()
        for (group in ClonePermissions.GROUPS) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(56)
                setPadding(dp(4), dp(6), dp(4), dp(6))
            }
            row.addView(text(group[0], 16f, LainUi.TEXT).apply {
                layoutParams = LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val sw = SwitchCompat(this).apply {
                isChecked = ClonePermissions.groupShownOn(userId, pkg, group)
                contentDescription = group[0]
                setOnCheckedChangeListener { _, checked ->
                    ClonePermissions.setGroup(userId, pkg, group, checked)
                    LainSounds.play(this@PermissionManagerActivity,
                        if (checked) "toggle_on" else "toggle_off")
                }
            }
            LainUi.styleXmlTree(this, sw)
            row.addView(sw)
            card.addView(row)
        }
        content.addView(card)
        LainUi.enter(content, 0L)
    }
}
