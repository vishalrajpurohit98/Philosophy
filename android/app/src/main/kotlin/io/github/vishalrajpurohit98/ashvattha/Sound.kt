package io.github.vishalrajpurohit98.ashvattha

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Reads a verse with the phone's own voice. */
class Voice(context: Context) {
    @Volatile private var ready = false
    private val tts = TextToSpeech(context.applicationContext) { ready = it == TextToSpeech.SUCCESS }

    /** Returns a message for the reader if the verse can't be read. */
    fun read(c: Card): String? {
        val (tag, name) = when (c.lang) { "grc" -> "el-GR" to "Greek"; "zh-Hant" -> "zh-TW" to "Chinese"; else -> "hi-IN" to "Hindi" }
        if (!ready || tts.setLanguage(Locale.forLanguageTag(tag)) < TextToSpeech.LANG_AVAILABLE) return "No $name voice is installed on this phone"
        tts.setSpeechRate(0.7f)
        tts.speak(c.original, TextToSpeech.QUEUE_FLUSH, null, c.id)
        return null
    }
    fun hush() { if (ready) tts.stop() }
    fun close() = tts.shutdown()
}

/** A soft tanpura: four plucked strings, worked out once and played in a loop. */
class Drone {
    private var track: AudioTrack? = null

    fun start() {
        if (track != null) return
        val rate = 22050; val step = (rate * 1.05).toInt(); val n = step * 4; val mix = FloatArray(n)
        listOf(98.0, 130.81, 130.81, 65.41).forEachIndexed { k, f ->
            for (i in 0 until n) { // each string rings on into the start of the loop, so that no seam is heard
                val t = i / rate.toDouble(); var v = 0.0
                for (h in 1..9) v += sin(2 * PI * f * h * t * (1 + 0.0002 * h)) / h * exp(-t * (0.5 + h * 0.22))
                mix[(k * step + i) % n] += (v * min(1.0, t / 0.04) * exp(-t * 0.55) * min(1.0, (n - i) / (rate * 0.4))).toFloat()
            }
        }
        val pcm = ShortArray(n) { (mix[it] * 3600).toInt().coerceIn(-32000, 32000).toShort() }
        track = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build().apply { write(pcm, 0, n); setLoopPoints(0, n, -1); play() }
        } catch (e: RuntimeException) { null } // no sound device
    }
    fun stop() { track?.run { pause(); release() }; track = null }
}
