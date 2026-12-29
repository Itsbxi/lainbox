package com.onebitmonochrome.blacksbbox.view.patch

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.ui.MorphingLoaderView
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.core.patch.PatchRegistry
import top.niunaijun.blackbox.core.xposed.VirtualRootManager

/**
 * Discovery: browse Morphe & ReVanced bundles and supported apps from
 * the Patch Bundle Registry, inside Orion Hero + 32dp Rounded Sheet.
 */
class DiscoveryActivity : BaseActivity() {

    private var userId: Int = 0
    private var packageName: String = ""
    private lateinit var container: LinearLayout

    private var bundles: List<PatchRegistry.Bundle> = emptyList()
    private var status: String = "Loading registry…"
    private var busy: Boolean = false
    private var filtersOpen: Boolean = true

    private var appsTab: Boolean = false
    private var sourceFilter: String = ""
    private var typeFilter: String = ""
    private var versionFilter: String = ""
    private var channel: String = "Latest"
    private var packageQuery: String = ""
    private var bundleQuery: String = ""

    private var progressKey: String = ""
    private var progressDone: Long = 0
    private var progressTotal: Long = -1
    private var progressBarRef: ProgressBar? = null
    private var progressTextRef: TextView? = null
    private var lastProgressUi: Long = 0
    private val cancelDownload = AtomicBoolean(false)
    private val importedKeys = mutableSetOf<String>()
    private val importedNames = mutableMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LainUi.apply(this)
        userId = intent.getIntExtra(EXTRA_USER_ID, 0)
        packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: ""

        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(container)
        }
        setContentView(
            OrionChrome.wrapProgrammaticScreen(
                activity = this,
                title = "Discovery",
                badgeText = "REGISTRY",
                heroTitle = "Discovery",
                heroSubtitle = "Browse Morphe & ReVanced bundles and apps",
                content = scroll,
                topActions = arrayOf(
                    "↻" to {
                        LainSounds.play(this, "tap")
                        load()
                    },
                    "⧩" to {
                        LainSounds.play(this, "tap")
                        filtersOpen = !filtersOpen
                        render()
                    },
                    "◎" to {
                        LainSounds.play(this, "navigation")
                        openUrl(PatchRegistry.REGISTRY_URL)
                    }
                )
            )
        )
        render()
        load()
    }

    private fun bundleKey(b: PatchRegistry.Bundle): String =
        b.downloadUrl.ifEmpty { b.title() }

    private fun onProgress(key: String, done: Long, total: Long) {
        progressKey = key
        progressDone = done
        progressTotal = total
        val now = System.currentTimeMillis()
        if (now - lastProgressUi < 120 && total <= 0 || done < total &&
            now - lastProgressUi < 120
        ) return
        lastProgressUi = now
        runOnUiThread {
            val bar = progressBarRef ?: return@runOnUiThread
            val label = progressTextRef ?: return@runOnUiThread
            applyProgress(bar, label)
        }
    }

    private fun applyProgress(bar: ProgressBar, label: TextView) {
        if (progressTotal > 0) {
            bar.isIndeterminate = false
            bar.max = 100
            val pct = (progressDone * 100 / progressTotal)
                .toInt().coerceIn(0, 100)
            bar.progress = pct
            label.text = "$pct% · ${mb(progressDone)} / " +
                "${mb(progressTotal)} MB"
        } else {
            bar.isIndeterminate = true
            label.text = "${mb(progressDone)} MB downloaded…"
        }
    }

    private fun mb(bytes: Long): String =
        String.format(Locale.US, "%.1f", bytes / 1048576.0)

    private fun load() {
        if (busy) return
        busy = true
        cancelDownload.set(false)
        progressKey = "registry"
        progressDone = 0
        progressTotal = -1
        status = "Loading registry…"
        render()
        lifecycleScope.launch {
            try {
                val fetched = withContext(Dispatchers.IO) {
                    PatchRegistry.fetchDiscovery(
                        bundleQuery,
                        { done, total ->
                            onProgress("registry", done, total)
                        },
                        cancelDownload
                    )
                }
                bundles = fetched
                status = "${fetched.size} bundle release(s) in registry"
                LainSounds.play(this@DiscoveryActivity, "success")
            } catch (t: CancellationException) {
                throw t
            } catch (t: Exception) {
                status = "Registry failed: ${t.message ?: ""}"
                LainSounds.play(this@DiscoveryActivity, "error")
            } finally {
                busy = false
                progressKey = ""
            }
            if (!isFinishing && !isDestroyed) render()
        }
    }

    private fun filtered(): List<PatchRegistry.Bundle> {
        var out = bundles.filter { b ->
            (sourceFilter.isEmpty() || b.sourceName == sourceFilter) &&
                (typeFilter.isEmpty() ||
                    b.ecosystem.equals(typeFilter, true) ||
                    b.bundleType.equals(typeFilter, true) ||
                    b.fileName().endsWith(typeFilter, true)) &&
                (versionFilter.isEmpty() || b.version == versionFilter) &&
                (packageQuery.isEmpty() || b.packages.any {
                    it.contains(packageQuery, true)
                }) &&
                (bundleQuery.isEmpty() ||
                    b.title().contains(bundleQuery, true) ||
                    b.sourceDescription.contains(bundleQuery, true))
        }
        out = when (channel) {
            "Release" -> out.filter { !it.prerelease }
            "Pre-release" -> out.filter { it.prerelease }
            "Latest" -> {
                val seen = HashSet<String>()
                out.filter { seen.add(it.sourceUrl.ifEmpty { it.sourceName }) }
            }
            else -> out
        }
        return out
    }

    private fun render() {
        if (!::container.isInitialized) return
        LainUi.apply(this)
        container.removeAllViews()
        progressBarRef = null
        progressTextRef = null
        container.addView(filterCard())
        if (progressKey == "registry") {
            container.addView(progressBlock("Loading registry…"))
        }
        container.addView(text(status, 12.5f, MUTED, top = 12, bottom = 4, mono = true))
        if (appsTab) renderApps() else renderBundles()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (t: Exception) {
            LainSounds.play(this, "error")
            Toast.makeText(this, url, Toast.LENGTH_LONG).show()
        }
    }

    private fun filterCard(): LinearLayout {
        val card = card(OrionChrome.CardRole.INDIGO_SOFT, topMargin = 0)
        val segRow = row()
        segRow.gravity = Gravity.CENTER_VERTICAL
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = LainUi.round(this@DiscoveryActivity, PILL_BG, 999)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        pill.addView(segment("Bundles", !appsTab) {
            LainSounds.play(this, "tap")
            appsTab = false
            render()
        })
        pill.addView(segment("Apps", appsTab) {
            LainSounds.play(this, "tap")
            appsTab = true
            render()
        })
        segRow.addView(pill)
        segRow.addView(icon("↺") {
            LainSounds.play(this, "tap")
            sourceFilter = ""; typeFilter = ""; versionFilter = ""
            channel = "Latest"; render()
        })
        segRow.addView(icon(if (filtersOpen) "⌃" else "⌄") {
            LainSounds.play(this, "tap")
            filtersOpen = !filtersOpen; render()
        })
        card.addView(segRow)

        if (packageName.isNotEmpty()) {
            val active = packageQuery == packageName && !appsTab
            card.addView(MaterialButton(this).apply {
                text = if (active)
                    "✓ Showing patches for $packageName — tap to show all"
                else "🔍 Patches for $packageName"
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
                setOnClickListener {
                    LainSounds.play(this@DiscoveryActivity, "tap")
                    if (active) {
                        packageQuery = ""
                    } else {
                        packageQuery = packageName
                        appsTab = false
                        channel = "All"
                    }
                    render()
                }
                OrionChrome.stylePillButton(this, primaryLime = active, primaryIndigo = !active)
            })
        }
        if (!filtersOpen) return card

        val filters = row()
        filters.setPadding(0, dp(12), 0, 0)
        filters.addView(chip(filterLabel("Source", sourceFilter), sourceFilter.isNotEmpty()) {
            LainSounds.play(this, "tap")
            pick("Source", listOf("") + bundles.map { it.sourceName }
                .filter { it.isNotEmpty() }.distinct().sorted()) {
                sourceFilter = it; render()
            }
        })
        filters.addView(chip(
            filterLabel("Bundle type", typeFilter), typeFilter.isNotEmpty()
        ) {
            LainSounds.play(this, "tap")
            pick("Bundle type",
                listOf("", "morphe", "revanced", ".mpp", ".rvp")) {
                typeFilter = it; render()
            }
        })
        card.addView(filters)
        val filters2 = row()
        filters2.setPadding(0, dp(8), 0, 0)
        filters2.addView(chip(
            filterLabel("Bundle version", versionFilter), versionFilter.isNotEmpty()
        ) {
            LainSounds.play(this, "tap")
            pick("Bundle version", listOf("") + bundles.map { it.version }
                .filter { it.isNotEmpty() }.distinct()) {
                versionFilter = it; render()
            }
        })
        card.addView(filters2)

        card.addView(searchBox("Search packages", packageQuery) {
            LainSounds.play(this, "tap")
            packageQuery = it; render()
        })
        card.addView(searchBox("Search bundles", bundleQuery) {
            LainSounds.play(this, "tap")
            bundleQuery = it; load()
        })

        val channels = row()
        channels.setPadding(0, dp(12), 0, 0)
        for (name in listOf("All", "Latest", "Release")) {
            channels.addView(channelChip(name))
        }
        card.addView(channels)
        val channels2 = row()
        channels2.setPadding(0, dp(8), 0, 0)
        channels2.addView(channelChip("Pre-release"))
        card.addView(channels2)
        return card
    }

    private fun segment(
        label: String, selected: Boolean, onClick: () -> Unit
    ): TextView = TextView(this).apply {
        text = label
        textSize = 15f
        gravity = Gravity.CENTER
        minimumHeight = dp(48)
        typeface = LainUi.font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
        setTextColor(if (selected) Color.WHITE else MUTED)
        background = LainUi.round(this@DiscoveryActivity, if (selected) PILL_SEL else Color.TRANSPARENT, 999)
        setPadding(dp(8), dp(10), dp(8), dp(10))
        layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        OrionChrome.wirePressAndSound(this, "tap")
        setOnClickListener { onClick() }
    }

    private fun channelChip(name: String): TextView =
        chip(if (channel == name) "✓ $name" else name,
            channel == name) {
            LainSounds.play(this, "tap")
            channel = name
            render()
        }

    private fun chip(
        label: String, selected: Boolean, onClick: () -> Unit
    ): TextView = TextView(this).apply {
        text = label
        textSize = 13.5f
        gravity = Gravity.CENTER
        minimumHeight = dp(48)
        typeface = LainUi.font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
        setTextColor(if (selected) LainUi.ON_LIME else TEXT)
        background = LainUi.round(this@DiscoveryActivity, if (selected) LainUi.LIME else PILL_BG, 999)
        setPadding(dp(16), dp(8), dp(16), dp(8))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(8) }
        OrionChrome.wirePressAndSound(this, "tap")
        setOnClickListener { onClick() }
    }

    private fun searchBox(
        hintText: String, value: String, onSearch: (String) -> Unit
    ): LinearLayout {
        val box = row()
        box.gravity = Gravity.CENTER_VERTICAL
        box.background = OrionChrome.orionCardDrawable(this, OrionChrome.CardRole.SURFACE, 999)
        box.setPadding(dp(16), dp(2), dp(12), dp(2))
        box.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(10) }
        box.addView(TextView(this).apply {
            text = "⌕"
            textSize = 20f
            setTextColor(MUTED)
            setPadding(0, 0, dp(10), 0)
        })
        val input = EditText(this).apply {
            hint = hintText
            setText(value)
            setSingleLine(true)
            setTextColor(TEXT)
            setHintTextColor(MUTED)
            typeface = LainUi.font(context)
            textSize = 15f
            background = null
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEARCH) {
                    onSearch(text.toString().trim()); true
                } else false
            }
            setOnFocusChangeListener { _, hasFocus ->
                if (!hasFocus) {
                    val typed = text.toString().trim()
                    if (hintText.contains("packages")) {
                        packageQuery = typed
                    } else {
                        bundleQuery = typed
                    }
                }
            }
        }
        box.addView(input)
        return box
    }

    private fun progressBlock(title: String): LinearLayout {
        val block = card(OrionChrome.CardRole.LIME_SOFT)
        block.addView(
            MorphingLoaderView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
                    .apply { gravity = Gravity.CENTER_HORIZONTAL }
            })
        block.addView(text(title, 14f, TEXT, bold = true, bottom = 6))
        val bar = ProgressBar(
            this, null, android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(10)
            )
        }
        LainUi.styleTree(this, bar)
        val label = text("", 12.5f, MUTED, top = 6, mono = true)
        progressBarRef = bar
        progressTextRef = label
        applyProgress(bar, label)
        block.addView(bar)
        val bottom = row()
        bottom.gravity = Gravity.CENTER_VERTICAL
        label.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        bottom.addView(label)
        bottom.addView(chip("Cancel", false) {
            LainSounds.play(this, "delete")
            cancelDownload.set(true)
            status = "Cancelling…"
        })
        block.addView(bottom)
        return block
    }

    private fun renderApps() {
        val apps = filtered().flatMap { it.packages }
            .groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }
        if (apps.isEmpty() && !busy) {
            container.addView(text("No supported apps match.", 14f, MUTED))
        }
        apps.forEachIndexed { idx, (pkg, count) ->
            val card = card(if (idx % 2 == 0) OrionChrome.CardRole.INDIGO_SOFT else OrionChrome.CardRole.SURFACE)
            card.addView(text(pkg, 15.5f, TEXT, bold = true, mono = true))
            card.addView(text(
                "$count bundle release(s)", 13f, MUTED, top = 4
            ))
            OrionChrome.wirePressAndSound(card, "tap")
            card.setOnClickListener {
                LainSounds.play(this, "tap")
                packageQuery = pkg
                appsTab = false
                render()
            }
            container.addView(card)
        }
    }

    private fun renderBundles() {
        val results = filtered()
        container.addView(text(
            "${results.size} bundle(s) shown", 13f, MUTED,
            bottom = 4, bold = true
        ))
        if (results.isEmpty() && !busy) {
            container.addView(text(
                "No bundles match. Clear Search packages to browse all.",
                14f, MUTED
            ))
        }
        results.forEachIndexed { idx, bundle ->
            val key = bundleKey(bundle)
            val alreadyAdded = key in importedKeys
            val role = when {
                alreadyAdded -> OrionChrome.CardRole.LIME_SOFT
                idx % 2 == 0 -> OrionChrome.CardRole.INDIGO_SOFT
                else -> OrionChrome.CardRole.SURFACE
            }
            val card = card(role)
            val head = row()
            head.gravity = Gravity.CENTER_VERTICAL
            head.addView(TextView(this).apply {
                text = bundle.sourceName.firstOrNull()
                    ?.uppercase() ?: "B"
                textSize = 18f
                gravity = Gravity.CENTER
                typeface = LainUi.font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
                setTextColor(LainUi.badgeFg(idx))
                background = LainUi.badge(this@DiscoveryActivity, idx)
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            })
            val titles = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), 0, 0, 0)
            }
            titles.addView(text(bundle.title(), 16.5f, TEXT, bold = true))
            titles.addView(text(
                bundle.subtitle(), 12f, MUTED, top = 4
            ))
            head.addView(titles)
            card.addView(head)
            val downloading = progressKey == key
            if (downloading) {
                card.addView(progressBlock(
                    "Downloading ${bundle.fileName()}…"
                ))
            } else {
                val button = MaterialButton(this).apply {
                    text = if (alreadyAdded)
                        if (packageName.isEmpty())
                            "✓ Added to library"
                        else "✓ Added to patch list"
                    else if (packageName.isEmpty())
                        "Download to library"
                    else "Download + import"
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(12) }
                    isEnabled = !busy && !alreadyAdded
                    alpha = if (busy || alreadyAdded) 0.65f else 1f
                    setOnClickListener {
                        LainSounds.play(this@DiscoveryActivity, "tap")
                        confirmImport(bundle)
                    }
                }
                OrionChrome.stylePillButton(
                    button,
                    primaryLime = alreadyAdded,
                    primaryIndigo = !alreadyAdded
                )
                card.addView(button)
            }
            container.addView(card)
        }
    }

    private fun confirmImport(bundle: PatchRegistry.Bundle) {
        val compatible = packageName.isEmpty() ||
            bundle.packages.isEmpty() ||
            bundle.packages.contains(packageName)
        if (compatible) {
            importBundle(bundle)
            return
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(bundle.title())
            .setMessage(
                "Registry lists this bundle for " +
                    bundle.packages.joinToString(", ") +
                    ", not $packageName. Import anyway?"
            )
            .setPositiveButton("Import anyway") { _, _ ->
                LainSounds.play(this, "tap")
                importBundle(bundle)
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                LainSounds.play(this, "tap")
            }
            .show()
        OrionChrome.styleAlertDialog(dialog)
    }

    private fun importBundle(bundle: PatchRegistry.Bundle) {
        busy = true
        cancelDownload.set(false)
        progressKey = bundleKey(bundle)
        progressDone = 0
        progressTotal = -1
        status = "Downloading ${bundle.fileName()}…"
        render()
        lifecycleScope.launch {
            try {
                val info = withContext(Dispatchers.IO) {
                    val imported = if (packageName.isEmpty()) {
                        PatchRegistry.downloadToLibrary(
                            bundle,
                            { done, total ->
                                onProgress(bundleKey(bundle), done, total)
                            },
                            cancelDownload
                        )
                    } else {
                        val info = PatchRegistry.downloadAndImport(
                            bundle, userId, packageName,
                            { done, total ->
                                onProgress(bundleKey(bundle), done, total)
                            },
                            cancelDownload
                        )
                        if (!VirtualRootManager.isEnabledSafe(
                                userId, packageName
                            )
                        ) {
                            VirtualRootManager.setEnabled(
                                userId, packageName, true
                            )
                        }
                        info
                    }
                    imported
                }
                importedKeys.add(bundleKey(bundle))
                importedNames[bundleKey(bundle)] = info.name
                status = if (packageName.isEmpty())
                    "✓ Added to library: ${info.name}"
                else "✓ Added to patch list: ${info.name} " +
                    "(${info.ruleCount} rule(s), enabled)"
                LainSounds.play(this@DiscoveryActivity, "success")
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(
                        this@DiscoveryActivity, status, Toast.LENGTH_LONG
                    ).show()
                    val dialog = AlertDialog.Builder(this@DiscoveryActivity)
                        .setTitle("✓ Patch added")
                        .setMessage(
                            if (packageName.isEmpty())
                                "${info.name} was downloaded into " +
                                    "the Patches Manager library. " +
                                    "Add it from any app's Patch " +
                                    "screen without downloading again."
                            else "${info.name} was downloaded and added " +
                                "to the patch list for $packageName " +
                                "(enabled). Build the overlay from " +
                                "the Patch screen to apply it."
                        )
                        .setPositiveButton(if (packageName.isEmpty()) "View library" else "View patches") { _, _ ->
                            LainSounds.play(this@DiscoveryActivity, "navigation")
                            finish()
                        }
                        .setNegativeButton("Stay in Discovery") { _, _ ->
                            LainSounds.play(this@DiscoveryActivity, "tap")
                        }
                        .show()
                    OrionChrome.styleAlertDialog(dialog)
                }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                status = "Import failed: " +
                    (t.message ?: t.javaClass.simpleName)
                LainSounds.play(this@DiscoveryActivity, "error")
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(
                        this@DiscoveryActivity, status, Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                busy = false
                progressKey = ""
            }
            if (!isFinishing && !isDestroyed) render()
        }
    }

    private fun pick(
        title: String,
        options: List<String>,
        onPick: (String) -> Unit
    ) {
        val labels = options.map { if (it.isEmpty()) "All" else it }
            .toTypedArray()
        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(labels) { _, which ->
                LainSounds.play(this, "tap")
                onPick(options[which])
            }
            .show()
        OrionChrome.styleAlertDialog(dialog)
    }

    private fun filterLabel(name: String, value: String): String =
        if (value.isEmpty()) name else "$name: $value"

    private fun card(
        role: OrionChrome.CardRole = OrionChrome.CardRole.INDIGO_SOFT,
        topMargin: Int = 12
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = OrionChrome.orionCardDrawable(this@DiscoveryActivity, role, 24)
        setPadding(dp(16), dp(16), dp(16), dp(16))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { this.topMargin = dp(topMargin) }
    }

    private fun row(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun icon(glyph: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = glyph
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(TEXT)
            typeface = LainUi.font(context)?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            background = LainUi.round(this@DiscoveryActivity, LainUi.CARD, 999)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                marginStart = dp(6)
            }
            isClickable = true
            isFocusable = true
            OrionChrome.wirePressAndSound(this, "tap")
            setOnClickListener { onClick() }
        }

    private fun text(
        value: String,
        size: Float,
        color: Int,
        top: Int = 0,
        bottom: Int = 0,
        bold: Boolean = false,
        mono: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        typeface = (if (mono) LainUi.monoFont(context) else LainUi.font(context))?.let {
            if (bold) Typeface.create(it, Typeface.BOLD) else it
        } ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        setPadding(0, dp(top), 0, dp(bottom))
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_USER_ID = "userID"
        private const val EXTRA_PACKAGE = "packageName"
        private val PILL_BG: Int get() = LainUi.PILL_BG
        private val PILL_SEL: Int get() = LainUi.PILL_SEL
        private val TEXT: Int get() = LainUi.TEXT
        private val MUTED: Int get() = LainUi.MUTED

        fun start(context: Context, userId: Int, packageName: String) {
            context.startActivity(
                Intent(context, DiscoveryActivity::class.java).apply {
                    putExtra(EXTRA_USER_ID, userId)
                    putExtra(EXTRA_PACKAGE, packageName)
                }
            )
        }
    }
}
