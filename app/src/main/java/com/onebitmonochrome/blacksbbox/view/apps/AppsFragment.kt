package com.onebitmonochrome.blacksbbox.view.apps

import android.graphics.Point
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.PopupMenu
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.RecyclerView
import android.util.TypedValue
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.onebitmonochrome.blacksbbox.util.Motion
import com.onebitmonochrome.blacksbbox.util.Motion.fadeSlideIn
import cbfg.rvadapter.RVAdapter
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.env.SamsungHealthCompat
import top.niunaijun.blackbox.core.xposed.ModuleManager
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.AppFreezeManager
import com.onebitmonochrome.blacksbbox.bean.AppInfo
import com.onebitmonochrome.blacksbbox.databinding.FragmentAppsBinding
import com.onebitmonochrome.blacksbbox.util.InjectionUtil
import com.onebitmonochrome.blacksbbox.util.ShortcutUtil
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.util.MemoryManager
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.base.LoadingActivity
import com.onebitmonochrome.blacksbbox.view.main.MainActivity
import com.onebitmonochrome.blacksbbox.view.patch.PatchManagerActivity
import top.niunaijun.blackbox.core.xposed.VirtualRootManager
import java.util.*
import kotlin.math.abs



class AppsFragment : Fragment() {

    var userID: Int = 0
        get() = if (field != 0) field else arguments?.getInt("userID", 0) ?: 0

    private lateinit var viewModel: AppsViewModel

    private lateinit var mAdapter: RVAdapter<AppInfo>

    private val viewBinding: FragmentAppsBinding by inflate()

    private var popupMenu: PopupMenu? = null
    private var appActionsSheet: BottomSheetDialog? = null
    private var gridEntrancePlayed = false

    // True while the empty state is already on screen. The apps
    // LiveData re-emits on every refresh (onStart, service callback,
    // result handling), and re-running showEmpty() + fadeSlideIn()
    // for each emission restarted the entrance from alpha 0, so an
    // empty user page flashed in a loop. Only animate the
    // transition into empty, not every empty emission.
    private var emptyStateShown = false

    // Registered at most once while services are still starting;
    // removed in onDestroyView. (Registering on every onStart used
    // to stack callbacks and, once services were up, the callback
    // ran synchronously on top of the explicit refresh below, so
    // every onStart loaded the app list twice.)
    private var serviceCallbackPending = false
    private val serviceAvailableCallback = Runnable {
        serviceCallbackPending = false
        Log.d(TAG, "Services became available, refreshing app list")
        if (this::viewModel.isInitialized) {
            viewModel.getInstalledAppsWithRetry(userID)
        }
    }
    // Last FAB states pushed to MainActivity, so scroll/touch events
    // only cross over when the state actually changes (each call
    // restarts a FAB animation).
    private var lastFabExtended: Boolean? = null
    private var lastFabShown: Boolean? = null

