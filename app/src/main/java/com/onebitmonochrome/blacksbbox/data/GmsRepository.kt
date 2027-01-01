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
    fun installMicroG(
        userID: Int,
        mUpdateInstalledLiveData: MutableLiveData<GmsInstallBean>
    ) {
        var success = false
        var message: String
        try {
            val release = JSONObject(
                httpGet("https://api.github.com/repos/microg/GmsCore/releases/latest")
            )
            val tag = release.optString("tag_name", "latest")
            val assets = release.getJSONArray("assets")
            var gmsUrl: String? = null
            var vendingUrl: String? = null
            val gmsName = Regex("""^com\.google\.android\.gms-\d+\.apk$""")
            val vendingName = Regex("""^com\.android\.vending-\d+\.apk$""")
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                when {
                    gmsName.matches(name) ->
                        gmsUrl = asset.optString("browser_download_url")
                    vendingName.matches(name) ->
                        vendingUrl = asset.optString("browser_download_url")
                }
            }
            val gms = gmsUrl ?: throw IllegalStateException(
                "microG Services APK not found in release $tag")
            val dir = File(BlackBoxCore.getContext().cacheDir, "microg")
            dir.mkdirs()
            val gmsApk = File(dir, "microg-services.apk")
            download(gms, gmsApk)
            val vendingApk = vendingUrl?.let {
                File(dir, "microg-companion.apk").also { f -> download(it, f) }
            }
            val result = BlackBoxCore.get().installMicroG(userID, gmsApk, vendingApk)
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

    private fun download(url: String, dest: File) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.setRequestProperty("User-Agent", "LainBoxVirtual")
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        conn.instanceFollowRedirects = true
        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("Download HTTP ${conn.responseCode}")
        }
        conn.inputStream.use { input ->
            dest.outputStream().use { input.copyTo(it) }
        }
        if (dest.length() < 100_000) {
            throw IllegalStateException("Downloaded file too small: ${dest.name}")
        }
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