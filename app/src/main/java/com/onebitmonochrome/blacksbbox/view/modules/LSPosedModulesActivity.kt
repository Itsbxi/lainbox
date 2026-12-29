package com.onebitmonochrome.blacksbbox.view.modules

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.databinding.ActivityXpBinding
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.xposed.ModuleManager

class LSPosedModulesActivity : BaseActivity() {
    private val binding: ActivityXpBinding by inflate()
    private lateinit var adapter: ModuleAdapter
    private var pendingExportText = ""

    private val importApk = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val loadingView = layoutInflater.inflate(R.layout.dialog_loading, null)
        val progress = AlertDialog.Builder(this)
            .setView(loadingView)
            .setCancelable(false)
            .create()
        progress.window?.setBackgroundDrawableResource(android.R.color.transparent)
        progress.show()
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { ModuleManager.importModule(it) }
                        ?: throw IllegalStateException("Unable to open the selected APK")
                }
                LainSounds.play(this@LSPosedModulesActivity, "success")
                refresh()
                Toast.makeText(this@LSPosedModulesActivity, "Module imported", Toast.LENGTH_SHORT).show()
            } catch (t: Exception) {
                LainSounds.play(this@LSPosedModulesActivity, "error")
                Toast.makeText(this@LSPosedModulesActivity, "Import failed: ${t.message}", Toast.LENGTH_LONG).show()
            } finally {
                progress.dismiss()
            }
        }
    }

    private val exportLogs = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) saveText(uri, pendingExportText, "Module logs exported") }

    private val exportBackup = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                try {
                    val json = withContext(Dispatchers.IO) { ModuleManager.createBackupJson() }
                    saveText(uri, json, "Module settings backup exported")
                } catch (e: Exception) {
                    LainSounds.play(this@LSPosedModulesActivity, "error")
                    Toast.makeText(this@LSPosedModulesActivity, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private val importBackup = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                try {
                    val restored = withContext(Dispatchers.IO) {
                        val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: throw IllegalStateException("Unable to open the selected backup")
                        ModuleManager.restoreBackupJson(json)
                    }
                    LainSounds.play(this@LSPosedModulesActivity, "success")
                    refresh()
                    Toast.makeText(
                        this@LSPosedModulesActivity,
                        "Restored settings for $restored installed module(s)",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (e: Exception) {
                    LainSounds.play(this@LSPosedModulesActivity, "error")
                    Toast.makeText(this@LSPosedModulesActivity, "Restore failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        initToolbar(binding.toolbarLayout.toolbar, R.string.modules_lsposed, true)
        OrionChrome.applyHeroAndSheet(
            root = binding.xpRoot,
            toolbar = binding.toolbarLayout.toolbar,
            heroCard = binding.heroCard,
            heroBadge = binding.heroBadge,
            heroTitle = binding.heroTitle,
            heroSubtitle = binding.heroSubtitle,
            sheetCard = binding.contentCard
        )
        OrionChrome.stylePillButton(binding.logsButton)
        OrionChrome.stylePillButton(binding.backupButton)
        OrionChrome.stylePillButton(binding.restoreButton, primaryIndigo = true)

        LainUi.apply(this)
        binding.fab.backgroundTintList = ColorStateList.valueOf(LainUi.LIME)
        binding.fab.imageTintList = ColorStateList.valueOf(LainUi.ON_LIME)
        OrionChrome.wirePressAndSound(binding.fab, "tap")
        val baseFabMargin = (binding.fab.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: LainUi.dp(this, 28)
        ViewCompat.setOnApplyWindowInsetsListener(binding.fab) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            (v.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.bottomMargin = baseFabMargin + bars.bottom
                v.layoutParams = lp
            }
            insets
        }
        ViewCompat.requestApplyInsets(binding.fab)

        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = ModuleAdapter(
            onToggle = { info, enabled ->
                LainSounds.play(this, if (enabled) "toggle_on" else "toggle_off")
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            ModuleManager.setEnabled(info.packageName, enabled)
                        }
                    } catch (e: Exception) {
                        LainSounds.play(this@LSPosedModulesActivity, "error")
                        Toast.makeText(this@LSPosedModulesActivity, "Could not update module state: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                    refresh()
                }
            },
            onScope = ::showScope,
            onRemove = ::removeModule,
            onLogs = ::showLogs
        )
        binding.recyclerView.adapter = adapter
        binding.fab.setOnClickListener {
            LainSounds.play(this, "tap")
            importApk.launch(arrayOf("application/vnd.android.package-archive"))
        }
        binding.fab.contentDescription = getString(R.string.module_import)
        binding.logsButton.setOnClickListener {
            LainSounds.play(this, "tap")
            showLogs()
        }
        binding.backupButton.setOnClickListener {
            LainSounds.play(this, "tap")
            exportBackup.launch("lsposed-module-settings.json")
        }
        binding.restoreButton.setOnClickListener {
            LainSounds.play(this, "tap")
            importBackup.launch(arrayOf("application/json", "text/*"))
        }
        refresh()
    }

    private fun saveText(uri: Uri, text: String, message: String) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
                        ?: throw IllegalStateException("Unable to open the selected output file")
                }
                LainSounds.play(this@LSPosedModulesActivity, "success")
                Toast.makeText(this@LSPosedModulesActivity, message, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                LainSounds.play(this@LSPosedModulesActivity, "error")
                Toast.makeText(this@LSPosedModulesActivity, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized) refresh()
    }

    private fun refresh() {
        lifecycleScope.launch {
            try {
                val modules = withContext(Dispatchers.IO) {
                    ModuleManager.recoverImportedModules()
                    ModuleManager.registerInstalledGuestModules()
                    ModuleManager.getModules()
                }
                adapter.submit(ArrayList(modules))
                val activeCount = modules.count { it.enabled }
                binding.heroSubtitle.text = "$activeCount active · ${modules.size} installed"
                binding.emptyView.visibility = if (modules.isEmpty()) View.VISIBLE else View.GONE
                binding.recyclerView.visibility = if (modules.isEmpty()) View.GONE else View.VISIBLE
            } catch (e: Exception) {
                LainSounds.play(this@LSPosedModulesActivity, "error")
                Toast.makeText(this@LSPosedModulesActivity, "Could not load modules: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun removeModule(info: ModuleManager.ModuleInfo) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.module_remove)
            .setMessage(info.name)
            .setPositiveButton(R.string.done) { _, _ ->
                LainSounds.play(this, "delete")
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) { ModuleManager.removeModule(info.packageName) }
                        refresh()
                    } catch (e: Exception) {
                        LainSounds.play(this@LSPosedModulesActivity, "error")
                        Toast.makeText(this@LSPosedModulesActivity, "Could not remove module: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                LainSounds.play(this, "tap")
            }
            .show()
        OrionChrome.styleAlertDialog(dialog)
    }

    private fun showLogs() {
        lifecycleScope.launch {
            try {
                val logs = withContext(Dispatchers.IO) { ModuleManager.getLogs() }
                val filter = EditText(this@LSPosedModulesActivity).apply {
                    hint = getString(R.string.module_filter_logs)
                    setSingleLine(true)
                    OrionChrome.styleInput(this)
                }
                val logText = TextView(this@LSPosedModulesActivity).apply {
                    setTextIsSelectable(true)
                    setTextColor(LainUi.TEXT)
                    typeface = LainUi.monoFont(context)
                    textSize = 12f
                    setPadding(16, 12, 16, 8)
                }
                val scroll = ScrollView(this@LSPosedModulesActivity).apply {
                    addView(logText)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        (resources.displayMetrics.density * 340).toInt()
                    )
                }
                var displayedLogs = logs.joinToString("\n").ifEmpty { getString(R.string.module_no_logs) }
                fun render(query: String) {
                    displayedLogs = logs.filter { it.contains(query, ignoreCase = true) }
                        .joinToString("\n").ifEmpty { getString(R.string.module_no_matching_logs) }
                    logText.text = displayedLogs
                }
                val content = LinearLayout(this@LSPosedModulesActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(36, 12, 36, 0)
                    addView(filter)
                    addView(scroll)
                }
                filter.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        render(s?.toString().orEmpty())
                    }
                    override fun afterTextChanged(s: Editable?) = Unit
                })
                logText.text = displayedLogs
                val dialog = AlertDialog.Builder(this@LSPosedModulesActivity)
                    .setTitle(R.string.module_logs)
                    .setView(content)
                    .setNegativeButton(R.string.done) { _, _ ->
                        LainSounds.play(this@LSPosedModulesActivity, "tap")
                    }
                    .setNeutralButton(R.string.module_copy_logs, null)
                    .setPositiveButton(R.string.module_export_logs, null)
                    .create()
                dialog.setOnShowListener {
                    OrionChrome.styleAlertDialog(dialog)
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                        LainSounds.play(this@LSPosedModulesActivity, "success")
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Module logs", displayedLogs))
                        Toast.makeText(this@LSPosedModulesActivity, R.string.module_logs_copied, Toast.LENGTH_SHORT).show()
                    }
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        LainSounds.play(this@LSPosedModulesActivity, "tap")
                        pendingExportText = displayedLogs
                        exportLogs.launch("lsposed-module-logs.txt")
                    }
                }
                dialog.show()
            } catch (e: Exception) {
                LainSounds.play(this@LSPosedModulesActivity, "error")
                Toast.makeText(this@LSPosedModulesActivity, "Could not load module logs: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showScope(info: ModuleManager.ModuleInfo) {
        lifecycleScope.launch {
            val targets = try {
                withContext(Dispatchers.IO) {
                    val result = mutableListOf<ScopeTarget>()
                    for (user in BlackBoxCore.get().users) {
                        for (app in BlackBoxCore.get().getInstalledApplications(0, user.id)) {
                            result.add(
                                ScopeTarget(
                                    userId = user.id,
                                    packageName = app.packageName,
                                    label = "User ${user.id} • ${app.loadLabel(packageManager)} (${app.packageName})",
                                    enabled = ModuleManager.isScopedForApplication(
                                        info.packageName, app.packageName, user.id
                                    )
                                )
                            )
                        }
                    }
                    result.sortedBy { it.label.lowercase() }
                }
            } catch (e: Exception) {
                LainSounds.play(this@LSPosedModulesActivity, "error")
                Toast.makeText(this@LSPosedModulesActivity, "Could not load module scope: ${e.message}", Toast.LENGTH_LONG).show()
                return@launch
            }
            val labels = targets.map { it.label }.toTypedArray()
            val checked = BooleanArray(targets.size) { index -> targets[index].enabled }
            val dialog = AlertDialog.Builder(this@LSPosedModulesActivity)
                .setTitle(R.string.module_scope)
                .setMultiChoiceItems(labels, checked) { _, index, value ->
                    LainSounds.play(this@LSPosedModulesActivity, if (value) "toggle_on" else "toggle_off")
                    checked[index] = value
                }
                .setPositiveButton(R.string.done) { _, _ ->
                    lifecycleScope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                targets.forEachIndexed { index, target ->
                                    ModuleManager.setScopeForApplication(
                                        info.packageName,
                                        target.packageName,
                                        target.userId,
                                        checked[index]
                                    )
                                }
                            }
                            LainSounds.play(this@LSPosedModulesActivity, "success")
                            refresh()
                        } catch (e: Exception) {
                            LainSounds.play(this@LSPosedModulesActivity, "error")
                            Toast.makeText(this@LSPosedModulesActivity, "Could not save module scope: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
                .setNegativeButton(R.string.cancel) { _, _ ->
                    LainSounds.play(this@LSPosedModulesActivity, "tap")
                }
                .setNeutralButton(R.string.module_restart_selected, null)
                .create()
            dialog.setOnShowListener {
                OrionChrome.styleAlertDialog(dialog)
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    val selected = targets.filterIndexed { index, _ -> checked[index] }
                    if (selected.isEmpty()) {
                        LainSounds.play(this@LSPosedModulesActivity, "error")
                        Toast.makeText(this@LSPosedModulesActivity, R.string.module_select_apps_to_restart, Toast.LENGTH_SHORT).show()
                    } else {
                        lifecycleScope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    selected.forEach { target ->
                                        BlackBoxCore.getBActivityManager()
                                            .restartApp(target.packageName, target.userId)
                                    }
                                }
                                LainSounds.play(this@LSPosedModulesActivity, "launch")
                                Toast.makeText(
                                    this@LSPosedModulesActivity,
                                    getString(R.string.module_restart_requested, selected.size),
                                    Toast.LENGTH_SHORT
                                ).show()
                                dialog.dismiss()
                            } catch (e: Exception) {
                                LainSounds.play(this@LSPosedModulesActivity, "error")
                                Toast.makeText(
                                    this@LSPosedModulesActivity,
                                    "Could not restart selected apps: ${e.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            }
            dialog.show()
        }
    }

    private data class ScopeTarget(
        val userId: Int,
        val packageName: String,
        val label: String,
        val enabled: Boolean
    )

    companion object {
        fun start(context: Context, userId: Int) {
            val intent = Intent(context, LSPosedModulesActivity::class.java)
            intent.putExtra("userID", userId)
            context.startActivity(intent)
        }
    }

    private class ModuleAdapter(
        private val onToggle: (ModuleManager.ModuleInfo, Boolean) -> Unit,
        private val onScope: (ModuleManager.ModuleInfo) -> Unit,
        private val onRemove: (ModuleManager.ModuleInfo) -> Unit,
        private val onLogs: () -> Unit
    ) : RecyclerView.Adapter<ModuleAdapter.Holder>() {
        private val items = mutableListOf<ModuleManager.ModuleInfo>()

        fun submit(values: List<ModuleManager.ModuleInfo>) {
            items.clear()
            items.addAll(values)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, type: Int): Holder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_xp, parent, false)
            return Holder(view)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val info = items[position]
            val ctx = holder.itemView.context
            (holder.itemView as? MaterialCardView)?.let { card ->
                val role = if (info.enabled) {
                    OrionChrome.CardRole.LIME_SOFT
                } else if (position % 2 == 0) {
                    OrionChrome.CardRole.INDIGO_SOFT
                } else {
                    OrionChrome.CardRole.SURFACE
                }
                OrionChrome.styleCard(card, role, 24)
            }
            OrionChrome.wirePressAndSound(holder.itemView, "tap")
            LainUi.apply(ctx)
            holder.name.setTextColor(LainUi.TEXT)
            holder.desc.setTextColor(LainUi.MUTED)
            holder.name.text = info.name
            holder.icon.setImageDrawable(loadModuleIcon(ctx, info))
            holder.desc.text = buildString {
                val api = when {
                    info.format == "legacy" && info.legacyMinVersion >= 0 ->
                        "Legacy Xposed (min API ${info.legacyMinVersion})"
                    info.format == "legacy" -> "Legacy Xposed"
                    info.apiLevel >= 0 -> "API ${info.apiLevel}"
                    else -> "legacy API"
                }
                append("$api • ${info.version}\n${info.description.ifBlank { info.packageName }} • ${info.scopes.size} scoped app(s)")
                if (info.lastLoadStatus.isNotBlank()) append("\n${info.lastLoadStatus}")
                if (info.failureReason.isNotBlank()) append("\n${info.failureReason}")
            }
            holder.enable.setOnCheckedChangeListener(null)
            holder.enable.isChecked = info.enabled
            LainUi.styleOption(holder.enable)
            holder.enable.setOnCheckedChangeListener { _, checked -> onToggle(info, checked) }
            val showMenu: () -> Unit = {
                LainSounds.play(ctx, "tap")
                val dialog = AlertDialog.Builder(ctx)
                    .setTitle(info.name)
                    .setItems(arrayOf(
                        ctx.getString(R.string.module_scope),
                        ctx.getString(R.string.module_logs),
                        ctx.getString(R.string.module_remove)
                    )) { _, index ->
                        LainSounds.play(ctx, "tap")
                        when (index) {
                            0 -> onScope(info)
                            1 -> onLogs()
                            2 -> onRemove(info)
                        }
                    }.show()
                OrionChrome.styleAlertDialog(dialog)
            }
            holder.itemView.setOnClickListener { showMenu() }
            holder.itemView.setOnLongClickListener {
                showMenu()
                true
            }
        }

        private val iconCache = mutableMapOf<String, android.graphics.drawable.Drawable?>()

        private fun loadModuleIcon(
            context: Context,
            info: ModuleManager.ModuleInfo
        ): android.graphics.drawable.Drawable? {
            if (iconCache.containsKey(info.packageName)) return iconCache[info.packageName]
            val icon = try {
                val pm = context.packageManager
                val archive = pm.getPackageArchiveInfo(info.apkPath, 0)
                archive?.applicationInfo?.apply {
                    sourceDir = info.apkPath
                    publicSourceDir = info.apkPath
                }?.loadIcon(pm)
            } catch (t: Throwable) {
                null
            }
            iconCache[info.packageName] = icon
            return icon
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val icon: android.widget.ImageView = view.findViewById(R.id.icon)
            val name: TextView = view.findViewById(R.id.name)
            val desc: TextView = view.findViewById(R.id.desc)
            val enable: SwitchMaterial = view.findViewById(R.id.enable)
        }
    }
}
