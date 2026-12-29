package com.onebitmonochrome.blacksbbox.util

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import androidx.preference.PreferenceManager
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLongArray
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.tanh

/**
 * LainBox UI Sound Engine: zero-latency SoundPool synth over generated
 * 16-bit mono WAV tones. Defaults to the crisp "retro" 8-bit chiptune
 * pack (pulse, square, triangle waves, arcade arpeggios and pitch sweeps);
 * users can switch to "soft" in Look & feel > Sound effects.
 */
object LainSounds {
    val ACTIONS = listOf(
        "tap" to "Tap",
        "toggle_on" to "Toggle on",
        "toggle_off" to "Toggle off",
        "navigation" to "Navigation",
        "launch" to "App launch",
        "success" to "Success",
        "error" to "Error",
        "delete" to "Delete",
        "volume_adjust" to "Volume adjust"
    )

    const val PACK_RETRO = "retro"
    const val PACK_SOFT = "soft"
    private const val PREF_PACK = "sound_pack"

    private const val SFX_PRELOAD_DELAY_MS = 900L
    private const val SAMPLE_RATE = 22050
    private val IS_ROBOLECTRIC =
        "robolectric".equals(Build.FINGERPRINT, ignoreCase = true)

    private val loader = Executors.newSingleThreadExecutor { r ->
        Thread(r, "lain-sfx-loader").apply { isDaemon = true }
    }
    private val player = Executors.newSingleThreadExecutor { r ->
        Thread(r, "lain-sfx-player").apply {
            isDaemon = true; priority = Thread.MAX_PRIORITY
        }
    }
    private val lastAt = AtomicLongArray(ACTIONS.size)
    private val soundIds = ConcurrentHashMap<String, Int>()
    private val loaded = ConcurrentHashMap.newKeySet<Int>()

    @Volatile private var pool: SoundPool? = null
    @Volatile private var initializedPack: String? = null
    @Volatile private var clickSuppressUntil = 0L
    @Volatile private var activeClickStream = 0
    @Volatile private var audioManager: AudioManager? = null
    @Volatile private var notificationManager: NotificationManager? = null

    fun currentPack(context: Context): String = try {
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(PREF_PACK, PACK_RETRO) ?: PACK_RETRO
    } catch (_: Exception) { PACK_RETRO }

    fun setPack(context: Context, pack: String) {
        val normalized = if (pack == PACK_SOFT) PACK_SOFT else PACK_RETRO
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit().putString(PREF_PACK, normalized).apply()
        reloadPack(context, normalized)
    }

