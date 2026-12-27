package com.neshantour.app

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceAssistant(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false
    var isMuted: Boolean = false
    var lastMessage: String = ""
        private set

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val faResult = tts?.setLanguage(Locale("fa", "IR"))
            if (faResult == TextToSpeech.LANG_MISSING_DATA || faResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale("fa"))
            }
            tts?.setSpeechRate(0.95f)
            ready = true
        }
    }

    fun speak(message: String, force: Boolean = false) {
        lastMessage = message
        if (isMuted && !force) return
        if (ready) {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "neshantour_${System.currentTimeMillis()}")
        }
    }

    fun repeatLast() {
        if (lastMessage.isNotBlank()) speak(lastMessage, force = true)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
