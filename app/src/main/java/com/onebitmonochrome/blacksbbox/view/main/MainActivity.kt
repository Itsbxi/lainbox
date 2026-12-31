package com.onebitmonochrome.blacksbbox.view.main

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.viewpager2.widget.ViewPager2
import com.afollestad.materialdialogs.MaterialDialog
import com.afollestad.materialdialogs.input.input
import top.niunaijun.blackbox.BlackBoxCore
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.App
import com.onebitmonochrome.blacksbbox.app.AppFreezeManager
import com.onebitmonochrome.blacksbbox.app.AppManager
import com.onebitmonochrome.blacksbbox.databinding.ActivityMainBinding
import com.onebitmonochrome.blacksbbox.util.Motion
import com.onebitmonochrome.blacksbbox.util.Motion.popIn
import com.onebitmonochrome.blacksbbox.util.Resolution
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.apps.AppsFragment
import com.onebitmonochrome.blacksbbox.view.base.LoadingActivity
import com.onebitmonochrome.blacksbbox.view.fake.FakeManagerActivity
import com.onebitmonochrome.blacksbbox.view.files.FileManagerActivity
import com.onebitmonochrome.blacksbbox.view.gallery.BlackBoxGalleryActivity
import com.onebitmonochrome.blacksbbox.view.list.ListActivity
import com.onebitmonochrome.blacksbbox.view.spoof.DeviceSpoofingActivity
import com.onebitmonochrome.blacksbbox.view.setting.SettingActivity
import com.onebitmonochrome.blacksbbox.view.modules.LSPosedModulesActivity
import com.onebitmonochrome.blacksbbox.view.toki.TokiActivity
import com.onebitmonochrome.blacksbbox.view.superuser.SuperuserManagerActivity

class MainActivity : LoadingActivity() {

    private val viewBinding: ActivityMainBinding by inflate()

    private lateinit var mViewPagerAdapter: ViewPagerAdapter

    private val fragmentList = mutableListOf<AppsFragment>()

    private var currentUser = 0
    private val userAppCounts = mutableMapOf<Int, Int>()

