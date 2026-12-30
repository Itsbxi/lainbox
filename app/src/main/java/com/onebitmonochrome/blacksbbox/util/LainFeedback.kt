package com.onebitmonochrome.blacksbbox.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

/**
 * User -> admin feedback, sent only when the user explicitly taps
 * Settings -> "Send a message to admin" and confirms.
 * Limits are enforced by the server: 1 message a day per user,
 * and 20 messages a day from all users together.
 */
object LainFeedback {
    const val GLOBAL_LIMIT_MESSAGE =
        "The users have sent a lot of messages, try next day."
    const val USER_LIMIT_MESSAGE =
        "You already sent a message today. Only one message a day — try again tomorrow."

    /** Callback is invoked on the main thread with a message to show the user. */
    fun send(ctx: Context, body: String, onResult: (Boolean, String) -> Unit) {
        val appCtx = ctx.applicationContext
        val main = Handler(Looper.getMainLooper())
        fun done(ok: Boolean, msg: String) = main.post { onResult(ok, msg) }
        val text = body.trim()
        if (text.isEmpty()) { done(false, "Write a message first."); return }
        val base = LainAnalytics.endpoint(appCtx)
        if (!base.startsWith("https://")) { done(false, "No server set."); return }
        val version = try {
            appCtx.packageManager.getPackageInfo(appCtx.packageName, 0).versionName ?: "?"
        } catch (_: Throwable) { "?" }
        val payload = JSONObject()
            .put("install_id", LainAnalytics.ensureInstallId(appCtx))
            .put("body", text.take(1000))
            .put("app_version", version)
            .put("language", Locale.getDefault().language)
            .toString()
        thread(isDaemon = true) {
            try {
                val c = URL("$base/feedback").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.connectTimeout = 10000; c.readTimeout = 10000
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val resp = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)
                    ?.bufferedReader()?.readText() ?: ""
                val code = c.responseCode
                c.disconnect()
                when {
                    code in 200..299 -> done(true, "Message sent ✓ Thank you!")
                    resp.contains("global_daily_limit") -> done(false, GLOBAL_LIMIT_MESSAGE)
                    resp.contains("user_daily_limit") -> done(false, USER_LIMIT_MESSAGE)
                    else -> done(false, "Could not send (HTTP $code). Try again later.")
                }
            } catch (_: Throwable) {
                done(false, "Could not send. Check your connection and try again.")
            }
        }
    }
}
