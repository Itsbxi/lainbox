package com.onebitmonochrome.blacksbbox.data

import androidx.lifecycle.MutableLiveData
import top.niunaijun.blackbox.BlackBoxCore
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.app.AppManager
import com.onebitmonochrome.blacksbbox.bean.GmsBean
import com.onebitmonochrome.blacksbbox.bean.GmsInstallBean
import com.onebitmonochrome.blacksbbox.util.getString
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL


class GmsRepository {


    fun getGmsInstalledList(mInstalledLiveData: MutableLiveData<List<GmsBean>>) {
        val userList = arrayListOf<GmsBean>()

        BlackBoxCore.get().users.forEach {
            val userId = it.id
            val userName =
                AppManager.mRemarkSharedPreferences.getString("Remark$userId", "User $userId") ?: ""
            val isInstalled = BlackBoxCore.get().isInstallGms(userId)
            val hasTraces = BlackBoxCore.get().hasGmsTraces(userId)
            val bean = GmsBean(userId, userName, isInstalled, hasTraces)
            userList.add(bean)
        }

        mInstalledLiveData.postValue(userList)
    }

    fun installGms(
        userID: Int,
        mUpdateInstalledLiveData: MutableLiveData<GmsInstallBean>
    ) {
        val installResult = BlackBoxCore.get().installGms(userID)

        val installedNow = BlackBoxCore.get().isInstallGms(userID)
        val hasTracesNow = BlackBoxCore.get().hasGmsTraces(userID)

        val result = if (installResult.success) {
            // Surface skipped optional Google packages, if any.
            if (installResult.msg.isNullOrEmpty()) {
                getString(R.string.install_success)
            } else {
                getString(R.string.install_success) + "\n" + installResult.msg
            }
        } else {
            getString(R.string.install_fail, installResult.msg)
        }

        val bean = GmsInstallBean(userID, installResult.success, result, installedNow, hasTracesNow)
        mUpdateInstalledLiveData.postValue(bean)
    }

    /**
     * Download the latest official microG release (microg/GmsCore on
     * GitHub: microG Services + microG Companion) and install it into
     * this virtual user as the Google Play services / Play Store
     * packages. Apps then see microG as Google Play services, with
     * the Google signature spoofed inside the sandbox.
     */
    // ---- Saved microG apps (downloaded once, kept in filesDir) ----
    data class MicroGAppsState(val downloaded: Boolean, val tag: String?, val sizeMb: Long)
    data class MicroGProgress(val percent: Int, val label: String)

    private fun microGDir() = File(BlackBoxCore.getContext().filesDir, "microg").apply { mkdirs() }
    private fun microGServicesApk() = File(microGDir(), "microg-services.apk")
    private fun microGCompanionApk() = File(microGDir(), "microg-companion.apk")
    private fun microGGsfApk() = File(microGDir(), "microg-gsf.apk")
    private fun microGVersionFile() = File(microGDir(), "version.txt")

    fun microGAppsState(): MicroGAppsState {
        val services = microGServicesApk()
        val companion = microGCompanionApk()
        val ok = services.length() > 100_000
        val tag = if (ok && microGVersionFile().exists())
            microGVersionFile().readText().trim().ifEmpty { null } else null
        return MicroGAppsState(ok, tag, (services.length() + companion.length() + microGGsfApk().length()) / (1024 * 1024))
    }

    fun deleteMicroGApps(): Boolean {
        var ok = true
        listOf(microGServicesApk(), microGCompanionApk(), microGGsfApk(), microGVersionFile(),
            File(microGDir(), "microg-services.apk.part"),
            File(microGDir(), "microg-companion.apk.part"),
            File(microGDir(), "microg-gsf.apk.part")).forEach {
            if (it.exists() && !it.delete()) ok = false
        }
        return ok && !microGAppsState().downloaded
    }