    companion object {
        private const val TAG = "AppsFragment"
        
        fun newInstance(userID:Int): AppsFragment {
            val fragment = AppsFragment()
            val bundle = bundleOf("userID" to userID)
            fragment.arguments = bundle
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userID = arguments?.getInt("userID", 0) ?: 0
        try {
            viewModel =
                ViewModelProvider(this, InjectionUtil.getAppsFactory()).get(AppsViewModel::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error in onCreate (ViewModel init): ${e.message}")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        try {
            viewBinding.stateView.showEmpty()

            mAdapter =
                RVAdapter<AppInfo>(requireContext(), AppsAdapter()).bind(viewBinding.recyclerView)

            viewBinding.recyclerView.adapter = mAdapter
            
            
            val layoutManager = GridLayoutManager(requireContext(), 4)
            layoutManager.isItemPrefetchEnabled = true
            layoutManager.initialPrefetchItemCount = 8
            viewBinding.recyclerView.layoutManager = layoutManager
            
            
            viewBinding.recyclerView.setItemViewCacheSize(20)
            viewBinding.recyclerView.setHasFixedSize(true)
            viewBinding.recyclerView.itemAnimator = DefaultItemAnimator().apply {
                addDuration = Motion.DURATION_MEDIUM
                removeDuration = Motion.DURATION_SHORT
                moveDuration = Motion.DURATION_MEDIUM
                changeDuration = Motion.DURATION_SHORT
            }
            if (Motion.animationsEnabled(requireContext())) {
                viewBinding.recyclerView.layoutAnimation =
                    AnimationUtils.loadLayoutAnimation(
                        requireContext(), R.anim.motion_layout_stagger
                    )
            }
            
            
            viewBinding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    try {
                        super.onScrollStateChanged(recyclerView, newState)
                        when (newState) {
                            RecyclerView.SCROLL_STATE_IDLE -> {
                                
                                MemoryManager.optimizeMemoryForRecyclerView()
                            }
                            RecyclerView.SCROLL_STATE_DRAGGING -> {
                                
                                
                            }
                            RecyclerView.SCROLL_STATE_SETTLING -> {
                                
                                
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error in scroll state change: ${e.message}")
                    }
                }
                
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    try {
                        super.onScrolled(recyclerView, dx, dy)
                        
                        val extended = when {
                            dy > 12 -> false
                            dy < -12 -> true
                            else -> null
                        }
                        if (extended != null && extended != lastFabExtended) {
                            lastFabExtended = extended
                            (activity as? MainActivity)?.setFabExtended(extended)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error in scroll: ${e.message}")
                    }
                }
            })

            val touchCallBack = AppsTouchCallBack { from, to ->
                try {
                    onItemMove(from, to)
                    viewModel.updateSortLiveData.postValue(true)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in touch callback: ${e.message}")
                }
            }

            val itemTouchHelper = ItemTouchHelper(touchCallBack)
            itemTouchHelper.attachToRecyclerView(viewBinding.recyclerView)

            mAdapter.setItemClickListener { _, data, _ ->
                try {
                    com.onebitmonochrome.blacksbbox.util.LainSounds
                        .play(requireContext(), "launch")
                    showLoading()
                    viewModel.launchApk(data.packageName, userID)
                } catch (e: Exception) {
                    Log.e(TAG, "Error launching app: ${e.message}")
                    com.onebitmonochrome.blacksbbox.util.LainSounds
                        .play(requireContext(), "error")
                    hideLoading()
                }
            }

            interceptTouch()
            setOnLongClick()
            return viewBinding.root
        } catch (e: Exception) {
            Log.e(TAG, "Error in onCreateView: ${e.message}")
            
            return View(requireContext())
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        try {
            super.onViewCreated(view, savedInstanceState)
            initData()
        } catch (e: Exception) {
            Log.e(TAG, "Error in onViewCreated: ${e.message}")
        }
    }

    override fun onStart() {
        try {
            super.onStart()

            var callbackRefreshed = false
            if (!serviceCallbackPending) {
                try {
                    serviceCallbackPending = true
                    // Runs synchronously if services are already up;
                    // that run already refreshed, so skip the
                    // duplicate explicit refresh in that case. If it
                    // queued instead, pending stays true and later
                    // onStarts must not register another copy.
                    BlackBoxCore.get()
                        .addServiceAvailableCallback(serviceAvailableCallback)
                    callbackRefreshed = !serviceCallbackPending
                } catch (e: Exception) {
                    serviceCallbackPending = false
                    Log.e(TAG, "Error registering service available callback: ${e.message}")
                }
            }
            if (!callbackRefreshed) {
                viewModel.getInstalledAppsWithRetry(userID)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in onStart: ${e.message}")
        }
    }

    private fun interceptTouch() {
        try {
            val point = Point()
            var isScrolling = false
            var scrollStartTime = 0L
            
            viewBinding.recyclerView.setOnTouchListener { _, e ->
                try {
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> {
                            
                            isScrolling = false
                            scrollStartTime = System.currentTimeMillis()
                            point.set(0, 0)
                        }
                        
                        MotionEvent.ACTION_UP -> {
                            val scrollDuration = System.currentTimeMillis() - scrollStartTime

                            // Close any active menu when user finishes a move/scroll gesture.
                            if (isScrolling || isMove(point, e) || scrollDuration >= 500) {
                                appActionsSheet?.dismiss()
                                appActionsSheet = null
                                popupMenu?.dismiss()
                                popupMenu = null
                            }
                            point.set(0, 0)
                            isScrolling = false
                        }

                        MotionEvent.ACTION_MOVE -> {
                            if (point.x == 0 && point.y == 0) {
                                point.x = e.rawX.toInt()
                                point.y = e.rawY.toInt()
                            }
                            
                            
                            if (isMove(point, e)) {
                                isScrolling = true
                                if (appActionsSheet != null) {
                                    appActionsSheet?.dismiss()
                                    appActionsSheet = null
                                }
                                if (popupMenu != null) {
                                    popupMenu?.dismiss()
                                    popupMenu = null
                                }
                            }
                            
                            
                            isDownAndUp(point, e)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error in touch listener: ${e.message}")
                }
                return@setOnTouchListener false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in interceptTouch: ${e.message}")
        }
    }

    private fun isMove(point: Point, e: MotionEvent): Boolean {
        return try {
            val max = 40

            val x = point.x
            val y = point.y

            val xU = abs(x - e.rawX)
            val yU = abs(y - e.rawY)
            xU > max || yU > max
        } catch (e: Exception) {
            Log.e(TAG, "Error in isMove: ${e.message}")
            false
        }
    }

    private fun isDownAndUp(point: Point, e: MotionEvent) {
        try {
            val min = 10
            val y = point.y
            val yU = y - e.rawY

            if (abs(yU) > min) {
                // This runs per MOVE event; only notify on change or
                // the FAB animation restarts on every event.
                val show = yU < 0
                if (show == lastFabShown) return
                lastFabShown = show
                try {
                    (requireActivity() as? MainActivity)?.showFloatButton(show)
                } catch (e: Exception) {
                    Log.e(TAG, "Error showing/hiding float button: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in isDownAndUp: ${e.message}")
        }
    }

    private fun onItemMove(fromPosition: Int, toPosition: Int) {
        try {
            
            val items = mAdapter.getItems()
            if (fromPosition < 0 || toPosition < 0 || 
                fromPosition >= items.size || toPosition >= items.size) {
                Log.w(TAG, "Invalid positions for move: from=$fromPosition, to=$toPosition, size=${items.size}")
                return
            }
            
            if (fromPosition < toPosition) {
                for (i in fromPosition until toPosition) {
                    try {
                        Collections.swap(items, i, i + 1)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error swapping items at position $i: ${e.message}")
                        return
                    }
                }
            } else {
                for (i in fromPosition downTo toPosition + 1) {
                    try {
                        Collections.swap(items, i, i - 1)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error swapping items at position $i: ${e.message}")
                        return
                    }
                }
            }
            
            try {
                mAdapter.notifyItemMoved(fromPosition, toPosition)
            } catch (e: Exception) {
                Log.e(TAG, "Error notifying item moved: ${e.message}")
                
                mAdapter.notifyDataSetChanged()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in onItemMove: ${e.message}")
        }
    }

    private fun setOnLongClick() {
        try {
            mAdapter.setItemLongClickListener { view, data, _ ->
                try {
                    // Little pop on the long-pressed card, then the sheet.
                    if (Motion.animationsEnabled(requireContext())) {
                        view.animate().cancel()
                        view.animate().scaleX(1.06f).scaleY(1.06f)
                            .setDuration(140L)
                            .setInterpolator(Motion.emphasizedDecelerate)
                            .withEndAction {
                                view.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(Motion.DURATION_SHORT)
                                    .setInterpolator(Motion.emphasized).start()
                            }.start()
                    }
                    com.onebitmonochrome.blacksbbox.util.LainSounds
                        .play(requireContext(), "tap")
                    showAppActionsSheet(data)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in long click: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in setOnLongClick: ${e.message}")
        }
    }

    /**
     * App actions as an M3 bottom sheet (replaces the old PopupMenu).
     * The menu resource is still the single source of items/titles and
     * the same conditional removals apply; only presentation changed.
     */
    private fun showAppActionsSheet(data: AppInfo) {
        val menu = PopupMenu(requireContext(), requireView()).also {
            it.inflate(R.menu.app_menu)
        }.menu
        if (!AppFreezeManager.isGlobalAutoFreezeEnabled()) {
            menu.removeItem(R.id.app_freeze_options)
        }
        if (BlackBoxCore.get().users.none { user -> user.id == userID }) {
            menu.removeItem(R.id.app_lsposed_modules)
        }
        val isSamsungHealth = data.packageName == "com.sec.android.app.shealth"
        if (!isSamsungHealth) {
            menu.removeItem(R.id.app_shealth_login_fallback)
        } else {
            val enabled = SamsungHealthCompat.isHostSamsungAccountFallbackEnabled(userID, data.packageName)
            menu.findItem(R.id.app_shealth_login_fallback)?.setTitle(
                    if (enabled) R.string.shealth_login_fallback_disable else R.string.shealth_login_fallback_enable
            )
        }
        val shizukuEnabled = VirtualRootManager.isShizukuEnabledSafe(userID, data.packageName)
        menu.findItem(R.id.app_virtual_shizuku)?.setTitle(
            if (shizukuEnabled) R.string.app_virtual_shizuku_disable else R.string.app_virtual_shizuku_enable
        )
        val virtualRootEnabled = VirtualRootManager.isEnabled(userID, data.packageName)
        menu.findItem(R.id.app_virtual_root)?.setTitle(
            if (virtualRootEnabled) R.string.app_virtual_root_disable else R.string.app_virtual_root_enable
        )

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        fun themeColor(attr: Int): Int {
            val tv = TypedValue()
            requireContext().theme.resolveAttribute(attr, tv, true)
            return tv.data
        }

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(28))
        }
        container.addView(TextView(requireContext()).apply {
            text = data.name ?: data.packageName
            textSize = 20f
            com.onebitmonochrome.blacksbbox.view.patch.LainUi.font(requireContext())?.let {
                typeface = android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
            }
            setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface))
        })
        container.addView(TextView(requireContext()).apply {
            text = data.packageName
            textSize = 12.5f
            typeface = com.onebitmonochrome.blacksbbox.view.patch.LainUi.monoFont(requireContext()) ?: typeface
            setPadding(0, dp(2), 0, dp(12))
            setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        })

        val ctx = requireContext()
        com.onebitmonochrome.blacksbbox.view.patch.LainUi.apply(ctx)
        val sheet = BottomSheetDialog(
            ctx, R.style.ThemeOverlay_BlackBox_BottomSheet
        )
        container.background = com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.orionCardDrawable(
            ctx, com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.SURFACE, 28
        )
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            if (!item.isVisible) continue
            val isDanger = item.itemId == R.id.app_remove || item.itemId == R.id.app_clear
            val role = when {
                item.itemId == R.id.app_patch_files -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.LIME_SOFT
                else -> com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.CardRole.INDIGO_SOFT
            }
            val row = TextView(ctx).apply {
                text = item.title
                textSize = 15.5f
                minHeight = dp(50)
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(10), dp(16), dp(10))
                typeface = com.onebitmonochrome.blacksbbox.view.patch.LainUi.font(ctx)?.let {
                    android.graphics.Typeface.create(it, android.graphics.Typeface.BOLD)
                } ?: typeface
                setTextColor(
                    when {
                        isDanger -> android.graphics.Color.rgb(220, 68, 68)
                        item.itemId == R.id.app_patch_files ->
                            if (com.onebitmonochrome.blacksbbox.view.patch.LainUi.isDark)
                                com.onebitmonochrome.blacksbbox.view.patch.LainUi.LIME
                            else com.onebitmonochrome.blacksbbox.view.patch.LainUi.ON_LIME
                        else -> com.onebitmonochrome.blacksbbox.view.patch.LainUi.TEXT
                    }
                )
                background = com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.orionCardDrawable(ctx, role, 18)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
                isClickable = true
                isFocusable = true
                com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.wirePressAndSound(this, "tap")
                setOnClickListener {
                    sheet.dismiss()
                    handleAppAction(item.itemId, data)
                }
            }
            container.addView(row)
            // Stagger rows in as the sheet rises.
            row.fadeSlideIn(delayMs = 30L + i * 28L, durationMs = Motion.DURATION_MEDIUM)
        }
        sheet.setContentView(container)
        sheet.setOnDismissListener {
            if (appActionsSheet === sheet) appActionsSheet = null
        }
        appActionsSheet = sheet
        sheet.show()
    }

    private fun handleAppAction(itemId: Int, data: AppInfo) {
        try {
            when (itemId) {
                R.id.app_remove -> {
                    if (data.isXpModule) {
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
                        toast(R.string.uninstall_module_toast)
                    } else {
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
                        unInstallApk(data)
                    }
                }
                R.id.app_clear -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
                    clearApk(data)
                }
                R.id.app_stop -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
                    stopApk(data)
                }
                R.id.app_shortcut -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "success")
                    ShortcutUtil.createShortcut(requireContext(), userID, data)
                }
                R.id.app_permissions -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
                    com.onebitmonochrome.blacksbbox.view.setting.PermissionManagerActivity
                        .start(requireContext(), userID, data.packageName, data.name)
                }
                R.id.app_freeze_options -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "tap")
                    showFreezeOptions(data)
                }
                R.id.app_lsposed_modules -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
                    showModuleScopes(data)
                }
                R.id.app_shealth_login_fallback -> toggleSamsungHealthLoginFallback(data)
                R.id.app_virtual_shizuku -> {
                    val enabled = !VirtualRootManager.isShizukuEnabledSafe(userID, data.packageName)
                    VirtualRootManager.setShizukuEnabled(userID, data.packageName, enabled)
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                        requireContext(), if (enabled) "toggle_on" else "toggle_off"
                    )
                    toast(if (enabled) R.string.app_virtual_shizuku_enabled_hint else R.string.app_virtual_shizuku_disabled_hint)
                }
                R.id.app_virtual_root -> {
                    val enabled = !VirtualRootManager.isEnabled(userID, data.packageName)
                    VirtualRootManager.setEnabled(userID, data.packageName, enabled)
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                        requireContext(), if (enabled) "toggle_on" else "toggle_off"
                    )
                    toast(if (enabled) R.string.app_virtual_root_enable else R.string.app_virtual_root_disable)
                }
                R.id.app_patch_files -> {
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "navigation")
                    PatchManagerActivity.start(
                        requireContext(), userID, data.packageName, data.name
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in app action: ${e.message}")
        }
    }

    private fun toggleSamsungHealthLoginFallback(info: AppInfo) {
        try {
            val enabled = SamsungHealthCompat.isHostSamsungAccountFallbackEnabled(userID, info.packageName)
            if (enabled) {
                SamsungHealthCompat.setHostSamsungAccountFallbackEnabled(userID, info.packageName, false)
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_off")
                requireContext().toast(getString(R.string.shealth_login_fallback_disabled))
                return
            }

            val dlg = AlertDialog.Builder(requireContext())
                    .setTitle(R.string.shealth_login_fallback_dialog_title)
                    .setMessage(R.string.shealth_login_fallback_dialog_message)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        SamsungHealthCompat.setHostSamsungAccountFallbackEnabled(userID, info.packageName, true)
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_on")
                        requireContext().toast(getString(R.string.shealth_login_fallback_enabled))
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .create()
            dlg.setOnShowListener { com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg) }
            dlg.show()
        } catch (e: Exception) {
            Log.e(TAG, "Error toggling Samsung Health login fallback: ${e.message}")
        }
    }
    
    private fun initData() {
        try {
            viewBinding.stateView.showLoading()
            // No load here: onStart() refreshes immediately after
            // onViewCreated, and loading in both places fetched the
            // whole list (icons included) twice at startup.
            viewModel.appsLiveData.observe(viewLifecycleOwner) {
                try {
                    if (it != null) {
                        val firstContent = !gridEntrancePlayed && it.isNotEmpty()
                        mAdapter.setItems(it)
                        (activity as? MainActivity)?.updateHeroStats(userID, it.size)
                        if (it.isEmpty()) {
                            if (!emptyStateShown) {
                                emptyStateShown = true
                                viewBinding.stateView.showEmpty()
                                viewBinding.stateView.fadeSlideIn()
                            }
                        } else {
                            emptyStateShown = false
                            viewBinding.stateView.showContent()
                            if (firstContent) {
                                gridEntrancePlayed = true
                                if (Motion.animationsEnabled(requireContext())) {
                                    viewBinding.recyclerView.scheduleLayoutAnimation()
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing apps data: ${e.message}")
                }
            }

            viewModel.resultLiveData.observe(viewLifecycleOwner) {
                try {
                    if (!TextUtils.isEmpty(it)) {
                        hideLoading()
                        val msg = it.lowercase(Locale.ROOT)
                        val sound = if (msg.contains("fail") || msg.contains("error")) "error" else "success"
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), sound)
                        requireContext().toast(it)
                        viewModel.getInstalledApps(userID)
                        scanUser()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing result data: ${e.message}")
                }
            }

            viewModel.launchLiveData.observe(viewLifecycleOwner) {
                try {
                    it?.run {
                        hideLoading()
                        if (!it) {
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
                            toast(R.string.start_fail)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing launch data: ${e.message}")
                }
            }

            viewModel.updateSortLiveData.observe(viewLifecycleOwner) {
                try {
                    if (this::mAdapter.isInitialized) {
                        viewModel.updateApkOrder(userID, mAdapter.getItems())
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error observing sort data: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in initData: ${e.message}")
        }
    }

    override fun onDestroyView() {
        try {
            if (serviceCallbackPending) {
                serviceCallbackPending = false
                try {
                    BlackBoxCore.get()
                        .removeServiceAvailableCallback(serviceAvailableCallback)
                } catch (_: Exception) {
                }
            }
            appActionsSheet?.dismiss()
            appActionsSheet = null
            popupMenu?.dismiss()
            popupMenu = null
            viewBinding.recyclerView.itemAnimator = null
            viewBinding.recyclerView.layoutAnimation = null
            // Next view starts from a fresh StateView, so the empty
            // state must be allowed to show/animate once again.
            emptyStateShown = false
        } catch (_: Exception) {
        }
        super.onDestroyView()
    }

    override fun onStop() {
        try {
            super.onStop()
            viewModel.resultLiveData.value = null
            viewModel.launchLiveData.value = null
        } catch (e: Exception) {
            Log.e(TAG, "Error in onStop: ${e.message}")
        }
    }

    private fun unInstallApk(info: AppInfo) {
        try {
            val dlg = AlertDialog.Builder(requireContext())
                .setTitle(R.string.uninstall_app)
                .setMessage(getString(R.string.uninstall_app_hint, info.name))
                .setPositiveButton(R.string.done) { _, _ ->
                    try {
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "delete")
                        showLoading()
                        viewModel.unInstall(info.packageName, userID)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error uninstalling app: ${e.message}")
                        hideLoading()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .create()
            dlg.setOnShowListener { com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg, isError = true) }
            dlg.show()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing uninstall dialog: ${e.message}")
        }
    }

    private fun stopApk(info: AppInfo) {
        try {
            val dlg = AlertDialog.Builder(requireContext())
                .setTitle(R.string.app_stop)
                .setMessage(getString(R.string.app_stop_hint, info.name))
                .setPositiveButton(R.string.done) { _, _ ->
                    try {
                        BlackBoxCore.get().stopPackage(info.packageName, userID)
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_off")
                        toast(getString(R.string.is_stop, info.name))
                    } catch (e: Exception) {
                        Log.e(TAG, "Error stopping app: ${e.message}")
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .create()
            dlg.setOnShowListener { com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg) }
            dlg.show()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing stop dialog: ${e.message}")
        }
    }

    private fun clearApk(info: AppInfo) {
        try {
            val dlg = AlertDialog.Builder(requireContext())
                .setTitle(R.string.app_clear)
                .setMessage(getString(R.string.app_clear_hint, info.name))
                .setPositiveButton(R.string.done) { _, _ ->
                    try {
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "delete")
                        showLoading()
                        viewModel.clearApkData(info.packageName, userID)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error clearing app data: ${e.message}")
                        hideLoading()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .create()
            dlg.setOnShowListener { com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg, isError = true) }
            dlg.show()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing clear dialog: ${e.message}")
        }
    }

    private fun showFreezeOptions(info: AppInfo) {
        try {
            val dlg = AlertDialog.Builder(requireContext())
                    .setTitle(R.string.app_freeze_options)
                    .setMessage(getString(R.string.app_freeze_options_hint, info.name))
                    .setPositiveButton("Yes") { _, _ ->
                        AppFreezeManager.setExcludedFromAutoFreeze(
                                info.packageName,
                                userID,
                                true
                        )
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_on")
                        requireContext().toast(
                                getString(
                                        R.string.app_excluded_from_auto_freeze_enabled
                                )
                        )
                    }
                    .setNegativeButton("No") { _, _ ->
                        AppFreezeManager.setExcludedFromAutoFreeze(
                                info.packageName,
                                userID,
                                false
                        )
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_off")
                        requireContext().toast(
                                getString(R.string.app_excluded_from_auto_freeze_disabled)
                        )
                    }
                    .setNeutralButton(R.string.app_freeze_now) { _, _ ->
                        try {
                            BlackBoxCore.get().stopPackage(info.packageName, userID)
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "toggle_off")
                            requireContext().toast(getString(R.string.app_is_frozen, info.name))
                        } catch (e: Exception) {
                            Log.e(TAG, "Error freezing app: ${e.message}")
                            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
                            toast(R.string.start_fail)
                        }
                    }
                    .create()
            dlg.setOnShowListener { com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg) }
            dlg.show()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing freeze options: ${e.message}")
        }
    }

    private fun showModuleScopes(info: AppInfo) {
        try {
            val modules = ModuleManager.getModules()
            if (modules.isEmpty()) {
                com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
                toast(R.string.module_scope_no_modules)
                return
            }

            val labels = modules.map { "${it.name} (${it.packageName})" }.toTypedArray()
            val checked = BooleanArray(modules.size) { index ->
                ModuleManager.isScopedForApplication(modules[index].packageName, info.packageName, userID)
            }
            val dlg = AlertDialog.Builder(requireContext())
                .setTitle(R.string.module_scope_for_app)
                .setMessage(getString(R.string.module_scope_for_app_hint, info.name, userID))
                .setMultiChoiceItems(labels, checked) { _, index, enabled ->
                    checked[index] = enabled
                    com.onebitmonochrome.blacksbbox.util.LainSounds.play(
                        requireContext(),
                        if (enabled) "toggle_on" else "toggle_off"
                    )
                }
                .setPositiveButton(R.string.done) { _, _ ->
                    try {
                        modules.forEachIndexed { index, module ->
                            ModuleManager.setScopeForApplication(
                                module.packageName,
                                info.packageName,
                                userID,
                                checked[index]
                            )
                        }
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "success")
                        toast(R.string.module_scope_saved)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error saving module scope: ${e.message}", e)
                        com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
                        toast(R.string.module_scope_failed)
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .create()
            dlg.setOnShowListener { com.onebitmonochrome.blacksbbox.view.ui.OrionChrome.styleAlertDialog(dlg) }
            dlg.show()
        } catch (e: Exception) {
            Log.e(TAG, "Error showing module scope dialog: ${e.message}", e)
            com.onebitmonochrome.blacksbbox.util.LainSounds.play(requireContext(), "error")
            toast(R.string.module_scope_failed)
        }
    }

    fun installApk(source: String) {
        try {
            showLoading()
            viewModel.install(source, userID)
        } catch (e: Exception) {
            Log.e(TAG, "Error installing APK: ${e.message}")
            hideLoading()
        }
    }

    private fun scanUser() {
        try {
            (requireActivity() as? MainActivity)?.scanUser()
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning user: ${e.message}")
        }
    }

    private fun showLoading() {
        try {
            if(requireActivity() is LoadingActivity){
                (requireActivity() as LoadingActivity).showLoading()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing loading: ${e.message}")
        }
    }

    private fun hideLoading() {
        try {
            if(requireActivity() is LoadingActivity){
                (requireActivity() as LoadingActivity).hideLoading()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error hiding loading: ${e.message}")
        }
    }
}
