package com.example.monitor

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.AlarmSoundStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

class AlarmBuzzer(private val context: Context) {

    private val playMutex = Mutex()

    fun isAlarmVolumeZero(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return audioManager.getStreamVolume(AudioManager.STREAM_ALARM) <= 0
    }

    suspend fun playBuzz(
        urgent: Boolean,
        style: AlarmSoundStyle = AlarmSoundStyle.BUZZER
    ) {
        playMutex.withLock {
            vibrateAlarm(urgent)
            if (style == AlarmSoundStyle.VIBRATE_ONLY) return@withLock

            withContext(Dispatchers.IO) {
                when (style) {
                    AlarmSoundStyle.BUZZER -> playStreamBuzzerTone(urgent)
                    AlarmSoundStyle.ALARM_RINGTONE -> playSystemAlarmRingtone(urgent)
                    AlarmSoundStyle.VIBRATE_ONLY -> Unit
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateAlarm(urgent: Boolean) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return

        val timings = if (urgent) {
            longArrayOf(0, 380, 120, 380, 120, 480)
        } else {
            longArrayOf(0, 280, 120, 280)
        }
        val amplitudes = if (urgent) {
            intArrayOf(0, 255, 0, 255, 0, 255)
        } else {
            intArrayOf(0, 230, 0, 230)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                vibrator.vibrate(effect, attrs)
            }
        } else {
            vibrator.vibrate(timings, -1)
        }
    }

    private fun alarmAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

    private fun withAlarmAudioFocus(block: () -> Unit) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        var focusRequest: AudioFocusRequest? = null
        if (audioManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(alarmAudioAttributes())
                .setWillPauseWhenDucked(false)
                .build()
            try {
                audioManager.requestAudioFocus(focusRequest)
            } catch (_: Throwable) {
            }
        }
        try {
            block()
        } finally {
            if (audioManager != null && focusRequest != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    audioManager.abandonAudioFocusRequest(focusRequest)
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun playStreamBuzzerTone(urgent: Boolean) {
        val sampleRate = 22050
        val pulseCount = if (urgent) 3 else 2
        val pulseDurationMs = if (urgent) 300 else 250
        val gapDurationMs = 110
        val totalMs = pulseCount * pulseDurationMs + (pulseCount - 1) * gapDurationMs
        val totalSamples = (sampleRate * totalMs) / 1000
        val samples = ShortArray(totalSamples)

        val pulseSamples = (sampleRate * pulseDurationMs) / 1000
        val gapSamples = (sampleRate * gapDurationMs) / 1000
        val cycleSamples = pulseSamples + gapSamples

        // Penetrating high-clarity dual-tone alarm frequencies
        val baseFreq = if (urgent) 880.0 else 660.0
        val harmonicFreq = if (urgent) 1318.5 else 990.0

        for (i in 0 until totalSamples) {
            val posInCycle = i % cycleSamples
            if (posInCycle < pulseSamples) {
                val fadeSamples = 220
                val env = when {
                    posInCycle < fadeSamples -> posInCycle.toDouble() / fadeSamples
                    posInCycle > pulseSamples - fadeSamples -> (pulseSamples - posInCycle).toDouble() / fadeSamples
                    else -> 1.0
                }
                val t = i.toDouble() / sampleRate
                val wave = 0.60 * sin(2.0 * PI * baseFreq * t) +
                    0.35 * sin(2.0 * PI * harmonicFreq * t) +
                    0.20 * sin(2.0 * PI * (baseFreq * 2.0) * t)
                samples[i] = (wave.coerceIn(-1.0, 1.0) * env * Short.MAX_VALUE * 0.95).toInt().toShort()
            } else {
                samples[i] = 0
            }
        }

        val audioFormat = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferBytes = max(max(minBuffer, 4096), sampleRate / 2)

        withAlarmAudioFocus {
            var playedWithTrack = false
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(alarmAudioAttributes())
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.setVolume(AudioTrack.getMaxVolume())
                    track.play()
                    var offset = 0
                    while (offset < samples.size) {
                        val written = track.write(samples, offset, samples.size - offset)
                        if (written <= 0) break
                        offset += written
                    }
                    // Allow hardware buffer to drain completely before stopping
                    Thread.sleep(220L)
                    playedWithTrack = offset > 0
                }
            } catch (_: Throwable) {
                playedWithTrack = false
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }

            if (!playedWithTrack) {
                playFallbackToneGenerator(urgent)
            }
        }
    }

    private fun playSystemAlarmRingtone(urgent: Boolean) {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        if (alarmUri == null) {
            playStreamBuzzerTone(urgent)
            return
        }

        withAlarmAudioFocus {
            var player: MediaPlayer? = null
            var played = false
            try {
                player = MediaPlayer().apply {
                    setAudioAttributes(alarmAudioAttributes())
                    setDataSource(context, alarmUri)
                    setVolume(1.0f, 1.0f)
                    prepare()
                    start()
                }
                Thread.sleep(if (urgent) 2200L else 1500L)
                played = true
            } catch (_: Throwable) {
                played = false
            } finally {
                try {
                    player?.stop()
                    player?.release()
                } catch (_: Throwable) {
                }
            }
            if (!played) {
                playStreamBuzzerTone(urgent)
            }
        }
    }

    private fun playFallbackToneGenerator(urgent: Boolean) {
        var tg: ToneGenerator? = null
        try {
            tg = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            tg.startTone(
                if (urgent) ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK else ToneGenerator.TONE_PROP_BEEP2,
                if (urgent) 900 else 600
            )
            Thread.sleep(if (urgent) 950L else 650L)
        } catch (_: Throwable) {
        } finally {
            try {
                tg?.release()
            } catch (_: Throwable) {
            }
        }
    }
}
