package com.onebitmonochrome.blacksbbox.view.files

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.MimeTypeMap
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import com.onebitmonochrome.blacksbbox.util.LainSounds
import com.onebitmonochrome.blacksbbox.view.base.LoadingActivity
import com.onebitmonochrome.blacksbbox.view.patch.LainUi
import com.onebitmonochrome.blacksbbox.view.ui.OrionChrome
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.env.BEnvironment

/** Built-in LainBox File Manager: virtual user storage + real phone storage. */
class FileManagerActivity : LoadingActivity() {
    private var userId = 0
    private lateinit var current: File
    private lateinit var root: File
    private lateinit var pathView: TextView
    private lateinit var statusView: TextView
    private lateinit var list: ListView
    private val rootButtons = mutableListOf<Pair<Int, Button>>()
    private var selectedRootIdx = 0
    private var items: List<File> = emptyList()
    private var clipboard: File? = null
    private var clipboardCut = false
    private var showHidden = false
    private var sortBy = 0 // name, size, date

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@registerForActivityResult
        bg("Importing…") {
            var ok = 0
            for (uri in uris) runCatching {
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val name = queryName(uri) ?: "imported_${System.currentTimeMillis()}"
                val dest = unique(File(current, name))
                contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { input.copyTo(it) } } ?: error("no stream")
                ok++
            }
            "Imported $ok/${uris.size} file(s)"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userId = intent.getIntExtra("userID", 0)
        root = virtualRoot()
        current = root
        LainUi.apply(this)
        LainSounds.init(this)

        val dp = { v: Int -> LainUi.dp(this, v) }
        fun tv(s: String, size: Float = 15f, bold: Boolean = false, mono: Boolean = false) = TextView(this).apply {
            text = s
            textSize = size
            setTextColor(LainUi.TEXT)
            typeface = when {
                mono -> LainUi.monoFont(this@FileManagerActivity)?.let {
                    if (bold) Typeface.create(it, Typeface.BOLD) else it
                } ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.MONOSPACE
                bold -> LainUi.font(this@FileManagerActivity)?.let { Typeface.create(it, Typeface.BOLD) }
                    ?: Typeface.DEFAULT_BOLD
                else -> LainUi.font(this@FileManagerActivity) ?: Typeface.DEFAULT
            }
        }

