package com.rastaguard.ai.alerts

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale

class HazardAlertController(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var ttsReady = false
    private val toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
    }.getOrNull()

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("en", "IN"))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
            }
            tts?.setSpeechRate(1.05f)
            ttsReady = true
        }
    }

    fun triggerAlert(
        distanceMeters: Int,
        isSimulated: Boolean,
        enableTts: Boolean,
        enableVibration: Boolean
    ) {
        if (enableVibration) {
            vibrateHazardPattern()
        }
        if (enableTts) {
            val prefix = if (isSimulated) "Simulated NH52 demo. " else "Warning! "
            speak("${prefix}Pothole detected $distanceMeters meters ahead. Please slow down.")
        }
    }

    fun triggerCustomWarning(
        spokenMessage: String,
        enableTts: Boolean,
        enableVibration: Boolean,
        playTone: Boolean = true
    ) {
        if (playTone) {
            playWarningBeep()
        }
        if (enableVibration) {
            vibrateHazardPattern()
        }
        if (enableTts) {
            speak(spokenMessage)
        }
    }

    fun playWarningBeep() {
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
        }
    }

    fun speak(message: String) {
        if (!ttsReady) return
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "rasta_guard_alert_${System.currentTimeMillis()}")
    }

    fun vibrateHazardPattern() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val timings = longArrayOf(0L, 220L, 110L, 320L)
        val amplitudes = intArrayOf(0, 220, 0, 255)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(timings, -1)
        }
    }

    fun shutdown() {
        runCatching { toneGenerator?.release() }
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
