package com.notis.choir.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Plays piano-like tones generated in code, so the app needs no sound files. */
class PianoSynth {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val samples = ConcurrentHashMap<Int, ShortArray>()

    fun play(midiNote: Int) {
        scope.launch {
            val pcm = samples.getOrPut(midiNote) { synthesize(noteFrequency(midiNote)) }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            delay(DURATION_MS + 100L)
            track.release()
        }
    }

    fun release() = scope.cancel()

    private fun synthesize(freq: Double): ShortArray {
        val n = SAMPLE_RATE * DURATION_MS / 1000
        val out = DoubleArray(n)
        // A few harmonics with faster decay for higher ones gives a soft piano-like timbre.
        val harmonics = doubleArrayOf(1.0, 0.45, 0.22, 0.12, 0.06)
        var peak = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var v = 0.0
            for (h in harmonics.indices) {
                v += harmonics[h] * exp(-t * (1.2 + 0.9 * h)) * sin(2 * PI * freq * (h + 1) * t)
            }
            val attack = min(1.0, t / 0.004)
            val release = min(1.0, (n - i).toDouble() / (SAMPLE_RATE * 0.05))
            v *= attack * release
            out[i] = v
            peak = maxOf(peak, kotlin.math.abs(v))
        }
        val gain = 0.8 * Short.MAX_VALUE / peak
        return ShortArray(n) { (out[it] * gain).toInt().toShort() }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val DURATION_MS = 2200

        /** Equal temperament, A4 (MIDI 69) = 440 Hz. */
        fun noteFrequency(midiNote: Int): Double = 440.0 * 2.0.pow((midiNote - 69) / 12.0)
    }
}
