package com.onebitmonochrome.blacksbbox.view.setting

import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.Build
import androidx.core.content.FileProvider
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.ListPreference
import androidx.preference.SwitchPreferenceCompat
import top.niunaijun.blackbox.BlackBoxCore
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.AppFreezeManager
import com.onebitmonochrome.blacksbbox.app.AppManager
import com.onebitmonochrome.blacksbbox.util.Motion
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.gms.GmsManagerActivity
import com.onebitmonochrome.blacksbbox.view.gms.MicroGManagerActivity
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingFragment : PreferenceFragmentCompat() {

    private val vpnPermissionResult =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val vpnPref =
                        findPreference<SwitchPreferenceCompat>("use_vpn_network")
                                ?: return@registerForActivityResult
                if (result.resultCode == android.app.Activity.RESULT_OK) {
                    AppManager.mBlackBoxLoader.invalidUseVpnNetwork(true)
                    vpnPref.isChecked = true
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "success")
                    toast(R.string.restart_module)
                } else {
                    AppManager.mBlackBoxLoader.invalidUseVpnNetwork(false)
                    vpnPref.isChecked = false
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
                    toast("VPN permission denied")
                }
            }

    // ---- Orion bento settings hub (Electric Indigo & Acid Lime cards, drag to reorder) ----
    private val hubDefault = listOf("look_feel", "permission_manager", "use_vpn_network", "gms_manager", "microg_manager", "send_logs", "about_owner", "all")
    private fun hubOrder(): MutableList<String> {
        val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
        val saved = sp.getString("settings_hub_order", null)
            ?.split(",")?.filter { it in hubDefault }?.toMutableList()
        return if (saved != null) (saved + hubDefault.filter { it !in saved }).toMutableList() else hubDefault.toMutableList()
    }

    override fun onCreateView(inflater: android.view.LayoutInflater, container: android.view.ViewGroup?, savedInstanceState: Bundle?): android.view.View {
        val list = super.onCreateView(inflater, container, savedInstanceState)
        val ctx = requireContext()
        val ui = com.onebitmonochrome.blacksbbox.view.patch.LainUi
        val chrome = com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
        ui.apply(ctx)
        fun dp(v: Int) = ui.dp(ctx, v)

        val root = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
        val scroll = android.widget.ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
        }
        val col = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(18))
        }

        // Section header + Reset pill
        val head = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(2), dp(4))
        }
        val headTexts = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        headTexts.addView(android.widget.TextView(ctx).apply {
            text = "Quick Controls"
            textSize = 18f
            setTextColor(ui.TEXT)
            typeface = ui.font(ctx)?.let {
                android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
            } ?: android.graphics.Typeface.DEFAULT_BOLD
        })
        headTexts.addView(android.widget.TextView(ctx).apply {
            text = "Long-press any Orion card to reorder"
            textSize = 12.5f
            setTextColor(ui.MUTED)
            typeface = ui.font(ctx)
        })
        head.addView(headTexts)

        val resetBtn = android.widget.TextView(ctx).apply {
            text = "Reset"
            textSize = 13f
            setTextColor(ui.TEXT)
            gravity = android.view.Gravity.CENTER
            typeface = ui.font(ctx)?.let {
                android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
            } ?: android.graphics.Typeface.DEFAULT_BOLD
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(ui.CARD_INNER)
                setStroke(dp(1), ui.STROKE)
            }
            minimumHeight = dp(48)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            isClickable = true
            isFocusable = true
            ui.press(this)
            setOnClickListener {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(ctx, "tap")
                PreferenceManager.getDefaultSharedPreferences(ctx).edit()
                    .remove("settings_hub_order").apply()
                activity?.recreate()
            }
        }
        head.addView(resetBtn)
        col.addView(head)

        val grid = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        col.addView(grid)

        val meta = mapOf(
            "look_feel" to arrayOf("◉", "Look & feel", "Theme, font & audio"),
            "permission_manager" to arrayOf("⛨", "Permissions", "Per-clone toggles"),
            "use_vpn_network" to arrayOf("◎", "Network", "Cloned VPN real TUN"),
            "gms_manager" to arrayOf("⬢", "Google services", "GMS manager"),
            "microg_manager" to arrayOf("⬡", "microG", "Latest microG core"),
            "send_logs" to arrayOf("♫", "Send logs", "Share debug logs"),
            "about_owner" to arrayOf("✿", "About", "Itsbxi on GitHub"),
            "all" to arrayOf("▦", "All settings", "Open full list")
        )
        var showList: () -> Unit = {}

        fun roleForCard(key: String): com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole =
            when (key) {
                "look_feel" -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO
                "all" -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.LIME_SOFT
                "permission_manager", "use_vpn_network", "send_logs" ->
                    com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO_SOFT
                else -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.SURFACE
            }

        fun buildGrid() {
            grid.removeAllViews()
            val order = hubOrder()
            var i = 0
            while (i < order.size) {
                val row = android.widget.LinearLayout(ctx).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    layoutParams = android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                }
                for (j in 0..1) {
                    if (i + j >= order.size) break
                    val key = order[i + j]
                    val m = meta[key]!!
                    val role = roleForCard(key)
                    val isIndigo = role == com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO
                    val isLime = role == com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.LIME_SOFT
                    val titleColor = when {
                        isIndigo -> android.graphics.Color.WHITE
                        isLime && !ui.isDark -> ui.ON_LIME
                        isLime && ui.isDark -> ui.LIME
                        else -> ui.TEXT
                    }
                    val subColor = when {
                        isIndigo -> android.graphics.Color.argb(220, 255, 255, 255)
                        isLime && !ui.isDark -> android.graphics.Color.argb(200, 26, 40, 0)
                        else -> ui.MUTED
                    }
                    val badgeBg = when {
                        isIndigo -> ui.LIME
                        isLime -> ui.BLUE
                        role == com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO_SOFT -> ui.BLUE
                        else -> ui.LIME
                    }
                    val badgeIconColor = when {
                        isIndigo -> ui.ON_LIME
                        isLime -> android.graphics.Color.WHITE
                        role == com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO_SOFT -> android.graphics.Color.WHITE
                        else -> ui.ON_LIME
                    }

                    val card = android.widget.LinearLayout(ctx).apply {
                        orientation = android.widget.LinearLayout.VERTICAL
                        background = chrome.orionCardDrawable(ctx, role, radiusDp = 26, animated = true)
                        setPadding(dp(18), dp(18), dp(18), dp(18))
                        minimumHeight = dp(if (key == "look_feel") 176 else 132)
                        layoutParams = android.widget.LinearLayout.LayoutParams(
                            0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ).apply {
                            if (j == 1) leftMargin = dp(10)
                        }
                        isClickable = true
                        isFocusable = true
                        isLongClickable = true
                        tag = key
                    }

                    val topRow = android.widget.LinearLayout(ctx).apply {
                        orientation = android.widget.LinearLayout.HORIZONTAL
                        gravity = android.view.Gravity.CENTER_VERTICAL
                    }
                    topRow.addView(android.widget.TextView(ctx).apply {
                        text = m[0]
                        textSize = 19f
                        gravity = android.view.Gravity.CENTER
                        setTextColor(badgeIconColor)
                        background = com.onebitmonochrome.blacksbbox.view.ui.SquircleDrawable(
                            badgeBg,
                            if (isIndigo) 4 else 7,
                            ui.prefBool(ctx, "smooth_motion", true) && !ui.prefBool(ctx, "disable_animations", false)
                        )
                        layoutParams = android.widget.LinearLayout.LayoutParams(dp(44), dp(44))
                    })
                    if (isIndigo || isLime) {
                        topRow.addView(android.widget.Space(ctx).apply {
                            layoutParams = android.widget.LinearLayout.LayoutParams(0, 0, 1f)
                        })
                        topRow.addView(android.widget.TextView(ctx).apply {
                            text = if (isIndigo) "ORION" else "ALL"
                            textSize = 9.5f
                            letterSpacing = 0.06f
                            typeface = ui.monoFont(ctx)?.let {
                                android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
                            } ?: android.graphics.Typeface.DEFAULT_BOLD
                            setTextColor(if (isIndigo) ui.ON_LIME else android.graphics.Color.WHITE)
                            background = ui.round(ctx, if (isIndigo) ui.LIME else ui.BLUE, 999)
                            setPadding(dp(8), dp(3), dp(8), dp(3))
                        })
                    }
                    card.addView(topRow)

                    card.addView(android.widget.TextView(ctx).apply {
                        text = m[1]
                        textSize = 20f
                        setTextColor(titleColor)
                        typeface = ui.font(ctx)?.let {
                            android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
                        } ?: android.graphics.Typeface.DEFAULT_BOLD
                        setPadding(0, dp(18), 0, 0)
                    })
                    card.addView(android.widget.TextView(ctx).apply {
                        text = m[2]
                        textSize = 12.5f
                        setTextColor(subColor)
                        typeface = ui.font(ctx)
                        setPadding(0, dp(2), 0, 0)
                    })

                    if (key == "look_feel") {
                        val circles = android.widget.LinearLayout(ctx).apply {
                            orientation = android.widget.LinearLayout.HORIZONTAL
                            gravity = android.view.Gravity.CENTER_VERTICAL
                            setPadding(0, dp(10), 0, 0)
                        }
                        intArrayOf(ui.LIME, ui.BLUE, android.graphics.Color.WHITE).forEachIndexed { ci, c ->
                            circles.addView(android.view.View(ctx).apply {
                                background = android.graphics.drawable.GradientDrawable().apply {
                                    shape = android.graphics.drawable.GradientDrawable.OVAL
                                    setColor(c)
                                    setStroke(dp(2), ui.BLUE)
                                }
                                layoutParams = android.widget.LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                                    if (ci > 0) leftMargin = -dp(6)
                                }
                            })
                        }
                        circles.addView(android.widget.TextView(ctx).apply {
                            text = "Indigo · Lime"
                            textSize = 11.5f
                            setTextColor(android.graphics.Color.WHITE)
                            typeface = ui.monoFont(ctx) ?: ui.font(ctx)
                            setPadding(dp(8), 0, 0, 0)
                        })
                        card.addView(circles)
                    }

                    ui.press(card)
                    card.setOnClickListener {
                        if (key == "all") {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(ctx, "navigation")
                            showList()
                        } else {
                            findPreference<Preference>(key)?.let { p ->
                                if (p is SwitchPreferenceCompat) {
                                    val target = !p.isChecked
                                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                                        ctx, if (target) "toggle_on" else "toggle_off"
                                    )
                                    if (p.onPreferenceChangeListener?.onPreferenceChange(p, target) != false) {
                                        p.isChecked = target
                                    }
                                } else {
                                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(ctx, "navigation")
                                    p.onPreferenceClickListener?.onPreferenceClick(p)
                                }
                            }
                        }
                    }
                    card.setOnLongClickListener { v ->
                        v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(ctx, "tap")
                        v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(200L)
                            .setInterpolator(ui.spring).start()
                        if (Build.VERSION.SDK_INT >= 24) {
                            v.startDragAndDrop(
                                android.content.ClipData.newPlainText("hub", key),
                                android.view.View.DragShadowBuilder(v), key, 0
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            v.startDrag(
                                android.content.ClipData.newPlainText("hub", key),
                                android.view.View.DragShadowBuilder(v), key, 0
                            )
                        }
                        true
                    }
                    card.setOnDragListener { v, e ->
                        when (e.action) {
                            android.view.DragEvent.ACTION_DROP -> {
                                val dragged = e.localState as? String
                                val target = v.tag as? String
                                if (dragged != null && target != null && dragged != target) {
                                    val o = hubOrder()
                                    o.remove(dragged)
                                    o.add(o.indexOf(target), dragged)
                                    PreferenceManager.getDefaultSharedPreferences(ctx).edit()
                                        .putString("settings_hub_order", o.joinToString(",")).apply()
                                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(ctx, "success")
                                    buildGrid()
                                }
                                true
                            }
                            else -> true
                        }
                    }
                    row.addView(card)
                    ui.enter(card, (i + j) * 45L)
                }
                grid.addView(row)
                i += 2
            }
        }
        buildGrid()
        scroll.addView(col)

        val listWrap = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            visibility = android.view.View.GONE
        }
        val backRowBar = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(6))
        }
        val backRow = android.widget.TextView(ctx).apply {
            text = "‹  Cards"
            textSize = 14f
            setTextColor(ui.ON_LIME)
            typeface = ui.font(ctx)?.let {
                android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
            } ?: android.graphics.Typeface.DEFAULT_BOLD
            background = ui.round(ctx, ui.LIME, 999)
            gravity = android.view.Gravity.CENTER
            minimumHeight = dp(48)
            setPadding(dp(16), dp(8), dp(18), dp(8))
            isClickable = true
            isFocusable = true
            ui.press(this)
            setOnClickListener {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(ctx, "navigation")
                listWrap.visibility = android.view.View.GONE
                scroll.visibility = android.view.View.VISIBLE
            }
        }
        backRowBar.addView(backRow)
        backRowBar.addView(android.widget.TextView(ctx).apply {
            text = "All Preferences"
            textSize = 16.5f
            setTextColor(ui.TEXT)
            typeface = ui.font(ctx)?.let {
                android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
            } ?: android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(12), 0, 0, 0)
        })
        listWrap.addView(backRowBar)

        list?.let {
            it.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            listWrap.addView(it, android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ))
        }
        list?.let { ui.styleXmlTree(ctx, it) }

        listView?.let { rv ->
            rv.setPadding(dp(6), dp(2), dp(6), dp(24))
            rv.clipToPadding = false
            rv.addOnChildAttachStateChangeListener(object :
                androidx.recyclerview.widget.RecyclerView.OnChildAttachStateChangeListener {
                override fun onChildViewAttachedToWindow(child: android.view.View) {
                    try {
                        val pos = rv.getChildAdapterPosition(child)
                        val title = child.findViewById<android.widget.TextView>(android.R.id.title)
                        val summary = child.findViewById<android.widget.TextView>(android.R.id.summary)
                        val isCategory = summary == null &&
                            child.findViewById<android.view.View>(android.R.id.widget_frame) == null
                        if (isCategory) {
                            child.background = null
                            title?.setTextColor(ui.ACCENT)
                            title?.typeface = ui.font(ctx)?.let { f ->
                                android.graphics.Typeface.create(f, android.graphics.Typeface.BOLD)
                            } ?: title?.typeface
                        } else {
                            val role = if (pos % 2 == 0) {
                                com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO_SOFT
                            } else {
                                com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.SURFACE
                            }
                            child.background = chrome.orionCardDrawable(ctx, role, radiusDp = 24, animated = false)
                            title?.setTextColor(ui.TEXT)
                            title?.typeface = ui.font(ctx)?.let { f ->
                                android.graphics.Typeface.create(f, android.graphics.Typeface.BOLD)
                            } ?: title?.typeface
                            summary?.setTextColor(ui.MUTED)
                            summary?.typeface = ui.font(ctx) ?: summary?.typeface
                            (child.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { lp ->
                                lp.setMargins(dp(8), dp(5), dp(8), dp(5))
                                child.layoutParams = lp
                            }
                            child.setPadding(dp(16), dp(14), dp(14), dp(14))
                            chrome.wireSoundOnly(child, "tap")
                        }
                        val frame = child.findViewById<android.view.ViewGroup>(android.R.id.widget_frame)
                        frame?.let { f ->
                            f.visibility = android.view.View.VISIBLE
                            f.layoutParams = f.layoutParams.apply {
                                width = dp(72); height = dp(48)
                            }
                            var sw = f.findViewById<android.view.View>(android.R.id.switch_widget)
                            if (sw == null && pos >= 0) {
                                val pref = (rv.adapter as? androidx.preference.PreferenceGroupAdapter)
                                    ?.getItem(pos) as? SwitchPreferenceCompat
                                if (pref != null) {
                                    val created = androidx.appcompat.widget.SwitchCompat(ctx).apply {
                                        id = android.R.id.switch_widget
                                        isChecked = pref.isChecked
                                        isClickable = false
                                        isFocusable = false
                                    }
                                    f.addView(created, android.widget.FrameLayout.LayoutParams(
                                        dp(64), dp(48), android.view.Gravity.CENTER
                                    ))
                                    sw = created
                                }
                            }
                            // Recycled rows can keep a stale X/check: force the
                            // widget to match its preference on every attach.
                            if (pos >= 0) {
                                val boundPref = (rv.adapter as? androidx.preference.PreferenceGroupAdapter)
                                    ?.getItem(pos) as? SwitchPreferenceCompat
                                val boundSwitch = sw as? android.widget.CompoundButton
                                if (boundPref != null && boundSwitch != null &&
                                    boundSwitch.isChecked != boundPref.isChecked) {
                                    boundSwitch.isChecked = boundPref.isChecked
                                    boundSwitch.jumpDrawablesToCurrentState()
                                }
                            }
                            sw?.let { w ->
                                w.visibility = android.view.View.VISIBLE
                                w.alpha = 1f
                                w.minimumWidth = dp(64)
                                w.minimumHeight = dp(48)
                                w.layoutParams = w.layoutParams.apply {
                                    width = dp(64); height = dp(48)
                                }
                            }
                        }
                        ui.styleXmlTree(ctx, child)
                    } catch (_: Throwable) {}
                }
                override fun onChildViewDetachedFromWindow(child: android.view.View) {}
            })
        }
        showList = {
            scroll.visibility = android.view.View.GONE
            listWrap.visibility = android.view.View.VISIBLE
            ui.enter(listWrap, 0L)
        }
        root.addView(scroll, android.widget.LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(listWrap, android.widget.LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        return root
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.setting, rootKey)
        run {
            val ui = com.onebitmonochrome.blacksbbox.view.patch.LainUi
            val keys = listOf("gms_manager", "microg_manager", "root_hide", "daemon_enable", "use_vpn_network",
                "disable_flag_secure", "look_feel", "host_signing_fallback",
                "freeze_app_instantly", "send_logs", "about_owner")
            keys.forEachIndexed { i, k ->
                try { findPreference<Preference>(k)?.icon = ui.badge(requireContext(), i) } catch (_: Throwable) {}
            }
        }

        initGms()
        initMicroG()
        initLookFeel()
        initPermissionManager()
        initHostSigningFallback()
        initInstantFreezeButton()

        invalidHideState {
            val rootHidePreference: Preference = (findPreference("root_hide")!!)
            val hideRoot = AppManager.mBlackBoxLoader.hideRoot()
            rootHidePreference.setDefaultValue(hideRoot)
            rootHidePreference
        }

        invalidHideState {
            val daemonPreference: Preference = (findPreference("daemon_enable")!!)
            val mDaemonEnable = AppManager.mBlackBoxLoader.daemonEnable()
            daemonPreference.setDefaultValue(mDaemonEnable)
            daemonPreference
        }

        invalidHideState {
            val vpnPreference: SwitchPreferenceCompat = (findPreference("use_vpn_network")!!)
            val mUseVpnNetwork = AppManager.mBlackBoxLoader.useVpnNetwork()
            vpnPreference.setDefaultValue(mUseVpnNetwork)
            vpnPreference.isChecked = mUseVpnNetwork
            vpnPreference
        }

        invalidHideState {
            val disableFlagSecurePreference: Preference = (findPreference("disable_flag_secure")!!)
            val mDisableFlagSecure = AppManager.mBlackBoxLoader.disableFlagSecure()
            disableFlagSecurePreference.setDefaultValue(mDisableFlagSecure)
            disableFlagSecurePreference
        }

        initSendLogs()
        initAboutLinks()
        initAnalytics()
        initFeedback()
    }

    private fun initFeedback() {
        val pref = findPreference<Preference>("send_feedback") ?: return
        pref.setOnPreferenceClickListener {
            val ctx = requireContext()
            val input = android.widget.EditText(ctx).apply {
                hint = "Your message…"
                minLines = 4
                gravity = android.view.Gravity.TOP
                inputType = android.text.InputType.TYPE_CLASS_TEXT or
                        android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                        android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                val pad = (20 * resources.displayMetrics.density).toInt()
                setPadding(pad, pad / 2, pad, pad / 2)
            }
            val dlg = AlertDialog.Builder(ctx)
                .setTitle("Send a message to admin")
                .setMessage("You can send only one message a day. " +
                        "If users together already sent 20 messages today, " +
                        "the server will not receive more until next day.")
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Send") { _, _ ->
                    val text = input.text.toString().trim()
                    if (text.isEmpty()) {
                        toast("Write a message first.")
                    } else {
                        toast("Sending…")
                        com.onebitmonochrome.blacksbbox.util.LainFeedback.send(ctx, text) { ok, msg ->
                            try {
                                com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                                    ctx, if (ok) "success" else "error")
                            } catch (_: Throwable) {}
                            toast(msg)
                        }
                    }
                }
                .create()
            dlg.show()
            try {
                com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg)
            } catch (_: Throwable) {}
            true
        }
    }

    private fun initAnalytics() {
        val pref = findPreference<SwitchPreferenceCompat>("analytics_enabled_v2") ?: return
        // ON by default, including fresh installs: seed the persisted value
        // explicitly so the switch can never render X from an unset default.
        val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
        if (!sp.contains("analytics_enabled_v2")) {
            sp.edit().putBoolean("analytics_enabled_v2", true).apply()
        }
        pref.setDefaultValue(true)
        pref.isChecked = sp.getBoolean("analytics_enabled_v2", true)
        pref.setOnPreferenceChangeListener { _, v ->
            com.onebitmonochrome.blacksbbox.util.LainAnalytics.setEnabled(requireContext(), v == true)
            true
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-sync after view recycling / returning to Settings.
        findPreference<SwitchPreferenceCompat>("analytics_enabled_v2")?.let { pref ->
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            if (!sp.contains("analytics_enabled_v2")) {
                sp.edit().putBoolean("analytics_enabled_v2", true).apply()
            }
            pref.isChecked = sp.getBoolean("analytics_enabled_v2", true)
        }
    }

    private fun initHostSigningFallback() {
        val pref = findPreference<SwitchPreferenceCompat>("host_signing_fallback") ?: return
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            pref.isChecked = sp.getBoolean(pref.key, false)
        } catch (_: Exception) {
        }

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }

            val enable = (newValue == true)
            if (!enable) {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_off")
                toast(R.string.restart_module)
                return@setOnPreferenceChangeListener true
            }

            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
            val dlg = AlertDialog.Builder(requireContext())
                .setTitle(R.string.host_signing_fallback_dialog_title)
                .setMessage(R.string.host_signing_fallback_dialog_message)
                .setPositiveButton(R.string.enable) { _, _ ->
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_on")
                    programmaticChange = true
                    try {
                        pref.isChecked = true
                    } finally {
                        programmaticChange = false
                    }
                    toast(R.string.restart_module)
                }
                .setNegativeButton(R.string.cancel) { _, _ ->
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
                    programmaticChange = true
                    try {
                        pref.isChecked = false
                    } finally {
                        programmaticChange = false
                    }
                }
                .show()
            com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg)

            false
        }
    }

    private fun initInstantFreezeButton() {
        val pref = findPreference<SwitchPreferenceCompat>("freeze_app_instantly") ?: return
        pref.isChecked = AppFreezeManager.isInstantFreezeButtonEnabled()

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }

            val enable = (newValue == true)
            if (!enable) {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_off")
                AppFreezeManager.setInstantFreezeButtonEnabled(false)
                return@setOnPreferenceChangeListener true
            }

            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
            val dlg = AlertDialog.Builder(requireContext())
                    .setTitle(R.string.freeze_app_instantly_dialog_title)
                    .setMessage(R.string.freeze_app_instantly_dialog_message)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_on")
                        AppFreezeManager.setInstantFreezeButtonEnabled(true)
                        programmaticChange = true
                        try {
                            pref.isChecked = true
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .setNegativeButton(R.string.cancel) { _, _ ->
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
                        programmaticChange = true
                        try {
                            pref.isChecked = false
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .show()
            com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg)

            false
        }
    }

    private fun initPermissionManager() {
        val pref = findPreference<Preference>("permission_manager") ?: return
        pref.setOnPreferenceClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
            PermissionManagerActivity.start(requireContext()); true
        }
    }

    private fun initLookFeel() {
        val pref = findPreference<Preference>("look_feel") ?: return
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            val t = sp.getString("ui_theme", "orion_light") ?: "orion_light"
            val p = sp.getString("ui_palette", "orion") ?: "orion"
            pref.summary = "${com.onebitmonochrome.blacksbbox.view.patch.LainUi.themeLabel(t)} · ${com.onebitmonochrome.blacksbbox.view.patch.LainUi.paletteLabel(p)} · shapes, motion and density"
        } catch (_: Exception) { }
        pref.setOnPreferenceClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
            LookFeelActivity.start(requireContext()); true
        }
    }

    @Suppress("unused")
    private fun initThemeMode() {
        val themePref = findPreference<ListPreference>("theme_mode") ?: return
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            val stored = sp.getString("theme_mode", null)
                ?: if (sp.contains("dark_mode")) {
                    if (sp.getBoolean("dark_mode", false)) "dark" else "light"
                } else {
                    "auto"
                }
            themePref.value = stored
        } catch (_: Exception) {
        }

        themePref.setOnPreferenceChangeListener { _, newValue ->
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "success")
            val mode = when (newValue?.toString()) {
                "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            val act = activity
            if (act != null && !act.isFinishing && !act.isDestroyed) {
                if (AppCompatDelegate.getDefaultNightMode() != mode)
                    AppCompatDelegate.setDefaultNightMode(mode)
                else act.recreate()
            }
            true
        }
    }

    private fun initUiTheme() {
        val pref = findPreference<ListPreference>("ui_theme") ?: return
        pref.setOnPreferenceChangeListener { _, newValue ->
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "success")
            val v = newValue?.toString() ?: "material"
            val mode = when (v) {
                "orion_light" -> AppCompatDelegate.MODE_NIGHT_NO
                "orion_dusk", "orion_dark", "orion_oled" ->
                    AppCompatDelegate.MODE_NIGHT_YES
                else -> when (PreferenceManager.getDefaultSharedPreferences(requireContext())
                        .getString("theme_mode", "auto")) {
                    "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                    "light" -> AppCompatDelegate.MODE_NIGHT_NO
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
            }
            val act = activity
            if (act != null && !act.isFinishing && !act.isDestroyed) {
                if (AppCompatDelegate.getDefaultNightMode() != mode)
                    AppCompatDelegate.setDefaultNightMode(mode)
                else act.recreate()
            }
            true
        }
    }

    private fun initGms() {
        val gmsManagerPreference: Preference = (findPreference("gms_manager")!!)
        if (BlackBoxCore.get().isSupportGms) {
            gmsManagerPreference.setOnPreferenceClickListener {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
                GmsManagerActivity.start(requireContext())
                true
            }
        } else {
            gmsManagerPreference.summary = getString(R.string.no_gms)
            gmsManagerPreference.isEnabled = false
        }
    }

    private fun initMicroG() {
        val pref = findPreference<Preference>("microg_manager") ?: return
        pref.setOnPreferenceClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
            MicroGManagerActivity.start(requireContext())
            true
        }
    }

    private fun invalidHideState(block: () -> Preference) {
        val pref = block()
        pref.setOnPreferenceChangeListener { preference, newValue ->
            val tmpHide = (newValue == true)
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                requireContext(), if (tmpHide) "toggle_on" else "toggle_off"
            )
            when (preference.key) {
                "root_hide" -> AppManager.mBlackBoxLoader.invalidHideRoot(tmpHide)
                "daemon_enable" -> AppManager.mBlackBoxLoader.invalidDaemonEnable(tmpHide)
                "use_vpn_network" -> {
                    val enableVpn = tmpHide
                    if (!enableVpn) {
                        AppManager.mBlackBoxLoader.invalidUseVpnNetwork(false)
                        toast(R.string.cloned_vpn_disabled)
                        return@setOnPreferenceChangeListener true
                    }

                    val vpnIntent = VpnService.prepare(requireContext())
                    if (vpnIntent == null) {
                        AppManager.mBlackBoxLoader.invalidUseVpnNetwork(true)
                        toast(R.string.restart_module)
                        return@setOnPreferenceChangeListener true
                    }

                    vpnPermissionResult.launch(vpnIntent)
                    return@setOnPreferenceChangeListener false
                }
                "disable_flag_secure" -> AppManager.mBlackBoxLoader.invalidDisableFlagSecure(tmpHide)
            }

            toast(R.string.restart_module)
            return@setOnPreferenceChangeListener true
        }
    }

    private fun initSendLogs() {
        val sendLogsPreference: Preference? = findPreference("send_logs")
        sendLogsPreference?.setOnPreferenceClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
            it.isEnabled = false
            toast(R.string.share_logs_preparing)
            val appContext = requireContext().applicationContext
            Thread {
                try {
                    val logFile = buildShareableLogFile(appContext)
                    activity?.runOnUiThread {
                        sendLogsPreference.isEnabled = true
                        if (isAdded) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(appContext, "success")
                            shareLogFile(logFile)
                        }
                    }
                } catch (_: Exception) {
                    activity?.runOnUiThread {
                        sendLogsPreference.isEnabled = true
                        if (isAdded) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(appContext, "error")
                            toast(R.string.share_logs_failed)
                        }
                    }
                }
            }.start()
            true
        }
    }

    private fun initAboutLinks() {
        val linkMap = mapOf(
            "about_owner" to "https://github.com/Itsbxi",
            "about_instagram" to "https://www.instagram.com/it3sbxi",
            "about_telegram" to "https://t.me/lainboxchat"
        )
        for ((key, url) in linkMap) {
            findPreference<Preference>(key)?.setOnPreferenceClickListener {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
                openLink(url)
                true
            }
        }
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
            toast(R.string.share_logs_failed)
        }
    }

    private fun buildShareableLogFile(context: android.content.Context): File {
        val outDir = File(context.cacheDir, "shared_logs")
        if (!outDir.exists()) {
            outDir.mkdirs()
        }

        val fileName = "blackbox_log_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.txt"
        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { fos ->
            val header = buildString {
                append("Caption: Manual Log Share from Settings\n\n")
                append(getDeviceInfoString())
                append("\n\n--- LOGCAT ---\n")
            }
            fos.write(header.toByteArray(StandardCharsets.UTF_8))

            val process = Runtime.getRuntime().exec("logcat -d -v threadtime")
            process.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val len = input.read(buffer)
                    if (len <= 0) break
                    fos.write(buffer, 0, len)
                }
            }
            process.waitFor()
        }
        return outFile
    }

    private fun shareLogFile(file: File) {
        val context = requireContext()
        val authority = context.packageName + ".fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Blacks BlackBox debug logs")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_logs_chooser_title)))
    }

    private fun getDeviceInfoString(): String {
        return buildString {
            append("DEVICE INFORMATION\n")
            append("------------------\n")
            append("Android Version: ").append(Build.VERSION.RELEASE).append("\n")
            append("SDK Level: ").append(Build.VERSION.SDK_INT).append("\n")
            append("Build ID: ").append(Build.ID).append("\n")
            append("Build Display: ").append(Build.DISPLAY).append("\n")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                append("Security Patch: ").append(Build.VERSION.SECURITY_PATCH).append("\n")
            }
            append("Manufacturer: ").append(Build.MANUFACTURER).append("\n")
            append("Brand: ").append(Build.BRAND).append("\n")
            append("Model: ").append(Build.MODEL).append("\n")
            append("Device: ").append(Build.DEVICE).append("\n")
            append("Product: ").append(Build.PRODUCT).append("\n")
            append("Board: ").append(Build.BOARD).append("\n")
            append("Hardware: ").append(Build.HARDWARE).append("\n")
            append("Supported ABIs: ").append(Build.SUPPORTED_ABIS.joinToString()).append("\n")
        }
    }
}
