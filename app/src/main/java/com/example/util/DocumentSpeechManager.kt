package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "DocumentSpeechManager"

data class SpeechState(
    val ready: Boolean = false,
    val speaking: Boolean = false,
    val activeKey: String? = null,
    val statusNotice: String? = null
)

class DocumentSpeechManager(context: Context) {

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    @Volatile
    private var activeBatchId: String? = null
    @Volatile
    private var lastChunkId: String? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    private fun isCurrentBatch(utteranceId: String?): Boolean {
                        val batch = activeBatchId ?: return false
                        return utteranceId != null && utteranceId.startsWith("${batch}_")
                    }

                    override fun onStart(utteranceId: String?) {
                        if (isCurrentBatch(utteranceId)) {
                            _state.value = _state.value.copy(speaking = true)
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId != null && utteranceId == lastChunkId) {
                            activeBatchId = null
                            lastChunkId = null
                            _state.value = _state.value.copy(speaking = false, activeKey = null)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (isCurrentBatch(utteranceId)) {
                            activeBatchId = null
                            lastChunkId = null
                            _state.value = _state.value.copy(
                                speaking = false,
                                activeKey = null,
                                statusNotice = "Sprachausgabe konnte nicht wiedergegeben werden."
                            )
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (isCurrentBatch(utteranceId)) {
                            activeBatchId = null
                            lastChunkId = null
                            _state.value = _state.value.copy(
                                speaking = false,
                                activeKey = null,
                                statusNotice = "Sprachausgabe fehlgeschlagen (Code $errorCode)."
                            )
                        }
                    }
                })
                _state.value = _state.value.copy(ready = true)
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                _state.value = _state.value.copy(
                    ready = false,
                    statusNotice = "Auf diesem Gerät ist keine Sprachausgabe (TTS) verfügbar."
                )
            }
        }
    }

    fun toggleSpeak(key: String, text: String, locale: Locale, languageLabel: String) {
        val current = _state.value
        if (current.speaking && current.activeKey == key) {
            stop()
            return
        }
        speak(key = key, text = text, locale = locale, languageLabel = languageLabel)
    }

    fun speak(key: String, text: String, locale: Locale, languageLabel: String) {
        val engine = tts
        if (engine == null || !_state.value.ready) {
            _state.value = _state.value.copy(
                statusNotice = "Sprachausgabe wird noch vorbereitet oder ist nicht verfügbar."
            )
            return
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            _state.value = _state.value.copy(statusNotice = "Kein Text zum Vorlesen vorhanden.")
            return
        }

        val langResult = engine.setLanguage(locale)
        val notice = when (langResult) {
            TextToSpeech.LANG_MISSING_DATA ->
                "Sprachpaket für $languageLabel fehlt auf dem Gerät. Bitte in den Android-Spracheinstellungen laden."
            TextToSpeech.LANG_NOT_SUPPORTED ->
                "Die Sprache $languageLabel wird von der installierten TTS-Engine nicht unterstützt."
            else -> null
        }

        if (langResult == TextToSpeech.LANG_NOT_SUPPORTED || langResult == TextToSpeech.LANG_MISSING_DATA) {
            _state.value = _state.value.copy(
                speaking = false,
                activeKey = null,
                statusNotice = notice
            )
            return
        }

        engine.stop()
        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3500)
        val chunks = splitIntoChunks(cleanText, maxLen)
        val batchId = UUID.randomUUID().toString()
        val finalId = "${batchId}_${chunks.lastIndex}"
        activeBatchId = batchId
        lastChunkId = finalId

        _state.value = _state.value.copy(
            speaking = true,
            activeKey = key,
            statusNotice = null
        )

        chunks.forEachIndexed { index, chunk ->
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, queueMode, null, "${batchId}_$index")
        }
    }

    fun stop() {
        activeBatchId = null
        lastChunkId = null
        tts?.stop()
        _state.value = _state.value.copy(speaking = false, activeKey = null)
    }

    fun clearNotice() {
        _state.value = _state.value.copy(statusNotice = null)
    }

    fun shutdown() {
        activeBatchId = null
        lastChunkId = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun splitIntoChunks(text: String, maxChunkSize: Int): List<String> {
        if (text.length <= maxChunkSize) return listOf(text)
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = (start + maxChunkSize).coerceAtMost(text.length)
            if (end < text.length) {
                val sentenceBreak = text.lastIndexOfAny(charArrayOf('.', '!', '?', '\n', '؟', '。'), end - 1)
                if (sentenceBreak > start + maxChunkSize / 2) {
                    end = sentenceBreak + 1
                }
            }
            val slice = text.substring(start, end).trim()
            if (slice.isNotEmpty()) result.add(slice)
            start = end
        }
        return result.ifEmpty { listOf(text.take(maxChunkSize)) }
    }
}
