package com.bharath.focusguard.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Somber tactile & synthesized-PCM audio feedback expressing pain when hurting the mascot
 * and gentle comfort when petting it back to life. Zero external audio assets needed.
 */
object KatonFeedback {
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val SAMPLE_RATE = 22050

    /**
     * stage 1 (100%..66%): quiet dull thud + soft mournful downward sigh
     * stage 2 (65%..33%):  heavier hurt bend + dual sob tone
     * stage 3 (32%..1%):   deep trembling whimper + heavy slow heartbeat pulse
     */
    fun playHit(context: Context, stage: Int) {
        when (stage) {
            1 -> {
                vibrateOneShot(context, durationMs = 34L, amplitude = 105)
                playPainCryAsync(context, startHz = 340.0, midHz = 265.0, endHz = 195.0, durationMs = 155, volume = 0.24)
            }
            2 -> {
                vibrateWaveform(context, longArrayOf(0L, 46L, 34L, 28L), intArrayOf(0, 165, 0, 95))
                playPainCryAsync(context, startHz = 290.0, midHz = 205.0, endHz = 140.0, durationMs = 220, volume = 0.30)
            }
            else -> {
                vibrateWaveform(context, longArrayOf(0L, 58L, 48L, 74L), intArrayOf(0, 200, 0, 130))
                playPainCryAsync(context, startHz = 230.0, midHz = 150.0, endHz = 96.0, durationMs = 290, volume = 0.34)
            }
        }
    }

    /** Soft reluctant resistance buzz when user taps too quickly during hit cooldown. */
    fun playResist(context: Context) {
        vibrateOneShot(context, durationMs = 16L, amplitude = 55)
    }

    /** Somber descending power-down cry when the mascot hits 0 HP. */
    fun playKo(context: Context) {
        vibrateWaveform(context, longArrayOf(0L, 140L, 80L, 260L), intArrayOf(0, 215, 0, 105))
        playPainCryAsync(context, startHz = 280.0, midHz = 145.0, endHz = 56.0, durationMs = 560, volume = 0.36)
    }

    /** Tiny warm comfort purr & feather-light pulse while gently petting the sleeping mascot. */
    fun playPetPurr(context: Context, progress: Float) {
        val p = progress.coerceIn(0f, 1f)
        vibrateOneShot(context, durationMs = 18L, amplitude = (45 + (p * 40).toInt()).coerceIn(40, 95))
        val base = 190.0 + p * 90.0
        playToneAsync(context, startHz = base, endHz = base + 32.0, durationMs = 95, volume = 0.11)
    }

    /** Gentle quiet exhale when the mascot auto-heals after 3s idle. */
    fun playHealed(context: Context) {
        vibrateOneShot(context, durationMs = 22L, amplitude = 60)
        playToneAsync(context, startHz = 250.0, endHz = 320.0, durationMs = 190, volume = 0.15)
    }

    /** Warm soft revival chime when gentle petting reaches 100%. */
    fun playRevive(context: Context) {
        vibrateWaveform(context, longArrayOf(0L, 26L, 40L, 38L), intArrayOf(0, 80, 0, 120))
        playToneAsync(context, startHz = 280.0, endHz = 440.0, durationMs = 280, volume = 0.20)
    }

    private fun getVibrator(context: Context): Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    private fun vibrateOneShot(context: Context, durationMs: Long, amplitude: Int) {
        val v = getVibrator(context) ?: return
        if (!v.hasVibrator()) return
        try {
            v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        } catch (_: Exception) {
        }
    }

    private fun vibrateWaveform(context: Context, timings: LongArray, amplitudes: IntArray) {
        val v = getVibrator(context) ?: return
        if (!v.hasVibrator()) return
        try {
            if (v.hasAmplitudeControl()) {
                v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            }
        } catch (_: Exception) {
        }
    }

    private fun playPainCryAsync(
        context: Context,
        startHz: Double,
        midHz: Double,
        endHz: Double,
        durationMs: Int,
        volume: Double,
    ) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        audioScope.launch {
            var track: AudioTrack? = null
            try {
                val sampleCount = (SAMPLE_RATE * durationMs) / 1000
                val pcm = ShortArray(sampleCount)
                var phase = 0.0
                for (i in 0 until sampleCount) {
                    val t = i.toDouble() / sampleCount
                    // Two-segment sad downward pitch bend + subtle trembling vibrato
                    val rawFreq = if (t < 0.35) {
                        val lt = t / 0.35
                        startHz + (midHz - startHz) * lt
                    } else {
                        val lt = (t - 0.35) / 0.65
                        midHz + (endHz - midHz) * lt
                    }
                    val tremolo = 1.0 + 0.018 * sin(2.0 * PI * 14.0 * t)
                    phase += (2.0 * PI * rawFreq * tremolo) / SAMPLE_RATE
                    val attack = (i.toDouble() / (SAMPLE_RATE * 0.012)).coerceAtMost(1.0)
                    val decay = exp(-2.7 * t)
                    // Blended soft voice harmonic + muted low body thud on first 45ms
                    val thud = if (t < 0.18) sin(2.0 * PI * 85.0 * t) * exp(-18.0 * t) * 0.45 else 0.0
                    val voice = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.14 + sin(phase * 0.5) * 0.14)
                    val sample = ((voice * 0.8 + thud) * attack * decay * volume * Short.MAX_VALUE).toInt()
                    pcm[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                playPcmStatic(pcm, durationMs)
            } catch (_: Exception) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun playToneAsync(
        context: Context,
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        volume: Double,
    ) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        audioScope.launch {
            try {
                val sampleCount = (SAMPLE_RATE * durationMs) / 1000
                val pcm = ShortArray(sampleCount)
                var phase = 0.0
                for (i in 0 until sampleCount) {
                    val t = i.toDouble() / sampleCount
                    val freq = startHz + (endHz - startHz) * t
                    phase += (2.0 * PI * freq) / SAMPLE_RATE
                    val attack = (i.toDouble() / (SAMPLE_RATE * 0.014)).coerceAtMost(1.0)
                    val release = ((1.0 - t) * 3.5).coerceAtMost(1.0)
                    val wave = sin(phase) * 0.85 + sin(phase * 0.5) * 0.15
                    val sample = (wave * attack * release * volume * Short.MAX_VALUE).toInt()
                    pcm[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                playPcmStatic(pcm, durationMs)
            } catch (_: Exception) {
            }
        }
    }

    private fun playPcmStatic(pcm: ShortArray, durationMs: Int) {
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 40L)
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Exception) {
            }
        }
    }
}
