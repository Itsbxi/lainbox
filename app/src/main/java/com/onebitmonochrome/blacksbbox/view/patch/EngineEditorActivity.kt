package com.onebitmonochrome.blacksbbox.view.patch

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Editable
import android.text.Spannable
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.BaseActivity
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.core.patch.PatchEngineUpdater
import top.niunaijun.blackbox.core.patch.PatchStore

/**
 * In-app code editor for the patch engine, inside Orion Hero + 32dp Rounded Sheet.
 */
class EngineEditorActivity : BaseActivity() {

    private var userId: Int = 0
    private var packageName: String = ""
    private lateinit var editor: EditText
    private lateinit var status: TextView
    private lateinit var targetSpinner: Spinner

    /** (label, file, isEngineScript) */
    private var targets: List<Triple<String, File, Boolean>> = emptyList()
    private var currentTarget = 0
    private var highlighting = false
    private var pendingStatus: String? = null
    private var loadGeneration = 0
    private var suppressSpinnerSfx = false

    private val exportFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val text = editor.text.toString()
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(text.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("cannot open file")
                }
                LainSounds.play(this@EngineEditorActivity, "success")
                toast("Exported")
            } catch (t: Exception) {
                LainSounds.play(this@EngineEditorActivity, "error")
                toast("Export failed: ${t.message}")
            }
        }
    }

    private val importFile = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            try {
                val name = queryDisplayName(uri) ?: "patch.txt"
                val bytes = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { input ->
                        readCapped(input, 20L * 1024 * 1024)
                    } ?: throw IllegalStateException("cannot open file")
                }
                val extracted = withContext(Dispatchers.IO) {
                    PatchStore.extractEditorText(bytes)
                }
                if (!extracted.fromZipPack) {
                    setEditorText(extracted.text)
                    status.text = "Imported $name — Validate, then Save / Apply"
                    LainSounds.play(this@EngineEditorActivity, "success")
                    return@launch
                }
                val filesLine = if (extracted.packFiles.isEmpty()) {
                    "no extra files"
                } else {
                    "pack files: " + extracted.packFiles.joinToString(", ")
                }
                try {
                    val info = withContext(Dispatchers.IO) {
                        PatchStore.importPatch(
                            ByteArrayInputStream(bytes), name,
                            userId, packageName
                        )
                    }
                    pendingStatus = "Imported zip pack ${info.name}: " +
                        "patch.txt extracted, $filesLine. " +
                        "Validate, then Save / Apply"
                    LainSounds.play(this@EngineEditorActivity, "success")
                    loadTargets(info.id)
                } catch (t: Exception) {
                    setEditorText(extracted.text)
                    status.text = "Zip pack: patch.txt extracted " +
                        "($filesLine) but pack not imported: " +
                        "${t.message}. Showing patch.txt only — " +
                        "do not Save over the engine script."
                    LainSounds.play(this@EngineEditorActivity, "error")
                }
            } catch (t: Exception) {
                status.text = "✗ import rejected: ${t.message}"
                LainSounds.play(this@EngineEditorActivity, "error")
                toast("Import failed: ${t.message}")
            }
        }
    }

    private fun readCapped(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException(
                    "file too large (limit ${maxBytes / (1024 * 1024)} MB)"
                )
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (t: Exception) {
            null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LainUi.apply(this)
        userId = intent.getIntExtra(EXTRA_USER_ID, 0)
        packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: ""
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: packageName
        title = "Engine Editor — $appName"

        val sheetContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }

        targetSpinner = Spinner(this).apply {
            background = LainUi.round(this@EngineEditorActivity, LainUi.PILL_BG, 18)
            minimumHeight = dp(48)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            OrionChrome.wireSoundOnly(this, "tap")
        }
        sheetContent.addView(targetSpinner)

        status = TextView(this).apply {
            textSize = 12.5f
            typeface = LainUi.monoFont(context) ?: Typeface.MONOSPACE
            setTextColor(LainUi.TEXT)
            background = OrionChrome.orionCardDrawable(context, OrionChrome.CardRole.INDIGO_SOFT, 16)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(10)
            }
        }
        sheetContent.addView(status)

        editor = EditText(this).apply {
            background = OrionChrome.orionCardDrawable(context, OrionChrome.CardRole.SURFACE, 20)
            setTextColor(LainUi.TEXT)
            setHintTextColor(LainUi.MUTED)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            typeface = LainUi.monoFont(context) ?: Typeface.MONOSPACE
            textSize = 13f
            gravity = Gravity.TOP or Gravity.START
            setHorizontallyScrolling(true)
            isSingleLine = false
            minLines = 16
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) = Unit

            override fun afterTextChanged(s: Editable?) {
                if (!highlighting && s != null) highlight(s)
            }
        })
        val scroll = ScrollView(this).apply { addView(editor) }
        sheetContent.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        fun buttonRow(vararg buttons: Button) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            buttons.forEachIndexed { idx, button ->
                row.addView(
                    button,
                    LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply {
                        if (idx < buttons.lastIndex) marginEnd = dp(6)
                    }
                )
            }
            sheetContent.addView(row)
        }

        val validateBtn = MaterialButton(this).apply {
            text = "Validate"
            setOnClickListener {
                LainSounds.play(this@EngineEditorActivity, "tap")
                validate()
            }
        }.also { OrionChrome.stylePillButton(it, primaryIndigo = true) }

        val saveBtn = MaterialButton(this).apply {
            text = "Save / Apply"
            setOnClickListener {
                LainSounds.play(this@EngineEditorActivity, "tap")
                save()
            }
        }.also { OrionChrome.stylePillButton(it, primaryLime = true) }

        val resetBtn = MaterialButton(this).apply {
            text = "Reset"
            setOnClickListener {
                LainSounds.play(this@EngineEditorActivity, "delete")
                reset()
            }
        }.also { OrionChrome.stylePillButton(it, danger = true) }

        buttonRow(validateBtn, saveBtn, resetBtn)

        val infoBtn = MaterialButton(this).apply {
            text = "Engine source info"
            setOnClickListener {
                LainSounds.play(this@EngineEditorActivity, "tap")
                status.text = "Engine v" +
                    PatchEngineUpdater.engine(
                        this@EngineEditorActivity
                    ).version() + " · " +
                    PatchEngineUpdater.describe(
                        this@EngineEditorActivity
                    ) + "\nEditable here: engine script " +
                    "(config, needs control, custom universal " +
                    "definitions, per-app rules) + every " +
                    "patch.txt. Save/Apply hot-applies on next " +
                    "build/launch.\nJava engine source lives in " +
                    "the repo (Bcore/.../core/patch) and ships " +
                    "as the hot-updatable engine dex; it cannot " +
                    "compile on-device, so code-level changes " +
                    "go through Check for engine update."
            }
        }.also { OrionChrome.stylePillButton(it) }
        buttonRow(infoBtn)

        val exportBtn = MaterialButton(this).apply {
            text = "Export"
            setOnClickListener {
                LainSounds.play(this@EngineEditorActivity, "tap")
                val name = targets.getOrNull(currentTarget)
                    ?.second?.name ?: "engine-script.txt"
                exportFile.launch(name)
            }
        }.also { OrionChrome.stylePillButton(it) }

        val importBtn = MaterialButton(this).apply {
            text = "Import"
            setOnClickListener {
                LainSounds.play(this@EngineEditorActivity, "tap")
                importFile.launch(arrayOf("text/plain", "*/*"))
            }
        }.also { OrionChrome.stylePillButton(it) }

        buttonRow(exportBtn, importBtn)

        setContentView(
            OrionChrome.wrapProgrammaticScreen(
                activity = this,
                title = "Engine Editor",
                badgeText = "SCRIPT ENGINE",
                heroTitle = "Engine Editor",
                heroSubtitle = "$appName · Edit script or patch.txt",
                content = sheetContent
            )
        )
        loadTargets()
    }

    private fun loadTargets(selectPatchId: String? = null) {
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val list = ArrayList<Triple<String, File, Boolean>>()
                val script = File(
                    PatchEngineUpdater.engineDir(this@EngineEditorActivity),
                    "engine-script.txt"
                )
                list.add(Triple("Engine script", script, true))
                for (info in PatchStore.list(userId, packageName)) {
                    list.add(
                        Triple(
                            "patch.txt — ${info.name}",
                            File(info.dir, "patch.txt"),
                            false
                        )
                    )
                }
                list
            }
            targets = loaded
            suppressSpinnerSfx = true
            targetSpinner.adapter = ArrayAdapter(
                this@EngineEditorActivity,
                android.R.layout.simple_spinner_dropdown_item,
                loaded.map { it.first }
            )
            targetSpinner.setOnItemSelectedListener(
                object : android.widget.AdapterView
                    .OnItemSelectedListener {
                    override fun onItemSelected(
                        parent: android.widget.AdapterView<*>?,
                        view: android.view.View?,
                        position: Int,
                        id: Long
                    ) {
                        if (!suppressSpinnerSfx) {
                            LainSounds.play(this@EngineEditorActivity, "tap")
                        }
                        if (position != currentTarget ||
                            editor.text.isEmpty()
                        ) {
                            currentTarget = position
                            loadCurrent()
                        }
                    }

                    override fun onNothingSelected(
                        parent: android.widget.AdapterView<*>?
                    ) = Unit
                }
            )
            val selectIndex = if (selectPatchId == null) {
                0
            } else {
                loaded.indexOfFirst {
                    !it.third && it.second.parentFile?.name == selectPatchId
                }.takeIf { it >= 0 } ?: 0
            }
            currentTarget = selectIndex
            if (selectIndex != 0) {
                targetSpinner.setSelection(selectIndex)
            }
            targetSpinner.post { suppressSpinnerSfx = false }
            loadCurrent()
        }
    }

    private fun loadCurrent() {
        val target = targets.getOrNull(currentTarget) ?: return
        val generation = ++loadGeneration
        lifecycleScope.launch {
            var loadError: String? = null
            val text = withContext(Dispatchers.IO) {
                if (target.second.isFile) {
                    try {
                        if (!target.third) {
                            val info = PatchStore.PatchInfo()
                            info.dir = target.second.parentFile
                            PatchStore.loadPatch(info)
                        }
                        PatchStore.decodeTextImport(
                            target.second.readBytes(), target.first
                        )
                    } catch (t: Exception) {
                        loadError = t.message
                        if (target.third) {
                            PatchEngineUpdater
                                .engine(this@EngineEditorActivity)
                                .defaultScript()
                        } else {
                            ""
                        }
                    }
                } else if (target.third) {
                    PatchEngineUpdater.engine(this@EngineEditorActivity)
                        .defaultScript()
                } else {
                    ""
                }
            }
            if (generation != loadGeneration) return@launch
            setEditorText(text)
            val pending = pendingStatus
            pendingStatus = null
            status.text = when {
                loadError != null -> {
                    LainSounds.play(this@EngineEditorActivity, "error")
                    "✗ saved ${target.first} rejected: $loadError. " +
                        "Showing " +
                        (if (target.third) "bundled template" else "empty") +
                        " — Save / Apply or Reset to replace it."
                }
                pending != null -> pending
                else -> PatchEngineUpdater.describe(
                    this@EngineEditorActivity
                ) + " · editing ${target.first}"
            }
        }
    }

    private fun setEditorText(text: String) {
        highlighting = true
        editor.setText(text)
        highlighting = false
        editor.text?.let { highlight(it) }
    }

    private fun validationLines(
        target: Triple<String, File, Boolean>, text: String
    ): List<String> {
        try {
            PatchStore.requireText(text, target.first)
        } catch (t: Exception) {
            return listOf("✗ ${t.message}")
        }
        val engine = PatchEngineUpdater.engine(this@EngineEditorActivity)
        return if (target.third) {
            engine.validateScript(text)
        } else {
            val tmp = File(cacheDir, "patch-validate")
            tmp.mkdirs()
            File(tmp, "patch.txt").writeText(text, Charsets.UTF_8)
            val preview = engine.previewLines(tmp)
            val errors = preview.filter {
                it.startsWith("✗") &&
                    !it.contains("need unsupported")
            }
            if (errors.isEmpty()) {
                listOf("✓ patch.txt OK") + preview
            } else {
                errors + preview
            }
        }
    }

    private fun validate() {
        val target = targets.getOrNull(currentTarget) ?: return
        val text = editor.text.toString()
        lifecycleScope.launch {
            val lines = withContext(Dispatchers.IO) {
                validationLines(target, text)
            }
            LainSounds.play(
                this@EngineEditorActivity,
                if (lines.none { it.startsWith("✗") }) "success" else "error"
            )
            status.text = lines.joinToString("\n")
        }
    }

    private fun save() {
        val target = targets.getOrNull(currentTarget) ?: return
        val text = editor.text.toString()
        lifecycleScope.launch {
            try {
                val lines = withContext(Dispatchers.IO) {
                    val validation = validationLines(target, text)
                    if (validation.any { it.startsWith("✗") }) {
                        return@withContext validation +
                            "✗ not saved"
                    }
                    target.second.parentFile?.mkdirs()
                    target.second.writeText(text, Charsets.UTF_8)
                    validation + listOf(
                        "✓ saved — applies on next overlay build / " +
                            "guest launch"
                    )
                }
                status.text = lines.joinToString("\n")
                if (lines.none { it.startsWith("✗") }) {
                    LainSounds.play(this@EngineEditorActivity, "success")
                    toast("Saved")
                } else {
                    LainSounds.play(this@EngineEditorActivity, "error")
                }
            } catch (t: Exception) {
                LainSounds.play(this@EngineEditorActivity, "error")
                status.text = "✗ save failed: ${t.message}"
            }
        }
    }

    private fun reset() {
        val target = targets.getOrNull(currentTarget) ?: return
        lifecycleScope.launch {
            if (target.third) {
                val template = withContext(Dispatchers.IO) {
                    PatchEngineUpdater.resetToBundled(
                        this@EngineEditorActivity
                    )
                    target.second.delete()
                    PatchEngineUpdater.engine(this@EngineEditorActivity)
                        .defaultScript()
                }
                setEditorText(template)
                status.text = "Reset to bundled engine + script " +
                    "template (Save / Apply to keep edits)"
            } else {
                loadCurrent()
                status.text = "Reloaded saved patch.txt (edits discarded)"
            }
        }
    }

    private fun highlight(text: Editable) {
        highlighting = true
        try {
            val spans = text.getSpans(
                0, text.length, ForegroundColorSpan::class.java
            )
            for (span in spans) text.removeSpan(span)
            val source = text.toString()
            fun paint(regex: Regex, color: Int) {
                for (match in regex.findAll(source)) {
                    text.setSpan(
                        ForegroundColorSpan(color),
                        match.range.first, match.range.last + 1,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
            paint(
                Regex(
                    "\\b(when|package|user|set|contains|startsWith|" +
                        "universal|description|needsClass|hookNop|hookReturn|manifestReplace|addFile|addSmali|" +
                        "matchReplace|returnConst|nop|setField|" +
                        "freeze|setArg|enableUniversal|" +
                        "disableUniversal|log|true|false)\\b"
                ),
                Color.rgb(0x4B, 0x46, 0xE5)
            )
            paint(
                Regex("\\[[A-Z_]+\\]|\\b(TARGET|MATCH|REPLACE|REGEX|" +
                    "NAME|SOURCE)\\b"),
                Color.rgb(0x6D, 0x5E, 0xFF)
            )
            paint(Regex("\"([^\"\\\\]|\\\\.)*\""),
                Color.rgb(0x4F, 0x8F, 0x00))
            paint(Regex("\\b\\d+(\\.\\d+)?\\b"),
                Color.rgb(0xE6, 0x51, 0x00))
            paint(Regex("//[^\\n]*|#[^\\n]*"),
                Color.rgb(0x75, 0x75, 0x75))
        } catch (t: Exception) {
        } finally {
            highlighting = false
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_USER_ID = "userID"
        private const val EXTRA_PACKAGE = "packageName"
        private const val EXTRA_APP_NAME = "appName"

        fun start(
            context: Context, userId: Int, packageName: String,
            appName: String
        ) {
            context.startActivity(
                Intent(context, EngineEditorActivity::class.java)
                    .putExtra(EXTRA_USER_ID, userId)
                    .putExtra(EXTRA_PACKAGE, packageName)
                    .putExtra(EXTRA_APP_NAME, appName)
            )
        }
    }
}