    companion object {
        private const val TAG = "MainActivity"
        private const val STORAGE_PERMISSION_REQUEST_CODE = 1001
        private const val VPN_PERMISSION_REQUEST_CODE = 1002

        fun start(context: Context) {
            val intent = Intent(context, MainActivity::class.java)
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            super.onCreate(savedInstanceState)

            try {
                BlackBoxCore.get().onBeforeMainActivityOnCreate(this)
            } catch (e: Exception) {
                Log.e(TAG, "Error in onBeforeMainActivityOnCreate: ${e.message}")
            }

            setContentView(viewBinding.root)
            com.onebitmonochrome.blacksbbox.util.LainAnalytics.pingIfDue(this)
            // Safe insets so toolbar and floating pill dock clear system bars.
            try {
                val baseTop = viewBinding.toolbarLayout.root.paddingTop
                val baseBottom = viewBinding.bottomDock.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
                val initialBottomMargin = baseBottom?.bottomMargin ?: com.onebitmonochrome.blacksbbox.view.patch.LainUi.dp(this, 16)
                androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(viewBinding.mainRoot) { _, insets ->
                    val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                    viewBinding.toolbarLayout.root.setPadding(
                        viewBinding.toolbarLayout.root.paddingLeft,
                        baseTop + bars.top,
                        viewBinding.toolbarLayout.root.paddingRight,
                        viewBinding.toolbarLayout.root.paddingBottom
                    )
                    (viewBinding.bottomDock.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams)?.let { lp ->
                        lp.bottomMargin = initialBottomMargin + bars.bottom
                        viewBinding.bottomDock.layoutParams = lp
                    }
                    insets
                }
            } catch (_: Exception) { }
            // Orion theme gradient, hero banner, dock, and forced-update splash gate.
            try {
                val ui = com.onebitmonochrome.blacksbbox.view.patch.LainUi
                ui.apply(this)
                com.onebitmonochrome.blacksbbox.util.LainSounds.init(this)
                viewBinding.root.background = ui.screenBackground(this)
                viewBinding.heroCard.background = ui.heroDrawable(this)
                viewBinding.heroSpaceBadge.background = ui.round(this, ui.LIME, 999)
                viewBinding.heroSpaceBadge.setTextColor(ui.ON_LIME)
                viewBinding.heroSpaceBadge.typeface = ui.monoFont(this) ?: viewBinding.heroSpaceBadge.typeface
                viewBinding.heroSfxBadge.typeface = ui.monoFont(this) ?: viewBinding.heroSfxBadge.typeface
                viewBinding.heroCount.typeface = ui.font(this)?.let {
                    android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
                } ?: viewBinding.heroCount.typeface
                viewBinding.heroSubtitle.typeface = ui.font(this) ?: viewBinding.heroSubtitle.typeface
                refreshSfxBadge()
                viewBinding.heroSfxBadge.setOnClickListener {
                    val sp = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
                    val enable = !sp.getBoolean("sound_enabled", true)
                    sp.edit { putBoolean("sound_enabled", enable) }
                    refreshSfxBadge()
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                        this,
                        if (enable) "toggle_on" else "toggle_off",
                        preview = true
                    )
                }
                ui.press(viewBinding.heroSfxBadge)

                viewBinding.contentCard.setCardBackgroundColor(ui.CARD)
                viewBinding.contentCard.radius = ui.dp(this, 32).toFloat()
                viewBinding.contentCard.strokeWidth = ui.dp(this, 1)
                viewBinding.contentCard.strokeColor = ui.STROKE

                viewBinding.fab.backgroundTintList = ColorStateList.valueOf(ui.LIME)
                viewBinding.fab.setTextColor(ui.ON_LIME)
                viewBinding.fab.iconTint = ColorStateList.valueOf(ui.ON_LIME)
                viewBinding.freezeFab.backgroundTintList = ColorStateList.valueOf(ui.CARD_INNER)
                viewBinding.freezeFab.imageTintList = ColorStateList.valueOf(ui.TEXT)
                viewBinding.dotsIndicator.setDotIndicatorColor(ui.BLUE)
                viewBinding.dotsIndicator.setStrokeDotsIndicatorColor(ui.STROKE)
                initBottomDock()
            } catch (_: Exception) { }
            com.onebitmonochrome.blacksbbox.view.update.UpdateGate.check(this)
            initToolbar(viewBinding.toolbarLayout.toolbar, R.string.app_name)
            // Animated three-dot overflow: morphs to X when menu opens.
            try {
                val dots = com.onebitmonochrome.blacksbbox.view.ui
                    .AnimatedDotsDrawable(
                        com.onebitmonochrome.blacksbbox.view.patch.LainUi.onBg,
                        resources.displayMetrics.density)
                viewBinding.toolbarLayout.toolbar.overflowIcon = dots
                viewBinding.toolbarLayout.toolbar.tag = dots
                viewBinding.toolbarLayout.toolbar.post {
                    val tb = viewBinding.toolbarLayout.toolbar
                    for (i in 0 until tb.childCount) {
                        val child = tb.getChildAt(i)
                        if (child is androidx.appcompat.widget.ActionMenuView) {
                            for (j in 0 until child.childCount) {
                                child.getChildAt(j).setOnTouchListener { _, e ->
                                    if (e.actionMasked ==
                                        android.view.MotionEvent.ACTION_DOWN)
                                        dots.animateTo(1f)
                                    false
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) { }
            initViewPager()
            initFab()
            initFreezeFab()
            updateHeroStats(currentUser, userAppCounts[currentUser] ?: 0)
            viewBinding.heroCard.post {
                com.onebitmonochrome.blacksbbox.view.patch.LainUi.enter(viewBinding.heroCard, 40L)
                com.onebitmonochrome.blacksbbox.view.patch.LainUi.enter(viewBinding.bottomDock, 110L)
            }
            viewBinding.fab.popIn(delayMs = 120L)
            viewBinding.freezeFab.popIn(delayMs = 220L)
            viewBinding.contentCard.post {
                viewBinding.contentCard.alpha = 0f
                viewBinding.contentCard.translationY = 36f
                viewBinding.contentCard.animate().alpha(1f).translationY(0f)
                    .setDuration(Motion.DURATION_LONG)
                    .setInterpolator(Motion.emphasizedDecelerate).start()
            }
            initToolbarSubTitle()
            invalidateOptionsMenu()

            
            checkStoragePermission()

            
            checkVpnPermission()

            try {
                BlackBoxCore.get().onAfterMainActivityOnCreate(this)
            } catch (e: Exception) {
                Log.e(TAG, "Error in onAfterMainActivityOnCreate: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Critical error in onCreate: ${e.message}")
            
            showErrorDialog("Failed to initialize app: ${e.message}")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (com.onebitmonochrome.blacksbbox.view.update.UpdateGate.blocking) return
        super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        try { com.onebitmonochrome.blacksbbox.util.LainMessages.start(this) } catch (_: Throwable) {}
        maybeShowTelegramPopup()
        // Menu is closed when we come back: dots, not X.
        try {
            (viewBinding.toolbarLayout.toolbar.tag as?
                com.onebitmonochrome.blacksbbox.view.ui.AnimatedDotsDrawable)
                ?.reset()
        } catch (_: Exception) { }
        try {
            refreshSfxBadge()
            updateFreezeFabState()
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing freeze FAB state: ${e.message}")
        }
    }

    /** One-time popup after the welcome flow: join the Telegram
     *  channel for latest updates + feedback & chat. Shown once. */
    private fun maybeShowTelegramPopup() {
        try {
            val sp = androidx.preference.PreferenceManager
                .getDefaultSharedPreferences(this)
            if (!sp.getBoolean(OnboardingActivity.KEY_DONE, false)) return
            if (sp.getBoolean(OnboardingActivity.KEY_TELEGRAM_POPUP, false)) return
            if (com.onebitmonochrome.blacksbbox.view.update.UpdateGate.blocking) return
            sp.edit().putBoolean(OnboardingActivity.KEY_TELEGRAM_POPUP, true).apply()
            viewBinding.root.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                try {
                    AlertDialog.Builder(this)
                        .setTitle("Join us on Telegram ✈")
                        .setMessage(
                            "Join the LainBox Telegram channel for the " +
                                "latest updates and new builds, and the " +
                                "feedback & chat group to talk with us.")
                        .setPositiveButton("Join") { _, _ ->
                            com.onebitmonochrome.blacksbbox.util.LainSounds
                                .play(this, "navigation")
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW,
                                    Uri.parse(OnboardingActivity.TELEGRAM_CHAT)))
                            } catch (_: Exception) { }
                        }
                        .setNegativeButton("Later", null)
                        .show()
                } catch (_: Exception) { }
            }, 700L)
        } catch (_: Exception) { }
    }

    override fun onPause() {
        try { com.onebitmonochrome.blacksbbox.util.LainMessages.stop() } catch (_: Throwable) {}
        super.onPause()
    }

    private fun refreshSfxBadge() {
        try {
            val sp = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
            val enabled = sp.getBoolean("sound_enabled", true)
            viewBinding.heroSfxBadge.text = getString(
                if (enabled) R.string.hero_badge_retro_on else R.string.hero_badge_retro_off
            )
            viewBinding.heroSfxBadge.background = com.onebitmonochrome.blacksbbox.view.patch.LainUi.round(
                this,
                if (enabled) android.graphics.Color.argb(66, 255, 255, 255)
                else android.graphics.Color.argb(40, 0, 0, 0),
                999
            )
            viewBinding.heroSfxBadge.alpha = if (enabled) 1f else 0.72f
        } catch (_: Exception) { }
    }

    private fun initBottomDock() {
        val ui = com.onebitmonochrome.blacksbbox.view.patch.LainUi
        viewBinding.bottomDock.background = ui.glass(this, 999)
        // Active Apps pill
        viewBinding.dockApps.background = ui.round(this, ui.BLUE, 999)
        viewBinding.dockAppsIcon.imageTintList = ColorStateList.valueOf(android.graphics.Color.WHITE)
        viewBinding.dockAppsLabel.setTextColor(android.graphics.Color.WHITE)
        val idleColor = ui.MUTED
        listOf(
            Triple(viewBinding.dockModules, viewBinding.dockModulesIcon, viewBinding.dockModulesLabel),
            Triple(viewBinding.dockSpoof, viewBinding.dockSpoofIcon, viewBinding.dockSpoofLabel),
            Triple(viewBinding.dockPatches, viewBinding.dockPatchesIcon, viewBinding.dockPatchesLabel),
            Triple(viewBinding.dockSettings, viewBinding.dockSettingsIcon, viewBinding.dockSettingsLabel)
        ).forEach { (_, icon, label) ->
            icon.imageTintList = ColorStateList.valueOf(idleColor)
            label.setTextColor(idleColor)
            label.typeface = ui.font(this) ?: label.typeface
        }
        viewBinding.dockAppsLabel.typeface = ui.font(this)?.let {
            android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
        } ?: viewBinding.dockAppsLabel.typeface

        ui.press(viewBinding.dockApps)
        ui.press(viewBinding.dockModules)
        ui.press(viewBinding.dockSpoof)
        ui.press(viewBinding.dockPatches)
        ui.press(viewBinding.dockSettings)

        viewBinding.dockApps.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "tap")
            viewBinding.heroCard.animate().scaleX(1.02f).scaleY(1.02f).setDuration(90L)
                .withEndAction {
                    viewBinding.heroCard.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
                }.start()
        }
        viewBinding.dockModules.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
            LSPosedModulesActivity.start(this, currentUser)
        }
        viewBinding.dockSpoof.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
            DeviceSpoofingActivity.start(this, currentUser)
        }
        viewBinding.dockPatches.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
            com.onebitmonochrome.blacksbbox.view.patch.PatchesManagerActivity.start(this)
        }
        viewBinding.dockSettings.setOnClickListener {
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
            SettingActivity.start(this)
        }
    }

    fun updateHeroStats(userId: Int, appCount: Int) {
        userAppCounts[userId] = appCount
        if (userId != currentUser) return
        try {
            viewBinding.heroSpaceBadge.text = getString(R.string.hero_space_label, userId)
            viewBinding.heroCount.text = if (appCount == 1) {
                getString(R.string.hero_apps_count_one, appCount)
            } else {
                getString(R.string.hero_apps_count_many, appCount)
            }
        } catch (_: Exception) { }
    }

    private fun checkStoragePermission() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                
                if (!android.os.Environment.isExternalStorageManager()) {
                    Log.w(TAG, "MANAGE_EXTERNAL_STORAGE permission not granted")
                    showStoragePermissionDialog()
                }
            } else {
                
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                                this,
                                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED ||
                                androidx.core.content.ContextCompat.checkSelfPermission(
                                        this,
                                        android.Manifest.permission.READ_EXTERNAL_STORAGE
                                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    Log.w(
                            TAG,
                            "Storage permissions not granted on Android ${android.os.Build.VERSION.SDK_INT}"
                    )
                    requestLegacyStoragePermission()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking storage permission: ${e.message}")
        }
    }

    private fun requestLegacyStoragePermission() {
        try {
            androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(
                            android.Manifest.permission.READ_EXTERNAL_STORAGE,
                            android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ),
                    STORAGE_PERMISSION_REQUEST_CODE
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting storage permission: ${e.message}")
        }
    }

    override fun onRequestPermissionsResult(
            requestCode: Int,
            permissions: Array<out String>,
            grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() &&
                            grantResults.all {
                                it == android.content.pm.PackageManager.PERMISSION_GRANTED
                            }
            ) {
                Log.d(TAG, "Storage permissions granted")
            } else {
                Log.w(TAG, "Storage permissions denied")
            }
        }
    }

    private fun showStoragePermissionDialog() {
        try {
            MaterialDialog(this).show {
                title(text = "Storage Permission Required")
                message(
                        text =
                                "This app needs 'All Files Access' permission to properly run sandboxed apps. Without this permission, some apps may not work correctly.\n\nPlease grant permission in the next screen."
                )
                positiveButton(text = "Grant Permission") { openAllFilesAccessSettings() }
                negativeButton(text = "Later") { Log.w(TAG, "User postponed storage permission") }
                cancelable(false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing storage permission dialog: ${e.message}")
        }
    }

    private fun openAllFilesAccessSettings() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                val intent =
                        Intent(
                                android.provider.Settings
                                        .ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
                        )
                intent.data = Uri.parse("package:$packageName")
                storagePermissionResult.launch(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error opening storage settings: ${e.message}")
            
            try {
                val intent =
                        Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                storagePermissionResult.launch(intent)
            } catch (e2: Exception) {
                Log.e(TAG, "Error opening fallback storage settings: ${e2.message}")
            }
        }
    }

    private val storagePermissionResult =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        if (android.os.Environment.isExternalStorageManager()) {
                            Log.d(TAG, "Storage permission granted!")
                        } else {
                            Log.w(TAG, "Storage permission still not granted")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error handling storage permission result: ${e.message}")
                }
            }

    
    private fun checkVpnPermission() {
        try {
            val vpnEnabled = try {
                AppManager.mBlackBoxLoader.useVpnNetwork()
            } catch (e: Exception) {
                Log.e(TAG, "Error reading VPN setting: ${e.message}")
                false
            }


            if (!vpnEnabled) {
                Log.d(TAG, "VPN setting disabled; skipping VPN permission")
                return
            }

            val vpnIntent = VpnService.prepare(this)
            if (vpnIntent != null) {
                // Per UX requirement: only prompt for VPN permission when user explicitly
                // enables the toggle in Settings. If permission is missing at startup,
                // disable the toggle and let the user re-enable it to trigger the prompt.
                // Keep wiring enabled; consent can be granted on connect
                // inside the clone or by toggling in menu/Settings.
                Log.w(TAG, "VPN wiring enabled, consent not granted yet (on-demand)")
            } else {
                
                Log.d(TAG, "VPN permission already granted")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking VPN permission: ${e.message}")
        }
    }

    private val vpnPermissionResult =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                try {
                    if (result.resultCode == RESULT_OK) {
                        Log.d(TAG, "VPN permission granted!")
                        
                    } else {
                        Log.w(TAG, "VPN permission denied by user")
                        AppManager.mBlackBoxLoader.invalidUseVpnNetwork(false)
                        invalidateOptionsMenu()
                        toast(R.string.cloned_vpn_disabled)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error handling VPN permission result: ${e.message}")
                }
            }

    private fun showErrorDialog(message: String) {
        try {
            MaterialDialog(this).show {
                title(text = "Error")
                message(text = message)
                positiveButton(text = "OK") { finish() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing error dialog: ${e.message}")
            finish()
        }
    }

    private fun initToolbarSubTitle() {
        try {
            updateUserRemark(currentUser)
            
            viewBinding.toolbarLayout.toolbar.getChildAt(1)?.setOnClickListener {
                try {
                    MaterialDialog(this).show {
                        title(res = R.string.userRemark)
                        input(
                                hintRes = R.string.userRemark,
                                prefill = viewBinding.toolbarLayout.toolbar.subtitle
                        ) { _, input ->
                            try {
                                AppManager.mRemarkSharedPreferences.edit {
                                    putString("Remark$currentUser", input.toString())
                                    viewBinding.toolbarLayout.toolbar.subtitle = input
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Error saving user remark: ${e.message}")
                            }
                        }
                        positiveButton(res = R.string.done)
                        negativeButton(res = R.string.cancel)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error showing remark dialog: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in initToolbarSubTitle: ${e.message}")
        }
    }

    private fun initViewPager() {
        try {
            val userList = BlackBoxCore.get().users
            userList.forEach { fragmentList.add(AppsFragment.newInstance(it.id)) }

            currentUser = userList.firstOrNull()?.id ?: 0
            fragmentList.add(AppsFragment.newInstance(userList.size))

            mViewPagerAdapter = ViewPagerAdapter(this)
            mViewPagerAdapter.replaceData(fragmentList)
            viewBinding.viewPager.adapter = mViewPagerAdapter
            viewBinding.viewPager.offscreenPageLimit = 1
            viewBinding.viewPager.setPageTransformer { page, position ->
                val absPos = kotlin.math.abs(position)
                val scale = 0.94f + ((1f - absPos.coerceAtMost(1f)) * 0.06f)
                page.scaleX = scale
                page.scaleY = scale
                page.alpha = 0.7f + ((1f - absPos.coerceAtMost(1f)) * 0.3f)
                page.translationX = -position * 22f
                page.rotationY = -position.coerceIn(-1f, 1f) * 7f
                page.cameraDistance = 9000f * resources.displayMetrics.density
            }
            viewBinding.dotsIndicator.setViewPager2(viewBinding.viewPager)
            viewBinding.viewPager.registerOnPageChangeCallback(
                    object : ViewPager2.OnPageChangeCallback() {
                        override fun onPageSelected(position: Int) {
                            try {
                                super.onPageSelected(position)
                                currentUser = if (position in userList.indices) {
                                    userList[position].id
                                } else {
                                    fragmentList[position].userID
                                }
                                com.onebitmonochrome.blacksbbox.util.LainSounds
                                    .play(this@MainActivity, "tap")
                                updateUserRemark(currentUser)
                                updateHeroStats(currentUser, userAppCounts[currentUser] ?: 0)
                                showFloatButton(true)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in onPageSelected: ${e.message}")
                            }
                        }
                    }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in initViewPager: ${e.message}")
        }
    }

    private fun initFab() {
        try {
            com.onebitmonochrome.blacksbbox.view.patch.LainUi.press(viewBinding.fab)
            viewBinding.fab.setOnClickListener {
                try {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    // Derive from the visible page, not cached
                    // currentUser: a swipe settling without
                    // onPageSelected left imports going to User 0
                    // while User 1 was on screen.
                    val pos = viewBinding.viewPager.currentItem
                    val userId = fragmentList.getOrNull(pos)?.let {
                        it.arguments?.getInt("userID", it.userID) ?: it.userID
                    } ?: currentUser
                    currentUser = userId
                    val intent = Intent(this, ListActivity::class.java)
                    intent.putExtra("userID", userId)
                    apkPathResult.launch(intent)
                } catch (e: Exception) {
                    Log.e(TAG, "Error launching ListActivity: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in initFab: ${e.message}")
        }
    }

    private fun initFreezeFab() {
        try {
            updateFreezeFabState()
            com.onebitmonochrome.blacksbbox.view.patch.LainUi.press(viewBinding.freezeFab)
            viewBinding.freezeFab.setOnClickListener {
                try {
                    if (AppFreezeManager.isGlobalAutoFreezeEnabled()) {
                        AppFreezeManager.setGlobalAutoFreezeEnabled(false)
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "toggle_off")
                        updateFreezeFabState()
                        toast(R.string.auto_freeze_master_disabled)
                    } else {
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "tap")
                        AlertDialog.Builder(this)
                                .setTitle(R.string.auto_freeze_toggle_title)
                                .setMessage(R.string.auto_freeze_toggle_message)
                                .setPositiveButton(R.string.enable) { _, _ ->
                                    AppFreezeManager.setGlobalAutoFreezeEnabled(true)
                                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "toggle_on")
                                    updateFreezeFabState()
                                    toast(R.string.auto_freeze_master_enabled)
                                }
                                .setNegativeButton(R.string.cancel, null)
                                .show()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error toggling auto-freeze: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in initFreezeFab: ${e.message}")
        }
    }

    private fun updateFreezeFabState() {
        val enabled = AppFreezeManager.isGlobalAutoFreezeEnabled()
        com.onebitmonochrome.blacksbbox.view.patch.LainUi.apply(this)
        viewBinding.freezeFab.setImageResource(
                if (enabled) R.drawable.ic_snowflake else R.drawable.ic_snowflake_off
        )
        viewBinding.freezeFab.imageTintList = ColorStateList.valueOf(
                if (enabled) android.graphics.Color.WHITE else com.onebitmonochrome.blacksbbox.view.patch.LainUi.TEXT
        )
        viewBinding.freezeFab.backgroundTintList =
                ColorStateList.valueOf(
                        if (enabled) {
                            com.onebitmonochrome.blacksbbox.view.patch.LainUi.BLUE
                        } else {
                            com.onebitmonochrome.blacksbbox.view.patch.LainUi.CARD_INNER
                        }
                )
        viewBinding.freezeFab.contentDescription =
                getString(
                        if (enabled) {
                            R.string.auto_freeze_toggle_on
                        } else {
                            R.string.auto_freeze_toggle_off
                        }
                )
    }

    fun showFloatButton(show: Boolean) {
        try {
            val tranY: Float = Resolution.convertDpToPixel(120F, App.getContext())
            if (!Motion.animationsEnabled(this)) {
                viewBinding.fab.translationY = if (show) 0f else tranY
                viewBinding.fab.alpha = if (show) 1f else 0f
                viewBinding.freezeFab.translationY = if (show) 0f else tranY
                viewBinding.freezeFab.alpha = if (show) 1f else 0f
                return
            }
            viewBinding.fab.animate().cancel()
            viewBinding.freezeFab.animate().cancel()
            if (show) {
                viewBinding.fab.animate().translationY(0f).alpha(1f)
                    .setDuration(Motion.DURATION_MEDIUM)
                    .setInterpolator(Motion.emphasizedDecelerate).start()
                viewBinding.freezeFab.animate().translationY(0f).alpha(1f)
                    .setStartDelay(40L)
                    .setDuration(Motion.DURATION_MEDIUM)
                    .setInterpolator(Motion.emphasizedDecelerate).start()
            } else {
                viewBinding.fab.animate().translationY(tranY).alpha(0f)
                    .setDuration(Motion.DURATION_SHORT)
                    .setInterpolator(Motion.emphasizedAccelerate).start()
                viewBinding.freezeFab.animate().translationY(tranY).alpha(0f)
                    .setDuration(Motion.DURATION_SHORT)
                    .setInterpolator(Motion.emphasizedAccelerate).start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in showFloatButton: ${e.message}")
        }
    }

    /** Extended FAB shrinks to icon-only while scrolling down, expands back up. */
    fun setFabExtended(extended: Boolean) {
        try {
            if (extended) {
                if (!viewBinding.fab.isExtended) viewBinding.fab.extend()
            } else {
                if (viewBinding.fab.isExtended) viewBinding.fab.shrink()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in setFabExtended: ${e.message}")
        }
    }

    override fun onDestroy() {
        try {
            viewBinding.fab.animate().cancel()
            viewBinding.freezeFab.animate().cancel()
            viewBinding.contentCard.animate().cancel()
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    fun scanUser() {
        try {
            val userList = BlackBoxCore.get().users

            if (fragmentList.size == userList.size) {
                fragmentList.add(AppsFragment.newInstance(fragmentList.size))
            } else if (fragmentList.size > userList.size + 1) {
                fragmentList.removeLast()
            }

            mViewPagerAdapter.notifyDataSetChanged()
        } catch (e: Exception) {
            Log.e(TAG, "Error in scanUser: ${e.message}")
        }
    }

    private fun updateUserRemark(userId: Int) {
        try {
            var remark =
                    AppManager.mRemarkSharedPreferences.getString("Remark$userId", "User $userId")
            if (remark.isNullOrEmpty()) {
                remark = "User $userId"
            }

            val toolbar = viewBinding.toolbarLayout.toolbar
            if (toolbar.subtitle?.toString() == remark) return
            if (Motion.animationsEnabled(this) && toolbar.subtitle != null) {
                toolbar.animate().cancel()
                toolbar.animate().alpha(0.35f).setDuration(120L)
                    .setInterpolator(Motion.emphasizedAccelerate)
                    .withEndAction {
                        toolbar.subtitle = remark
                        toolbar.animate().alpha(1f)
                            .setDuration(Motion.DURATION_SHORT)
                            .setInterpolator(Motion.emphasizedDecelerate).start()
                    }.start()
            } else {
                toolbar.subtitle = remark
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating user remark: ${e.message}")
            viewBinding.toolbarLayout.toolbar.subtitle = "User $userId"
        }
    }

    private val apkPathResult =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                try {
                    if (it.resultCode == RESULT_OK) {
                        it.data?.let { data ->
                            val userId = data.getIntExtra("userID", 0)
                            val source = data.getStringExtra("source")
                            if (source != null) {
                                val targetFragment = fragmentList.firstOrNull { f -> f.userID == userId }
                                if (targetFragment != null) {
                                    targetFragment.installApk(source)
                                } else {
                                    Log.w(TAG, "No fragment found for userId=$userId; dropping install result")
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error handling APK path result: ${e.message}")
                }
            }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        try {
            menuInflater.inflate(R.menu.menu_main, menu)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error creating options menu: ${e.message}")
            return false
        }
    }

    override fun onPrepareOptionsMenu(menu: Menu?): Boolean {
        // Bounce only. Morphing to X here stuck the icon as X, because
        // onPrepareOptionsMenu also runs on invalidateOptionsMenu()
        // with no menu open; the morph now starts on overflow touch.
        try {
            val toolbar = viewBinding.toolbarLayout.toolbar
            for (i in 0 until toolbar.childCount) {
                val child = toolbar.getChildAt(i)
                if (child is androidx.appcompat.widget.ActionMenuView) {
                    for (j in 0 until child.childCount) {
                        val btn = child.getChildAt(j)
                        btn.animate().scaleX(1.25f).scaleY(1.25f)
                            .setDuration(140L)
                            .setInterpolator(
                                android.view.animation.OvershootInterpolator(2.5f))
                            .withEndAction {
                                btn.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(180L).start()
                            }.start()
                    }
                }
            }
        } catch (_: Exception) { }
        try {
            menu?.findItem(R.id.cloned_vpn_toggle)?.isChecked =
                    AppManager.mBlackBoxLoader.useVpnNetwork()
        } catch (e: Exception) {
            Log.e(TAG, "Error preparing VPN menu toggle: ${e.message}")
        }
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsMenuClosed(menu: Menu) {
        try {
            (viewBinding.toolbarLayout.toolbar.tag as?
                com.onebitmonochrome.blacksbbox.view.ui.AnimatedDotsDrawable)
                ?.animateTo(0f)
        } catch (_: Exception) { }
        super.onOptionsMenuClosed(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        try {
            when (item.itemId) {
                R.id.main_setting -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    SettingActivity.start(this)
                }
                R.id.fake_location -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    val intent = Intent(this, FakeManagerActivity::class.java)
                    intent.putExtra("userID", currentUser)
                    startActivity(intent)
                }
                R.id.device_spoofing -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    DeviceSpoofingActivity.start(this, currentUser)
                }
                R.id.blackbox_gallery -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    BlackBoxGalleryActivity.start(this, currentUser)
                }
                R.id.file_manager -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    FileManagerActivity.start(this, currentUser)
                }
                R.id.patches_manager -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    com.onebitmonochrome.blacksbbox.view.patch.PatchesManagerActivity.start(this)
                }
                R.id.toki_features -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    TokiActivity.start(this, currentUser)
                }
                R.id.modules_lsposed -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    LSPosedModulesActivity.start(this, currentUser)
                }
                R.id.cloned_vpn_toggle -> {
                    val enable = !AppManager.mBlackBoxLoader.useVpnNetwork()
                    if (!enable) {
                        AppManager.mBlackBoxLoader.invalidUseVpnNetwork(false)
                        item.isChecked = false
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "toggle_off")
                        toast(R.string.cloned_vpn_disabled)
                    } else {
                        val vpnIntent = VpnService.prepare(this)
                        if (vpnIntent == null) {
                            AppManager.mBlackBoxLoader.invalidUseVpnNetwork(true)
                            item.isChecked = true
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "toggle_on")
                            toast(R.string.cloned_vpn_enabled)
                        } else {
                            // Consent first; result handler turns it off if denied.
                            AppManager.mBlackBoxLoader.invalidUseVpnNetwork(true)
                            item.isChecked = true
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "toggle_on")
                            vpnPermissionResult.launch(vpnIntent)
                        }
                    }
                }
                R.id.superuser_manager -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(this, "navigation")
                    SuperuserManagerActivity.start(this, currentUser)
                }
            }

            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error handling menu item selection: ${e.message}")
            return false
        }
    }
}
