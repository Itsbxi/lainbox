package com.onebitmonochrome.blacksbbox.util

import android.app.Activity
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AlertDialog
import androidx.preference.PreferenceManager
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Broadcast popup: while LainBox is in the foreground, poll the same
 * endpoint as LainAnalytics for a new message and show it once.
 * No settings/UI mention. Respects the stats opt-out: if the user
 * turned anonymous stats off, nothing is polled.
 * Country targeting is server-side (edge country); nothing extra sent.
 */
object LainMessages {
    private const val KEY_LAST_ID = "msg_last_id"
    private const val POLL_MS = 45_000L
    private val handler = Handler(Looper.getMainLooper())
    private var host: WeakReference<Activity>? = null
    private var showing = false
    private var polling = false

    private val tick = object : Runnable {
        override fun run() {
            check()
            if (polling) handler.postDelayed(this, POLL_MS)
        }
    }

    fun start(activity: Activity) {
        host = WeakReference(activity)
        if (polling) return
        polling = true
        handler.post(tick)
    }

    fun stop() {
        polling = false
        handler.removeCallbacks(tick)
    }

    private fun check() {
        val activity = host?.get() ?: return
        if (activity.isFinishing || activity.isDestroyed || showing) return
        try {
            if (!LainAnalytics.isEnabled(activity)) return
            val base = LainAnalytics.endpoint(activity)
            if (!base.startsWith("https://")) return
            val sp = PreferenceManager.getDefaultSharedPreferences(activity)
            val since = sp.getLong(KEY_LAST_ID, 0)
            thread(isDaemon = true) {
                try {
                    val c = URL("$base/messages?since=$since")
                        .openConnection() as HttpURLConnection
                    c.connectTimeout = 8000; c.readTimeout = 8000
                    if (c.responseCode !in 200..299) { c.disconnect(); return@thread }
                    val text = c.inputStream.bufferedReader().readText()
                    c.disconnect()
                    val arr = JSONObject(text).optJSONArray("messages") ?: return@thread
                    if (arr.length() == 0) return@thread
                    val first = arr.getJSONObject(0)
                    val id = first.optLong("id")
                    val title = first.optString("title")
                    val body = first.optString("body")
                    if (id <= since || body.isEmpty()) return@thread
                    handler.post { show(activity, id, title, body) }
                } catch (_: Throwable) { /* silent */ }
            }
        } catch (_: Throwable) {}
    }

    private fun show(activity: Activity, id: Long, title: String, body: String) {
        if (activity.isFinishing || activity.isDestroyed || showing) return
        showing = true
        try {
            AlertDialog.Builder(activity)
                .setTitle(title.ifEmpty { "LainBox" })
                .setMessage(body)
                .setCancelable(false)
                .setPositiveButton(android.R.string.ok) { d, _ ->
                    d.dismiss()
                    showing = false
                    val sp = PreferenceManager.getDefaultSharedPreferences(activity)
                    if (id > sp.getLong(KEY_LAST_ID, 0)) {
                        sp.edit().putLong(KEY_LAST_ID, id).apply()
                    }
                    markSeen(activity, id)
                    check() // next queued message, if any
                }
                .show()
        } catch (_: Throwable) {
            showing = false
        }
    }

    private fun markSeen(activity: Activity, messageId: Long) {
        try {
            val base = LainAnalytics.endpoint(activity)
            val sp = PreferenceManager.getDefaultSharedPreferences(activity)
            val installId = sp.getString("analytics_install_id", null) ?: return
            thread(isDaemon = true) {
                try {
                    val c = URL("$base/messages/seen")
                        .openConnection() as HttpURLConnection
                    c.requestMethod = "POST"
                    c.connectTimeout = 8000; c.readTimeout = 8000
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    val payload = JSONObject()
                        .put("install_id", installId)
                        .put("message_id", messageId).toString()
                    c.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    c.responseCode
                    c.disconnect()
                } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }
}