    /** Download latest microG apps and save them, reporting 0-100 progress. Returns tag. */
    fun downloadMicroGApps(onProgress: (MicroGProgress) -> Unit): String {
        onProgress(MicroGProgress(0, "Checking latest microG…"))
        val release = JSONObject(
            httpGet("https://api.github.com/repos/microg/GmsCore/releases/latest"))
        val tag = release.optString("tag_name", "latest")
        val assets = release.getJSONArray("assets")
        var gmsUrl: String? = null; var gmsSize = 0L
        var vendingUrl: String? = null; var vendingSize = 0L
        val gmsName = Regex("""^com\.google\.android\.gms-\d+\.apk$""")
        val vendingName = Regex("""^com\.android\.vending-\d+\.apk$""")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            when {
                gmsName.matches(asset.optString("name")) -> {
                    gmsUrl = asset.optString("browser_download_url"); gmsSize = asset.optLong("size") }
                vendingName.matches(asset.optString("name")) -> {
                    vendingUrl = asset.optString("browser_download_url"); vendingSize = asset.optLong("size") }
            }
        }
        val gms = gmsUrl ?: throw IllegalStateException("microG Services APK not found in release $tag")
        val total = (gmsSize + vendingSize).coerceAtLeast(1)
        var done = 0L
        fun report(label: String) =
            onProgress(MicroGProgress(((done * 100) / total).toInt().coerceIn(0, 100), label))
        download(gms, microGServicesApk(), gmsSize) { bytes -> done = bytes; report("Downloading microG Services…") }
        vendingUrl?.let { url ->
            download(url, microGCompanionApk(), vendingSize) { bytes ->
                done = gmsSize + bytes; report("Downloading microG Companion…") }
        } ?: microGCompanionApk().delete()
        // Third component (plugin-32 fork): microG GSF
        // (com.google.android.gsf) is not in the GitHub release; the
        // fork fetches it from microg.org's F-Droid repo. Non-fatal:
        // Services+Companion still install without it.
        try {
            onProgress(MicroGProgress(99, "Downloading microG GSF…"))
            val index = JSONObject(
                httpGet("https://microg.org/fdroid/repo/index-v1.json"))
                .getJSONObject("packages")
            val apkName = index.getJSONArray("com.google.android.gsf")
                .getJSONObject(0).getString("apkName")
            download("https://microg.org/fdroid/repo/$apkName",
                microGGsfApk(), 0, minSize = 1_000) { }
        } catch (t: Throwable) {
            microGGsfApk().delete()
        }
        microGVersionFile().writeText(tag)
        onProgress(MicroGProgress(100, "microG apps are downloaded"))
        return tag
    }

    fun installMicroG(
        userID: Int,
        mUpdateInstalledLiveData: MutableLiveData<GmsInstallBean>,
        onProgress: (MicroGProgress) -> Unit = {}
    ) {
        var success = false
        var message: String
        try {
            // Use saved apps; download (with progress) only if not saved yet.
            val tag = if (microGAppsState().downloaded) {
                microGAppsState().tag ?: "saved"
            } else downloadMicroGApps(onProgress)
            onProgress(MicroGProgress(100, "Installing microG…"))
            val vendingApk = microGCompanionApk().takeIf { it.length() > 100_000 }
            val gsfApk = microGGsfApk().takeIf { it.length() > 10_000 }
            val result = BlackBoxCore.get().installMicroG(userID, microGServicesApk(), vendingApk, gsfApk)
            success = result.success
            message = if (success) {
                getString(R.string.microg_install_success, tag) +
                    if (result.msg.isNullOrEmpty()) "" else "\n" + result.msg
            } else {
                getString(R.string.install_fail, result.msg)
            }
        } catch (t: Throwable) {
            message = getString(R.string.microg_install_fail, t.message ?: t.toString())
        }
        val bean = GmsInstallBean(
            userID, success, message,
            BlackBoxCore.get().isInstallGms(userID),
            BlackBoxCore.get().hasGmsTraces(userID)
        )
        mUpdateInstalledLiveData.postValue(bean)
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "LainBoxVirtual")
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("GitHub HTTP ${conn.responseCode}")
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    private fun download(url: String, dest: File, expectedSize: Long = 0,
                         minSize: Long = 100_000,
                         onBytes: (Long) -> Unit = {}) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.setRequestProperty("User-Agent", "LainBoxVirtual")
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        conn.instanceFollowRedirects = true
        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("Download HTTP ${conn.responseCode}")
        }
        val part = File(dest.parentFile, dest.name + ".part")
        conn.inputStream.use { input ->
            part.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var copied = 0L
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); copied += n; onBytes(copied)
                }
            }
        }
        if (part.length() < minSize) {
            part.delete()
            throw IllegalStateException("Downloaded file too small: ${dest.name}")
        }
        if (dest.exists()) dest.delete()
        if (!part.renameTo(dest)) { part.copyTo(dest, overwrite = true); part.delete() }
    }

    fun uninstallGms(
        userID: Int,
        mUpdateInstalledLiveData: MutableLiveData<GmsInstallBean>
    ) {
        var isSuccess = false
        if (BlackBoxCore.get().isInstallGms(userID)) {
            isSuccess = BlackBoxCore.get().uninstallGms(userID)
        }

        val installedNow = BlackBoxCore.get().isInstallGms(userID)
        val hasTracesNow = BlackBoxCore.get().hasGmsTraces(userID)

        val result = if (isSuccess) {
            getString(R.string.uninstall_success)
        } else {
            getString(R.string.uninstall_fail)
        }

        val bean = GmsInstallBean(userID, isSuccess, result, installedNow, hasTracesNow)

        mUpdateInstalledLiveData.postValue(bean)
    }

    fun wipeGms(
        userID: Int,
        mUpdateInstalledLiveData: MutableLiveData<GmsInstallBean>
    ) {
        val isSuccess = BlackBoxCore.get().wipeGms(userID)

        val installedNow = BlackBoxCore.get().isInstallGms(userID)
        val hasTracesNow = BlackBoxCore.get().hasGmsTraces(userID)

        val result = if (isSuccess) {
            getString(R.string.uninstall_success)
        } else {
            getString(R.string.uninstall_fail)
        }

        val bean = GmsInstallBean(userID, isSuccess, result, installedNow, hasTracesNow)
        mUpdateInstalledLiveData.postValue(bean)
    }
}