package com.recallingmemories.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpeechService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var speechRecognizer: SpeechRecognizer? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    /** 设备是否存在可用的语音识别服务（无 Google 应用的国产机也可能有系统级识别服务）。 */
    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(): Boolean {
        if (_isRecording.value) return true

        // 无可用识别服务时不要 createSpeechRecognizer（部分实现会抛异常），直接返回失败。
        if (!isAvailable()) return false

        return try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isRecording.value = false
                }

                override fun onError(error: Int) {
                    // 出错后释放识别器，避免底层资源泄漏。
                    releaseRecognizer(recognizer)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        _transcript.value = matches[0]
                    }
                    releaseRecognizer(recognizer)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        _transcript.value = matches[0]
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            recognizer.startListening(intent)
            _isRecording.value = true
            _transcript.value = ""
            true
        } catch (e: Exception) {
            // 部分厂商 ROM 的 SpeechRecognizer 实现会抛异常，兜底返回失败而非崩溃。
            releaseRecognizer(speechRecognizer)
            false
        }
    }

    /** 仅当传入的识别器仍是当前实例时才清理，避免快速重启时误毁新实例。 */
    private fun releaseRecognizer(recognizer: SpeechRecognizer?) {
        if (speechRecognizer === recognizer) {
            speechRecognizer = null
        }
        runCatching { recognizer?.destroy() }
        _isRecording.value = false
    }

    fun stop() {
        val current = speechRecognizer
        speechRecognizer = null
        runCatching { current?.stopListening() }
        runCatching { current?.destroy() }
        _isRecording.value = false
    }

    fun clearTranscript() {
        _transcript.value = ""
    }
}