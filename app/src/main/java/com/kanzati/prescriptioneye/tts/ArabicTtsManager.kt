package com.kanzati.prescriptioneye.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

private const val TAG = "ArabicTtsManager"

/**
 * Wraps Android [TextToSpeech] configured for Arabic.
 *
 * Designed for low-literacy and elderly patients who need to hear their
 * medication instructions read aloud in their native dialect.
 *
 * Usage:
 *  1. Call [initialize] once (e.g. in Activity.onCreate or ViewModel init).
 *  2. Call [speak] whenever the patient taps "Read Aloud".
 *  3. Call [shutdown] in Activity.onDestroy or ViewModel.onCleared.
 */
class ArabicTtsManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false

    /**
     * Initialises the TTS engine asynchronously.
     *
     * [onReady] is called on the main thread when TTS is ready.
     * [onError] is called if the engine fails to load (e.g. missing Arabic TTS data).
     */
    fun initialize(
        onReady: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("ar"))
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    Log.w(TAG, "Arabic TTS language not supported on this device")
                    // Graceful degradation: fall back to default locale
                    tts?.language = Locale.getDefault()
                    onError("Arabic TTS not available; using device default language.")
                } else {
                    // Slightly slower rate improves comprehension for elderly users
                    tts?.setSpeechRate(0.85f)
                    tts?.setPitch(1.0f)
                    isReady = true
                    Log.d(TAG, "Arabic TTS initialized successfully")
                    onReady()
                }
            } else {
                Log.e(TAG, "TTS initialization failed with status: $status")
                onError("Text-to-Speech initialization failed.")
            }
        }
    }

    /**
     * Speaks [text] aloud in Arabic.
     *
     * If the engine is not yet ready, the call is silently dropped (the
     * UI should disable the button while [isReady] is false).
     *
     * @param text   The Arabic text to speak (plain string, no SSML).
     * @param onDone Called on the main thread when the utterance finishes or is stopped.
     */
    fun speak(text: String, onDone: (() -> Unit)? = null) {
        if (!isReady) {
            Log.w(TAG, "speak() called before TTS was ready; ignoring")
            return
        }
        val utteranceId = "tts_${System.currentTimeMillis()}"
        if (onDone != null) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { onDone() }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { onDone() }
            })
        }
        // QUEUE_FLUSH stops any in-progress speech before starting new text
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        Log.d(TAG, "Speaking: ${text.take(50)}…")
    }

    /** Stops any ongoing speech immediately. */
    fun stop() {
        tts?.stop()
    }

    /** Returns true if the TTS engine is currently speaking. */
    fun isSpeaking(): Boolean = tts?.isSpeaking ?: false

    /**
     * Releases TTS resources.
     * Must be called when the hosting component is destroyed to prevent leaks.
     */
    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
        Log.d(TAG, "TTS shutdown")
    }

    /** Whether the TTS engine is initialised and ready to speak. */
    fun isReady(): Boolean = isReady
}