    private fun phoneIsQuiet(): Boolean {
        val ringer = audioManager?.ringerMode
            ?: AudioManager.RINGER_MODE_NORMAL
        val filter = notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        return ringer != AudioManager.RINGER_MODE_NORMAL ||
            (filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
    }

    fun init(context: Context) {
        if (IS_ROBOLECTRIC) return
        val desiredPack = currentPack(context)
        if (initializedPack == desiredPack && pool != null) return
        reloadPack(context, desiredPack)
    }

    private fun reloadPack(context: Context, pack: String) {
        val appCtx = context.applicationContext
        audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        notificationManager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        synchronized(this) {
            if (initializedPack == pack && pool != null) return
            initializedPack = pack
        }
        loader.execute {
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val sp = SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(attrs)
                    .build()
                val newIds = ConcurrentHashMap<String, Int>()
                val newLoaded = ConcurrentHashMap.newKeySet<Int>()
                sp.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        newLoaded += sampleId
                        loaded += sampleId
                    }
                }
                val oldPool = pool
                pool = sp
                soundIds.clear()
                loaded.clear()

                val dir = File(appCtx.cacheDir, "lain-sfx").apply { mkdirs() }
                val first = listOf("tap", "toggle_on", "toggle_off", "volume_adjust", "navigation")
                first.forEach { action ->
                    val sid = sp.load(toneFile(dir, pack, action).absolutePath, 1)
                    newIds[action] = sid
                    soundIds[action] = sid
                }
                runCatching { Thread.sleep(SFX_PRELOAD_DELAY_MS) }
                ACTIONS.map { it.first }
                    .filter { it !in first }
                    .forEach { action ->
                        val sid = sp.load(toneFile(dir, pack, action).absolutePath, 1)
                        newIds[action] = sid
                        soundIds[action] = sid
                    }
                oldPool?.let { old ->
                    runCatching {
                        Thread.sleep(300L)
                        old.release()
                    }
                }
            }
        }
    }

    fun play(context: Context, action: String, preview: Boolean = false) {
        try {
            if (IS_ROBOLECTRIC) return
            init(context)
            val sp = PreferenceManager.getDefaultSharedPreferences(context)
            val volume = sp.getInt("sound_volume", 75).coerceIn(0, 100) / 100f
            if (volume <= 0.01f) return
            if (!preview) {
                if (!sp.getBoolean("sound_enabled", true)) return
                if (!sp.getBoolean("sound_$action", true)) return
                if (sp.getBoolean("sound_respect_silent", true) && phoneIsQuiet()) return
            }
            val soundPool = pool ?: return
            val sid = soundIds[action] ?: return
            if (sid !in loaded) return
            val now = SystemClock.elapsedRealtime()
            if (!preview && action == "tap" && now < clickSuppressUntil) return
            val idx = ACTIONS.indexOfFirst { it.first == action }
            if (idx < 0) return
            val gap = when (action) {
                "tap" -> 80L
                "volume_adjust" -> 55L
                "toggle_on", "toggle_off" -> 85L
                else -> 140L
            }
            val prev = lastAt.get(idx)
            if (!preview && now - prev < gap) return
            if (!lastAt.compareAndSet(idx, prev, now)) return
            if (!preview && action != "tap" && action != "volume_adjust") {
                clickSuppressUntil = now + 150L
            }
            val gain = volume.toDouble().pow(1.35).toFloat().coerceIn(0f, 1f)
            player.execute {
                runCatching {
                    if (action == "tap" || action == "volume_adjust") {
                        if (activeClickStream != 0) soundPool.stop(activeClickStream)
                        activeClickStream = soundPool.play(sid, gain, gain, 1, 0, 1f)
                    } else {
                        if (activeClickStream != 0) {
                            soundPool.stop(activeClickStream)
                            activeClickStream = 0
                        }
                        soundPool.play(sid, gain, gain, 2, 0, 1f)
                    }
                }
            }
        } catch (_: Exception) { }
    }

    // ---- Waveform synth -------------------------------------------------

    private enum class Wave { SINE, PULSE25, SQUARE, TRIANGLE, NOISE_TONE }

    private data class Note(
        val fromHz: Double,
        val toHz: Double,
        val startMs: Int,
        val durMs: Int,
        val amp: Double = 0.72,
        val wave: Wave = Wave.PULSE25,
        val crushBits: Int = 0
    )

    private fun recipe(pack: String, action: String): List<Note> {
        if (pack == PACK_SOFT) return softRecipe(action)
        return retroRecipe(action)
    }

    /** Crisp 8-bit chiptune / retro handheld arcade soundscape. */
    private fun retroRecipe(action: String): List<Note> = when (action) {
        // Short crisp 25%-duty pulse menu blip
        "tap" -> listOf(
            Note(1046.5, 1318.5, 0, 32, 0.50, Wave.PULSE25, 6),
            Note(784.0, 659.3, 18, 28, 0.25, Wave.TRIANGLE, 6)
        )
        // Upbeat ascending arcade power-up chirp
        "toggle_on" -> listOf(
            Note(523.3, 523.3, 0, 48, 0.58, Wave.PULSE25, 6),
            Note(659.3, 659.3, 42, 48, 0.60, Wave.PULSE25, 6),
            Note(1046.5, 1174.7, 84, 92, 0.64, Wave.SQUARE, 6)
        )
        // Snappy descending power-down blip
        "toggle_off" -> listOf(
            Note(784.0, 740.0, 0, 50, 0.56, Wave.SQUARE, 6),
            Note(523.3, 392.0, 46, 95, 0.52, Wave.TRIANGLE, 6)
        )
        // Quick sci-fi warp whoosh sweep
        "navigation" -> listOf(
            Note(440.0, 987.8, 0, 72, 0.48, Wave.PULSE25, 6),
            Note(880.0, 1318.5, 38, 65, 0.34, Wave.TRIANGLE, 6)
        )
        // Bright rocket-start chiptune launch
        "launch" -> listOf(
            Note(392.0, 784.0, 0, 70, 0.56, Wave.PULSE25, 6),
            Note(587.3, 1174.7, 55, 75, 0.58, Wave.SQUARE, 6),
            Note(784.0, 1568.0, 110, 140, 0.62, Wave.PULSE25, 6)
        )
        // Classic 4-note retro coin / victory arpeggio (E5-G5-B5-E6)
        "success" -> listOf(
            Note(659.3, 659.3, 0, 62, 0.62, Wave.PULSE25, 6),
            Note(784.0, 784.0, 56, 62, 0.62, Wave.PULSE25, 6),
            Note(987.8, 987.8, 112, 66, 0.65, Wave.SQUARE, 6),
            Note(1318.5, 1318.5, 168, 175, 0.68, Wave.PULSE25, 6),
            Note(329.6, 329.6, 168, 160, 0.32, Wave.TRIANGLE, 6)
        )
        // Chunky low 8-bit buzzer double-beep
        "error" -> listOf(
            Note(196.0, 185.0, 0, 105, 0.72, Wave.SQUARE, 5),
            Note(146.8, 123.5, 118, 165, 0.76, Wave.NOISE_TONE, 5)
        )
        // Retro laser-fall zap sweep
        "delete" -> listOf(
            Note(987.8, 174.6, 0, 145, 0.60, Wave.SQUARE, 5),
            Note(493.9, 110.0, 30, 125, 0.36, Wave.TRIANGLE, 5)
        )
        // Micro-tick pip
        "volume_adjust" -> listOf(
            Note(1174.7, 1318.5, 0, 26, 0.44, Wave.PULSE25, 6)
        )
        else -> listOf(Note(1046.5, 1318.5, 0, 34, 0.50, Wave.PULSE25, 6))
    }

    /** Soft sine-harmonic fallback pack. */
    private fun softRecipe(action: String): List<Note> = when (action) {
        "toggle_on" -> listOf(
            Note(659.0, 659.0, 0, 65, 0.65, Wave.SINE),
            Note(988.0, 988.0, 50, 105, 0.65, Wave.SINE))
        "toggle_off" -> listOf(
            Note(740.0, 740.0, 0, 60, 0.6, Wave.SINE),
            Note(523.0, 523.0, 48, 95, 0.6, Wave.SINE))
        "navigation" -> listOf(Note(523.0, 784.0, 0, 110, 0.55, Wave.SINE))
        "launch" -> listOf(
            Note(523.0, 784.0, 0, 90, 0.6, Wave.SINE),
            Note(784.0, 1047.0, 75, 140, 0.65, Wave.SINE))
        "success" -> listOf(
            Note(659.0, 659.0, 0, 80, 0.65, Wave.SINE),
            Note(784.0, 784.0, 65, 80, 0.65, Wave.SINE),
            Note(1047.0, 1047.0, 130, 160, 0.7, Wave.SINE))
        "error" -> listOf(
            Note(233.0, 233.0, 0, 115, 0.75, Wave.SINE),
            Note(185.0, 185.0, 105, 170, 0.75, Wave.SINE))
        "delete" -> listOf(Note(440.0, 196.0, 0, 155, 0.65, Wave.SINE))
        "volume_adjust" -> listOf(Note(988.0, 988.0, 0, 38, 0.48, Wave.SINE))
        else -> listOf(Note(880.0, 659.0, 0, 48, 0.55, Wave.SINE))
    }

    private fun toneFile(dir: File, pack: String, action: String): File {
        val file = File(dir, "lain_sfx_v2_${pack}_$action.wav")
        val bytes = renderWav(recipe(pack, action))
        if (!file.exists() || file.length() != bytes.size.toLong()) {
            file.writeBytes(bytes)
        }
        return file
    }

    private fun sampleWave(phase: Double, wave: Wave): Double {
        val norm = (phase / (2.0 * PI)) % 1.0
        val u = if (norm < 0.0) norm + 1.0 else norm
        return when (wave) {
            Wave.SINE -> sin(phase) + 0.25 * sin(2.0 * phase) + 0.06 * sin(3.0 * phase)
            Wave.PULSE25 -> if (u < 0.25) 0.85 else -0.35
            Wave.SQUARE -> if (u < 0.5) 0.65 else -0.65
            Wave.TRIANGLE -> when {
                u < 0.25 -> u * 4.0
                u < 0.75 -> 2.0 - u * 4.0
                else -> u * 4.0 - 4.0
            }
            Wave.NOISE_TONE -> {
                val sq = if (u < 0.5) 0.62 else -0.62
                val grit = if ((((phase * 17.3).toInt()) and 1) == 0) 0.22 else -0.22
                sq + grit
            }
        }
    }

    private fun renderWav(notes: List<Note>): ByteArray {
        val totalMs = notes.maxOf { it.startMs + it.durMs } + 24
        val frames = SAMPLE_RATE * totalMs / 1000
        val pcm = ShortArray(frames)
        for (note in notes) {
            val start = SAMPLE_RATE * note.startMs / 1000
            val count = SAMPLE_RATE * note.durMs / 1000
            var phase = 0.0
            val quantLevels = if (note.crushBits > 0) (1 shl note.crushBits).toDouble() else 0.0
            for (i in 0 until count) {
                if (start + i >= pcm.size) break
                val t = i.toDouble() / count
                val hz = note.fromHz + (note.toHz - note.fromHz) * t
                phase += 2.0 * PI * hz / SAMPLE_RATE
                val attack = (1.0 - exp(-120.0 * i / SAMPLE_RATE))
                val decay = when (note.wave) {
                    Wave.SINE -> exp(-3.4 * t)
                    else -> exp(-2.8 * t) * (if (t > 0.85) (1.0 - t) / 0.15 else 1.0)
                }
                var s = sampleWave(phase, note.wave) * note.amp * attack * decay
                if (quantLevels > 0.0) {
                    s = round(s * quantLevels) / quantLevels
                }
                val mixed = pcm[start + i] / 32767.0 + tanh(s) * 0.68
                pcm[start + i] = (mixed.coerceIn(-1.0, 1.0) * 32767).toInt().toShort()
            }
        }
        val dataSize = frames * 2
        val out = ByteArray(44 + dataSize)
        fun putInt(off: Int, v: Int) {
            for (b in 0..3) out[off + b] = (v shr (8 * b)).toByte()
        }
        fun putShort(off: Int, v: Int) {
            out[off] = v.toByte(); out[off + 1] = (v shr 8).toByte()
        }
        "RIFF".toByteArray().copyInto(out, 0)
        putInt(4, 36 + dataSize)
        "WAVEfmt ".toByteArray().copyInto(out, 8)
        putInt(16, 16); putShort(20, 1); putShort(22, 1)
        putInt(24, SAMPLE_RATE); putInt(28, SAMPLE_RATE * 2)
        putShort(32, 2); putShort(34, 16)
        "data".toByteArray().copyInto(out, 36)
        putInt(40, dataSize)
        for (i in pcm.indices) putShort(44 + i * 2, pcm[i].toInt())
        return out
    }
}
