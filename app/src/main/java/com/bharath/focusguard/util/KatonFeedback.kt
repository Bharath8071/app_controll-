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
 * Somber tactile & synthesized-PCM audio feedback for the guilt-driven mascot mechanic.
 * Zero external audio assets needed; respects silent/vibrate ringer mode automatically.
 */
object KatonFeedback {
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val SAMPLE_RATE = 22050

    /**
     * stage 1 (100%..66%): dull soft thud + light vibration
     * stage 2 (65%..33%):  lower heavy crack/whimper + stronger vibration
     * stage 3 (32%..1%):   deep weak pulse + slow heavy vibration
     */
    fun playHit(context: Context, stage: Int) {
        when (stage) {
            1 -> {
                vibrateOneShot(context, durationMs = 28L, amplitude = 95)
                playToneAsync(context, startHz = 148.0, endHz = 82.0, durationMs = 68, volume = 0.28)
            }
            2 -> {
                vibrateOneShot(context, durationMs = 46L, amplitude = 160)
                playToneAsync(context, startHz = 118.0, endHz = 62.0, durationMs = 95, volume = 0.34)
            }
            else -> {
                vibrateWaveform(context, longArrayOf(0L, 42L, 38L, 62L), intArrayOf(0, 190, 0, 120))
                playToneAsync(context, startHz = 96.0, endHz = 48.0, durationMs = 125, volume = 0.38)
            }
        }
    }

    /** Somber power-down drop when the mascot hits 0 HP. */
    fun playKo(context: Context) {
        vibrateWaveform(context, longArrayOf(0L, 120L, 65L, 240L), intArrayOf(0, 210, 0, 110))
        playToneAsync(context, startHz = 210.0, endHz = 52.0, durationMs = 420, volume = 0.40)
    }

    /** Gentle quiet exhale when the mascot recovers back to full HP after 3s idle. */
    fun playHealed(context: Context) {
        vibrateOneShot(context, durationMs = 22L, amplitude = 60)
        playToneAsync(context, startHz = 260.0, endHz = 330.0, durationMs = 180, volume = 0.16)
    }

    /** Subtle warm confirmation when reviving the mascot manually. */
    fun playRevive(context: Context) {
        vibrateOneShot(context, durationMs = 30L, amplitude = 90)
        playToneAsync(context, startHz = 280.0, endHz = 410.0, durationMs = 190, volume = 0.20)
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
            var track: AudioTrack? = null
            try {
                val sampleCount = (SAMPLE_RATE * durationMs) / 1000
                val pcm = ShortArray(sampleCount)
                var phase = 0.0
                for (i in 0 until sampleCount) {
                    val t = i.toDouble() / sampleCount
                    val freq = startHz + (endHz - startHz) * t
                    phase += (2.0 * PI * freq) / SAMPLE_RATE
                    // Fast soft attack + exponential somber decay
                    val attack = (i.toDouble() / (SAMPLE_RATE * 0.008)).coerceAtMost(1.0)
                    val decay = exp(-3.4 * t)
                    val wave = sin(phase) * 0.85 + sin(phase * 0.5) * 0.15
                    val sample = (wave * attack * decay * volume * Short.MAX_VALUE).toInt()
                    pcm[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val bufferBytes = pcm.size * 2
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
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 40L)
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
}
