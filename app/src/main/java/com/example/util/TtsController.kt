package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class TtsController(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingSpeak: Pair<String, String>? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isAvailable = MutableStateFlow(true)
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _readyState = MutableStateFlow(false)
    val readyState: StateFlow<Boolean> = _readyState.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            _readyState.value = isReady
            _isAvailable.value = isReady
            if (isReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
                pendingSpeak?.let { (text, lang) ->
                    pendingSpeak = null
                    speakInternal(text, lang)
                }
            }
        }
    }

    fun speak(text: String, languageCode: String): Boolean {
        val engine = tts ?: return false
        if (!isReady) {
            pendingSpeak = text to languageCode
            return true
        }
        return speakInternal(text, languageCode, engine)
    }

    private fun speakInternal(
        text: String,
        languageCode: String,
        engine: TextToSpeech? = tts,
    ): Boolean {
        val activeEngine = engine ?: return false
        val locales = LocaleHelper.fallbackLocalesFor(languageCode)
        var selectedOk = false
        for (locale in locales) {
            val result = activeEngine.setLanguage(locale)
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                selectedOk = true
                break
            }
        }
        if (!selectedOk) {
            _isAvailable.value = false
            return false
        }
        _isAvailable.value = true
        activeEngine.setSpeechRate(0.92f)
        val utteranceId = UUID.randomUUID().toString()
        activeEngine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        _isSpeaking.value = true
        return true
    }

    fun stop() {
        pendingSpeak = null
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        pendingSpeak = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        _isSpeaking.value = false
    }
}