        fun pillBtn(s: String, primaryLime: Boolean = false, primaryIndigo: Boolean = false, click: () -> Unit) =
            Button(this).apply {
                text = s
                textSize = 12.5f
                OrionChrome.stylePillButton(this, primaryLime = primaryLime, primaryIndigo = primaryIndigo)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    LainSounds.play(this@FileManagerActivity, "tap")
                    click()
                }
            }

        val workspace = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(10))
        }

        val rootsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val rootRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rootButtons.clear()
        listOf(
            "Virtual storage" to { virtualRoot() },
            "Virtual app data" to { BEnvironment.getUserDir(userId) },
            "Virtual APKs" to { BEnvironment.getAppRootDir() },
            "Real storage" to { Environment.getExternalStorageDirectory() },
            "Downloads" to { File(Environment.getExternalStorageDirectory(), "Download") },
            "LainBox files" to { filesDir }
        ).forEachIndexed { idx, (label, f) ->
            val b = pillBtn(label, primaryIndigo = (idx == selectedRootIdx)) {
                selectedRootIdx = idx
                updateRootButtons()
                root = f()
                current = root
                refresh()
            }
            rootButtons.add(idx to b)
            rootRow.addView(b)
        }
        rootsScroll.addView(rootRow)
        workspace.addView(rootsScroll)

        pathView = tv("", 12.5f, bold = true, mono = true).apply {
            setTextColor(LainUi.ACCENT)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(LainUi.CARD_INNER)
                setStroke(dp(1), LainUi.STROKE)
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.START
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(8)
            }
        }
        workspace.addView(pathView)

        val actions = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val aRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        aRow.addView(pillBtn("⬆ Up") {
            current.parentFile?.let {
                if (it.absolutePath.startsWith(root.parentFile?.absolutePath ?: "/")) {
                    current = it
                    refresh()
                }
            }
        })
        aRow.addView(pillBtn("＋ Folder", primaryLime = true) {
            prompt("New folder", "") {
                if (File(current, it).mkdirs()) {
                    LainSounds.play(this, "success")
                    refresh()
                } else {
                    LainSounds.play(this, "error")
                    toast("Could not create")
                }
            }
        })
        aRow.addView(pillBtn("＋ File") {
            prompt("New file", "note.txt") {
                val f = File(current, it)
                if (!f.exists()) f.createNewFile()
                LainSounds.play(this, "success")
                refresh()
            }
        })
        aRow.addView(pillBtn("📥 Import (SAF)") { importLauncher.launch(arrayOf("*/*")) })
        aRow.addView(pillBtn("📋 Paste") { paste() })
        aRow.addView(pillBtn("🔍 Search") { prompt("Search in this folder", "") { search(it) } })
        aRow.addView(pillBtn("↕ Sort") {
            sortBy = (sortBy + 1) % 3
            toast(listOf("Sort: name", "Sort: size", "Sort: date")[sortBy])
            refresh()
        })
        aRow.addView(pillBtn("👁 Hidden") {
            showHidden = !showHidden
            LainSounds.play(this, if (showHidden) "toggle_on" else "toggle_off")
            refresh()
        })
        aRow.addView(pillBtn("🔓 All-files") { requestAllFiles() })
        actions.addView(aRow)
        workspace.addView(actions)

        statusView = tv("", 12f, mono = true).apply {
            setTextColor(LainUi.MUTED)
            setPadding(dp(2), dp(8), dp(2), dp(8))
        }
        workspace.addView(statusView)

        list = ListView(this).apply {
            divider = null
            dividerHeight = 0
            clipToPadding = false
            setPadding(0, 0, 0, dp(16))
        }
        workspace.addView(list, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val shell = OrionChrome.wrapProgrammaticScreen(
            activity = this,
            title = "Files",
            badgeText = "STORAGE",
            heroTitle = "File Manager",
            heroSubtitle = "Virtual space User $userId & local storage",
            content = workspace,
            "↻" to {
                LainSounds.play(this, "tap")
                refresh()
            }
        )
        setContentView(shell)

        list.setOnItemClickListener { _, _, pos, _ ->
            val f = items[pos]
            if (f.isDirectory) {
                LainSounds.play(this, "tap")
                current = f
                refresh()
            } else {
                LainSounds.play(this, "navigation")
                openFile(f)
            }
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            LainSounds.play(this, "tap")
            fileMenu(items[pos])
            true
        }
        refresh()
    }

    private fun updateRootButtons() {
        val dp = { v: Int -> LainUi.dp(this, v) }
        for ((idx, btn) in rootButtons) {
            OrionChrome.stylePillButton(btn, primaryIndigo = (idx == selectedRootIdx))
            btn.setPadding(dp(14), dp(8), dp(14), dp(8))
        }
    }

    private fun virtualRoot(): File = BEnvironment.getExternalUserDir(userId).apply { mkdirs() }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun refresh() {
        if (!current.exists()) current.mkdirs()
        pathView.text = current.absolutePath
        val all = runCatching { current.listFiles()?.toList() ?: emptyList() }.getOrDefault(emptyList())
            .filter { showHidden || !it.name.startsWith(".") }
        items = when (sortBy) {
            1 -> all.sortedWith(compareByDescending<File> { it.isDirectory }.thenByDescending { if (it.isDirectory) 0 else it.length() })
            2 -> all.sortedWith(compareByDescending<File> { it.isDirectory }.thenByDescending { it.lastModified() })
            else -> all.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
        val clip = clipboard?.let { " · clipboard: ${it.name}${if (clipboardCut) " (cut)" else ""}" } ?: ""
        val allFiles = if (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()) "all-files ✓" else "all-files ✗"
        statusView.text = "${items.size} item(s) · $allFiles$clip · long-press for actions"

        val dp = { v: Int -> LainUi.dp(this, v) }
        list.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(p: Int) = items[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, v: View?, parent: ViewGroup): View {
                val f = items[p]
                val role = if (f.isDirectory) OrionChrome.CardRole.INDIGO_SOFT else OrionChrome.CardRole.SURFACE
                val row = LinearLayout(this@FileManagerActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = OrionChrome.orionCardDrawable(this@FileManagerActivity, role, 20)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }
                val badge = TextView(this@FileManagerActivity).apply {
                    text = icon(f)
                    textSize = 18f
                    gravity = Gravity.CENTER
                    background = LainUi.badge(this@FileManagerActivity, f.name.hashCode() + if (f.isDirectory) 0 else 1)
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                        marginEnd = dp(12)
                    }
                }
                row.addView(badge)

                val textCol = LinearLayout(this@FileManagerActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                textCol.addView(TextView(this@FileManagerActivity).apply {
                    text = f.name
                    textSize = 15.5f
                    setTextColor(LainUi.TEXT)
                    typeface = LainUi.font(this@FileManagerActivity)?.let {
                        Typeface.create(it, Typeface.BOLD)
                    } ?: Typeface.DEFAULT_BOLD
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                textCol.addView(TextView(this@FileManagerActivity).apply {
                    text = if (f.isDirectory) {
                        "Folder · ${date(f.lastModified())}"
                    } else {
                        "${size(f.length())} · ${date(f.lastModified())}"
                    }
                    textSize = 11.5f
                    setTextColor(LainUi.MUTED)
                    typeface = LainUi.monoFont(this@FileManagerActivity) ?: Typeface.MONOSPACE
                    setPadding(0, dp(2), 0, 0)
                })
                row.addView(textCol)

                return LinearLayout(this@FileManagerActivity).apply {
                    setPadding(0, dp(4), 0, dp(4))
                    layoutParams = AbsListView.LayoutParams(-1, -2)
                    addView(row, LinearLayout.LayoutParams(-1, -2))
                }
            }
        }
    }

    private fun icon(f: File): String = when {
        f.isDirectory -> "📁"
        f.extension.lowercase() in listOf("apk", "apks", "xapk") -> "📦"
        f.extension.lowercase() in listOf("zip", "jar", "mpp", "rvp") -> "🗜"
        f.extension.lowercase() in listOf("jpg", "jpeg", "png", "gif", "webp") -> "🖼"
        f.extension.lowercase() in listOf("mp4", "mkv", "mov") -> "🎬"
        f.extension.lowercase() in listOf("mp3", "ogg", "wav") -> "🎵"
        else -> "📄"
    }

    private fun size(n: Long): String = when {
        n < 1024 -> "$n B"
        n < 1024 * 1024 -> "%.1f KB".format(n / 1024.0)
        n < 1024L * 1024 * 1024 -> "%.1f MB".format(n / 1048576.0)
        else -> "%.2f GB".format(n / 1073741824.0)
    }

    private fun date(t: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

    private fun fileMenu(f: File) {
        val opts = mutableListOf("Open", "Copy", "Cut / Move", "Rename", "Delete", "Zip", "Share", "Properties")
        if (f.extension.equals("zip", true) || f.extension.equals("jar", true)) opts.add(6, "Unzip here")
        if (f.extension.equals("apk", true)) {
            opts.add(1, "Install in LainBox (User $userId)")
            opts.add(2, "Install on real phone")
        }
        val dlg = AlertDialog.Builder(this)
            .setTitle(f.name)
            .setItems(opts.toTypedArray()) { _, i ->
                LainSounds.play(this, "tap")
                when (opts[i]) {
                    "Open" -> if (f.isDirectory) { current = f; refresh() } else openFile(f)
                    "Copy" -> { clipboard = f; clipboardCut = false; refresh() }
                    "Cut / Move" -> { clipboard = f; clipboardCut = true; refresh() }
                    "Rename" -> prompt("Rename", f.name) {
                        if (f.renameTo(File(f.parentFile, it))) {
                            LainSounds.play(this, "success")
                            refresh()
                        } else {
                            LainSounds.play(this, "error")
                            toast("Rename failed")
                        }
                    }
                    "Delete" -> {
                        val confirm = AlertDialog.Builder(this)
                            .setTitle("Delete ${f.name}?")
                            .setMessage("This cannot be undone.")
                            .setPositiveButton("Delete") { _, _ ->
                                LainSounds.play(this, "delete")
                                bg("Deleting…") { if (f.deleteRecursively()) "Deleted" else "Delete failed" }
                            }
                            .setNegativeButton("Cancel", null)
                            .create()
                        confirm.setOnShowListener { OrionChrome.styleAlertDialog(confirm, isError = true) }
                        confirm.show()
                    }
                    "Zip" -> bg("Zipping…") { val out = unique(File(current, f.name + ".zip")); zip(f, out); "Created ${out.name}" }
                    "Unzip here" -> bg("Unzipping…") { val dir = unique(File(current, f.nameWithoutExtension)); dir.mkdirs(); unzip(f, dir); "Extracted to ${dir.name}" }
                    "Share" -> share(f)
                    "Properties" -> {
                        val prop = AlertDialog.Builder(this)
                            .setTitle(f.name)
                            .setMessage("Path: ${f.absolutePath}\nSize: ${if (f.isDirectory) size(dirSize(f)) else size(f.length())}\nModified: ${date(f.lastModified())}\nReadable: ${f.canRead()}  Writable: ${f.canWrite()}  Executable: ${f.canExecute()}")
                            .setPositiveButton("OK", null)
                            .create()
                        prop.setOnShowListener { OrionChrome.styleAlertDialog(prop) }
                        prop.show()
                    }
                    else -> if (opts[i].startsWith("Install in LainBox")) bg("Installing in LainBox…") {
                        val r = BlackBoxCore.get().installPackageAsUser(f, userId)
                        if (r.success) "✓ Installed in User $userId" else "Install failed: ${r.msg}"
                    } else installReal(f)
                }
            }
            .create()
        dlg.setOnShowListener { OrionChrome.styleAlertDialog(dlg) }
        dlg.show()
    }

    private fun paste() {
        val src = clipboard ?: run {
            LainSounds.play(this, "error")
            toast("Clipboard empty — long-press a file → Copy/Cut")
            return
        }
        bg(if (clipboardCut) "Moving…" else "Copying…") {
            val dest = unique(File(current, src.name))
            copyRec(src, dest)
            if (clipboardCut) {
                src.deleteRecursively()
                clipboard = null
            }
            "Pasted ${dest.name}"
        }
    }

    private fun copyRec(src: File, dest: File) {
        if (src.isDirectory) {
            dest.mkdirs()
            src.listFiles()?.forEach { copyRec(it, File(dest, it.name)) }
        } else {
            src.inputStream().use { i -> dest.outputStream().use { i.copyTo(it) } }
        }
    }

    private fun dirSize(f: File): Long =
        if (f.isDirectory) f.listFiles()?.sumOf { dirSize(it) } ?: 0 else f.length()

    private fun unique(f: File): File {
        if (!f.exists()) return f
        var i = 1
        while (true) {
            val c = File(
                f.parentFile,
                "${f.nameWithoutExtension} ($i)${if (f.extension.isEmpty()) "" else "." + f.extension}"
            )
            if (!c.exists()) return c
            i++
        }
    }

    private fun zip(src: File, out: File) {
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { z ->
            fun add(f: File, name: String) {
                if (f.isDirectory) f.listFiles()?.forEach { add(it, "$name/${it.name}") }
                else {
                    z.putNextEntry(ZipEntry(name))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
            }
            add(src, src.name)
        }
    }

    private fun unzip(src: File, dir: File) {
        ZipInputStream(BufferedInputStream(src.inputStream())).use { z ->
            var e = z.nextEntry
            while (e != null) {
                val out = File(dir, e.name)
                if (!out.canonicalPath.startsWith(dir.canonicalPath)) throw IOException("Unsafe zip entry ${e.name}")
                if (e.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { z.copyTo(it) }
                }
                z.closeEntry()
                e = z.nextEntry
            }
        }
    }

    private fun search(q: String) {
        if (q.isBlank()) return
        bg("Searching…") {
            val found = mutableListOf<File>()
            fun walk(f: File, depth: Int) {
                if (depth > 6 || found.size >= 200) return
                f.listFiles()?.forEach {
                    if (it.name.contains(q, true)) found.add(it)
                    if (it.isDirectory) walk(it, depth + 1)
                }
            }
            walk(current, 0)
            runOnUiThread {
                if (found.isEmpty()) {
                    LainSounds.play(this, "error")
                    toast("No matches")
                } else {
                    LainSounds.play(this, "success")
                    val dlg = AlertDialog.Builder(this)
                        .setTitle("${found.size} match(es)")
                        .setItems(found.map { it.absolutePath.removePrefix(current.absolutePath) }.toTypedArray()) { _, i ->
                            LainSounds.play(this, "tap")
                            val f = found[i]
                            current = if (f.isDirectory) f else f.parentFile ?: current
                            refresh()
                        }
                        .create()
                    dlg.setOnShowListener { OrionChrome.styleAlertDialog(dlg) }
                    dlg.show()
                }
            }
            "Search done"
        }
    }

    private fun uriFor(f: File): Uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
    private fun mime(f: File): String = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
    private fun openFile(f: File) = runCatching {
        startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriFor(f), mime(f))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        })
    }.onFailure {
        LainSounds.play(this, "error")
        toast("No app can open this file")
    }

    private fun share(f: File) = runCatching {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = mime(f)
            putExtra(Intent.EXTRA_STREAM, uriFor(f))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Share ${f.name}"))
    }.onFailure {
        LainSounds.play(this, "error")
        toast("Share failed: ${it.message}")
    }

    private fun installReal(f: File) = runCatching {
        startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriFor(f), "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }.onFailure {
        LainSounds.play(this, "error")
        toast("Real install failed: ${it.message}")
    }

    private fun requestAllFiles() {
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) runCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        } else {
            LainSounds.play(this, "success")
            toast("All-files access already granted ✓")
        }
    }

    private fun queryName(uri: Uri): String? = contentResolver.query(uri, null, null, null, null)?.use { c ->
        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (i >= 0 && c.moveToFirst()) c.getString(i) else null
    }

    private fun prompt(title: String, initial: String, ok: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(initial)
            setSelection(text.length)
            OrionChrome.styleInput(this)
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = LainUi.dp(this@FileManagerActivity, 20)
            setPadding(pad, LainUi.dp(this@FileManagerActivity, 8), pad, 0)
            addView(input)
        }
        val dlg = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(wrap)
            .setPositiveButton("OK") { _, _ ->
                val v = input.text.toString().trim()
                if (v.isNotEmpty() && !v.contains("/")) ok(v) else {
                    LainSounds.play(this, "error")
                    toast("Invalid name")
                }
            }
            .setNegativeButton("Cancel", null)
            .create()
        dlg.setOnShowListener { OrionChrome.styleAlertDialog(dlg) }
        dlg.show()
    }

    private fun bg(label: String, work: () -> String) {
        statusView.text = label
        thread {
            val failed = arrayOf(false)
            val msg = runCatching(work).getOrElse {
                failed[0] = true
                "Failed: ${it.message}"
            }
            runOnUiThread {
                LainSounds.play(this, if (failed[0]) "error" else "success")
                toast(msg)
                refresh()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val parent = current.parentFile
        if (parent != null && current.absolutePath != root.absolutePath && current.absolutePath.startsWith(root.absolutePath)) {
            LainSounds.play(this, "navigation")
            current = parent
            refresh()
        } else {
            super.onBackPressed()
        }
    }

    companion object {
        fun start(c: Context, userId: Int) =
            c.startActivity(Intent(c, FileManagerActivity::class.java).putExtra("userID", userId))
    }
}
