package com.onebitmonochrome.blacksbbox.util

import android.content.Context
import android.os.Build
import androidx.preference.PreferenceManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import kotlin.concurrent.thread

/**
 * Anonymous usage ping for the LainBox admin dashboard.
 * ON by default; user can turn it off in
 * Settings -> Privacy -> "Share anonymous usage stats".
 * Nothing is sent until an endpoint is set.
 * Sent: random install id, app version, Android SDK, language.
 * NOT sent: IP (server derives country only, never stores IP),
 * package names, accounts, device identifiers, location.
 */
object LainAnalytics {
    // Set after deploying lainbox-admin/worker, e.g.
    // "https://lainbox-admin.<account>.workers.dev"
    const val DEFAULT_ENDPOINT = "https://lainbox-admin.fjdng51.workers.dev"
    private const val KEY_ENABLED = "analytics_enabled_v2"
    private const val KEY_ENDPOINT = "analytics_endpoint"
    private const val KEY_ID = "analytics_install_id"
    private const val KEY_LAST = "analytics_last_ping"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun isEnabled(ctx: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(ctx).getBoolean(KEY_ENABLED, true)

    fun setEnabled(ctx: Context, on: Boolean) {
        val sp = PreferenceManager.getDefaultSharedPreferences(ctx)
        if (on) sp.edit().putBoolean(KEY_ENABLED, true).apply()
        else sp.edit().putBoolean(KEY_ENABLED, false)
            .remove(KEY_ID).remove(KEY_LAST).apply() // forget id on opt-out
        if (on) pingIfDue(ctx, force = true)
    }

    /** Random install id, created on first use (stats ping or explicit feedback send). */
    fun ensureInstallId(ctx: Context): String {
        val sp = PreferenceManager.getDefaultSharedPreferences(ctx)
        var id = sp.getString(KEY_ID, null)
        if (id.isNullOrEmpty()) {
            id = UUID.randomUUID().toString()
            sp.edit().putString(KEY_ID, id).apply()
        }
        return id
    }

    fun endpoint(ctx: Context): String {
        val sp = PreferenceManager.getDefaultSharedPreferences(ctx)
        return (sp.getString(KEY_ENDPOINT, null)?.trim()?.trimEnd('/') ?: "")
            .ifEmpty { DEFAULT_ENDPOINT }
    }

    fun pingIfDue(ctx: Context, force: Boolean = false) {
        try {
            if (!isEnabled(ctx)) return
            val base = endpoint(ctx)
            if (!base.startsWith("https://")) return
            val sp = PreferenceManager.getDefaultSharedPreferences(ctx)
            val now = System.currentTimeMillis()
            if (!force && now - sp.getLong(KEY_LAST, 0) < DAY_MS) return
            var id = sp.getString(KEY_ID, null)
            if (id.isNullOrEmpty()) {
                id = UUID.randomUUID().toString()
                sp.edit().putString(KEY_ID, id).apply()
            }
            val version = try {
                ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
            } catch (_: Throwable) { "?" }
            val body = JSONObject()
                .put("install_id", id)
                .put("app_version", version)
                .put("android_sdk", Build.VERSION.SDK_INT)
                .put("language", Locale.getDefault().language)
                .toString()
            thread(isDaemon = true) {
                try {
                    val c = URL("$base/ping").openConnection() as HttpURLConnection
                    c.requestMethod = "POST"
                    c.connectTimeout = 8000; c.readTimeout = 8000
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    if (c.responseCode in 200..299) {
                        sp.edit().putLong(KEY_LAST, now).apply()
                    }
                    c.disconnect()
                } catch (_: Throwable) { /* silent: analytics never breaks the app */ }
            }
        } catch (_: Throwable) {}
    }
}
