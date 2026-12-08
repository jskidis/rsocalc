package com.skidis.rsocalc.service

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Minimal in-app TextToSpeech audio announcer stub.
 * Keeps interaction strictly inside the app's own activities and Compose hierarchy.
 */
class AudioAnnouncer(context: Context) : TextToSpeech.OnInitListener {
    private var textToSpeech: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady: Boolean = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            textToSpeech?.language = Locale.US
            isReady = true
        }
    }

    fun speak(message: String) {
        if (isReady) {
            textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    fun shutdown() {
        isReady = false
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
    }
}
