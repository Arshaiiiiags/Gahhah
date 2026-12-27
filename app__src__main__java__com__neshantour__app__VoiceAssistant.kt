package com.neshantour.app

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceAssistant(private val context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var usingEspeakDirect = false
    var isPersianTtsAvailable: Boolean = false
        private set
    var isMuted: Boolean = false
    var lastMessage: String = ""
        private set
    var engineStatusFa: String = "در حال اتصال به موتور صدای فارسی..."
        private set

    init {
        initTts(tryEspeakDirect = true)
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        }.getOrDefault(false)
    }

    private fun initTts(tryEspeakDirect: Boolean) {
        val espeakPkg = "com.reecedunn.espeak"
        if (tryEspeakDirect && isPackageInstalled(espeakPkg)) {
            usingEspeakDirect = true
            tts = TextToSpeech(context.applicationContext, this, espeakPkg)
        } else {
            usingEspeakDirect = false
            tts = TextToSpeech(context.applicationContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            tts?.setSpeechRate(0.95f)
            tts?.setPitch(1.0f)

            val faIr = tts?.setLanguage(Locale("fa", "IR"))
            val fa = if (faIr == TextToSpeech.LANG_MISSING_DATA || faIr == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale("fa"))
            } else faIr

            if (fa != TextToSpeech.LANG_MISSING_DATA && fa != TextToSpeech.LANG_NOT_SUPPORTED && fa != null && fa >= 0) {
                isPersianTtsAvailable = true
                engineStatusFa = if (usingEspeakDirect) {
                    "صدای فارسی (eSpeak NG مستقیم) فعال است ✅"
                } else {
                    "صدای فارسی فعال است ✅"
                }
            } else {
                isPersianTtsAvailable = false
                tts?.setLanguage(Locale.US)
                engineStatusFa = "بسته فارسی یافت نشد — پخش زنگ + صدای انگلیسی"
            }
            ready = true
        } else if (usingEspeakDirect) {
            // اگر اتصال مستقیم به eSpeak به هر دلیلی شکست خورد، برمی‌گردیم به موتور پیش‌فرض گوشی
            usingEspeakDirect = false
            tts?.shutdown()
            tts = null
            initTts(tryEspeakDirect = false)
        } else {
            ready = false
            engineStatusFa = "موتور صوتی در دسترس نیست (فقط زنگ راهنما)"
        }
    }

    private fun playChime(turnKind: TurnKind) {
        runCatching {
            val tone = when (turnKind) {
                TurnKind.ARRIVE -> ToneGenerator.TONE_PROP_BEEP2
                TurnKind.LEFT, TurnKind.SLIGHT_LEFT -> ToneGenerator.TONE_PROP_ACK
                TurnKind.RIGHT, TurnKind.SLIGHT_RIGHT -> ToneGenerator.TONE_PROP_BEEP
                TurnKind.UTURN -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
                else -> ToneGenerator.TONE_PROP_BEEP
            }
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            tg.startTone(tone, 180)
        }
    }

    private fun fallbackEnglish(kind: TurnKind): String = when (kind) {
        TurnKind.STRAIGHT -> "Go straight ahead"
        TurnKind.LEFT -> "Turn left"
        TurnKind.RIGHT -> "Turn right"
        TurnKind.SLIGHT_LEFT -> "Keep left"
        TurnKind.SLIGHT_RIGHT -> "Keep right"
        TurnKind.UTURN -> "Make a U-turn"
        TurnKind.ROUNDABOUT -> "Take the roundabout exit"
        TurnKind.ARRIVE -> "You have arrived at your destination"
    }

    fun speak(
        persianMessage: String,
        kind: TurnKind = TurnKind.STRAIGHT,
        englishFallback: String? = null,
        force: Boolean = false
    ) {
        lastMessage = persianMessage
        if (isMuted && !force) return

        playChime(kind)

        if (ready) {
            val textToSpeak = if (isPersianTtsAvailable) {
                persianMessage
            } else {
                englishFallback ?: fallbackEnglish(kind)
            }
            tts?.speak(
                textToSpeak,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "neshantour_${System.currentTimeMillis()}"
            )
        }
    }

    fun repeatLast() {
        if (lastMessage.isNotBlank()) speak(lastMessage, force = true)
    }

    fun openTtsSettings() {
        runCatching {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
