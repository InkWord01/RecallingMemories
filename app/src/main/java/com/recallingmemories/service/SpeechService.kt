package com.recallingmemories.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.util.Log
import com.recallingmemories.domain.usecase.SpeechTranscriptFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** 纯离线听写的界面状态。 */
enum class SpeechPhase { IDLE, PREPARING, LISTENING, COMPLETED, ERROR }

data class SpeechState(
    val phase: SpeechPhase = SpeechPhase.IDLE,
    /** 正在识别中的实时文字（含已确定片段 + 当前临时结果）。 */
    val partialText: String = "",
    /** 结束听写后的最终文本，由界面一次性插入光标并调用 consumeResult()。 */
    val finalText: String = "",
    val elapsedMs: Long = 0L,
    val errorMessage: String? = null,
    /** 每次成功结束递增，界面据此只插入一次结果。 */
    val resultId: Long = 0L
) {
    val isActive: Boolean get() = phase == SpeechPhase.PREPARING || phase == SpeechPhase.LISTENING
}

/**
 * 纯离线语音转文字服务。
 *
 * 使用随 APK 打包的 Vosk 中文小模型（vosk-model-small-cn-0.22，42MB 压缩包，Apache 2.0），
 * 首次使用会把 assets 中的模型释放到应用私有目录，之后完全离线识别：
 * 不联网、不依赖系统语音服务、不上传音频。识别采用流式 PCM（16kHz 单声道），
 * 实时输出中间结果；用户点「完成」或达到 60 秒上限后输出最终文本。
 */
@Singleton
class SpeechService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "SpeechService"
        private const val ASSET_MODEL_DIR = "vosk-model-small-cn"
        private const val MODEL_DIR_NAME = "vosk-model-small-cn"
        private const val SAMPLE_RATE = 16000
        private const val READ_BUFFER_SAMPLES = 4000 // 0.25 秒
        const val MAX_DURATION_MS = 60_000L
        const val MAX_RESULT_CHARS = 500
    }

    private class SpeechFailure(message: String) : Exception(message)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()
    private val modelLock = Any()

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var sessionJob: Job? = null
    private var cachedModel: Model? = null

    @Volatile
    private var stopRequested = false

    @Volatile
    private var cancelRequested = false

    /** 兼容旧 UI/调用方：是否正在准备或聆听。 */
    val isActive: Boolean get() = _state.value.isActive

    fun start() {
        synchronized(stateLock) {
            if (_state.value.isActive) return
            stopRequested = false
            cancelRequested = false
            _state.value = SpeechState(phase = SpeechPhase.PREPARING)
            sessionJob = scope.launch { runSession() }
        }
    }

    /** 用户点「完成」：结束录音并输出最终识别文本；模型准备阶段直接取消，不产生结果。 */
    fun finish() {
        val current = _state.value
        if (current.phase == SpeechPhase.PREPARING) {
            cancel()
            return
        }
        if (current.phase == SpeechPhase.LISTENING) {
            stopRequested = true
        }
    }

    /** 取消听写并丢弃结果。 */
    fun cancel() {
        synchronized(stateLock) {
            cancelRequested = true
            stopRequested = true
            sessionJob?.cancel()
            sessionJob = null
            _state.value = SpeechState()
        }
    }

    /** 界面消费最终文本后复位到空闲状态。 */
    fun consumeResult() {
        val current = _state.value
        if (current.phase == SpeechPhase.COMPLETED) {
            _state.value = SpeechState(resultId = current.resultId)
        }
    }

    /** 关闭错误提示，回到空闲状态。 */
    fun dismissError() {
        if (_state.value.phase == SpeechPhase.ERROR) {
            _state.value = SpeechState(resultId = _state.value.resultId)
        }
    }

    private suspend fun runSession() {
        try {
            val model = ensureModel()
            if (cancelRequested) return
            val recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
            var audioRecord: AudioRecord? = null
            val finalized = StringBuilder()
            var lastPartial = ""
            val startedAt = SystemClock.elapsedRealtime()
            try {
                audioRecord = createAudioRecord()
                if (cancelRequested) return
                audioRecord.startRecording()
                _state.value = SpeechState(phase = SpeechPhase.LISTENING)
                val buffer = ShortArray(READ_BUFFER_SAMPLES)
                while (isActive && !stopRequested) {
                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read < 0) {
                        throw SpeechFailure("无法读取麦克风，请检查是否被其他应用占用")
                    }
                    if (read == 0) continue
                    if (recognizer.acceptWaveForm(buffer, read)) {
                        val chunk = parseTextField(recognizer.result)
                        if (chunk.isNotBlank()) finalized.append(chunk).append(' ')
                        lastPartial = ""
                    } else {
                        lastPartial = parsePartialField(recognizer.partialResult)
                    }
                    val elapsed = SystemClock.elapsedRealtime() - startedAt
                    val preview = SpeechTranscriptFormatter.normalize(
                        listOf(finalized.toString(), lastPartial).joinToString(" ")
                    )
                    _state.value = SpeechState(
                        phase = SpeechPhase.LISTENING,
                        partialText = preview,
                        elapsedMs = elapsed,
                        resultId = _state.value.resultId
                    )
                    if (elapsed >= MAX_DURATION_MS) break
                    if (preview.codePointCount(0, preview.length) >= MAX_RESULT_CHARS) break
                }

                val finalChunk = parseTextField(recognizer.finalResult)
                val combined = SpeechTranscriptFormatter.normalize(
                    listOf(finalized.toString(), finalChunk.ifBlank { lastPartial }).joinToString(" ")
                )
                if (cancelRequested) return
                if (combined.isBlank()) {
                    _state.value = SpeechState(
                        phase = SpeechPhase.ERROR,
                        errorMessage = "没听清，再说一次",
                        resultId = _state.value.resultId
                    )
                } else {
                    val elapsed = SystemClock.elapsedRealtime() - startedAt
                    _state.value = SpeechState(
                        phase = SpeechPhase.COMPLETED,
                        partialText = combined,
                        finalText = combined,
                        elapsedMs = elapsed,
                        resultId = _state.value.resultId + 1
                    )
                }
            } finally {
                runCatching { audioRecord?.stop() }
                runCatching { audioRecord?.release() }
                runCatching { recognizer.close() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SpeechFailure) {
            if (!cancelRequested) {
                _state.value = SpeechState(
                    phase = SpeechPhase.ERROR,
                    errorMessage = e.message ?: "语音识别失败，请重试",
                    resultId = _state.value.resultId
                )
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Offline speech recognition failed", e)
            if (!cancelRequested) {
                _state.value = SpeechState(
                    phase = SpeechPhase.ERROR,
                    errorMessage = "离线语音识别失败，请重试",
                    resultId = _state.value.resultId
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(): AudioRecord {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferBytes = maxOf(minBuffer, READ_BUFFER_SAMPLES * 2 * 2)
        val record = runCatching {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.getOrElse {
            throw SpeechFailure("无法使用麦克风，请检查是否被其他应用占用")
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            throw SpeechFailure("无法使用麦克风，请检查是否被其他应用占用")
        }
        return record
    }

    private fun parsePartialField(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return runCatching { JSONObject(raw).optString("partial", "") }
            .getOrDefault("")
            .trim()
    }

    private fun parseTextField(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return runCatching { JSONObject(raw).optString("text", "") }
            .getOrDefault("")
            .trim()
    }

    private fun ensureModel(): Model {
        cachedModel?.let { return it }
        synchronized(modelLock) {
            cachedModel?.let { return it }
            val modelDir = ensureModelExtracted()
            val model = try {
                Model(modelDir.absolutePath)
            } catch (e: IOException) {
                throw SpeechFailure("离线语音模型加载失败，请重试")
            }
            cachedModel = model
            return model
        }
    }

    private fun ensureModelExtracted(): File {
        val target = File(context.filesDir, MODEL_DIR_NAME)
        val readyMarker = File(target, ".ready")
        val requiredFile = File(target, "am/final.mdl")
        if (readyMarker.exists() && requiredFile.exists()) return target

        val temp = File(context.filesDir, "$MODEL_DIR_NAME.tmp")
        try {
            if (temp.exists()) temp.deleteRecursively()
            copyAssetDirectory(context.assets, ASSET_MODEL_DIR, temp)
            if (!File(temp, "am/final.mdl").exists()) {
                throw IOException("Model asset incomplete")
            }
            File(temp, ".ready").writeText("ok")
            if (target.exists()) target.deleteRecursively()
            if (!temp.renameTo(target)) {
                temp.copyRecursively(target, overwrite = true)
                temp.deleteRecursively()
            }
            return target
        } catch (e: IOException) {
            runCatching { temp.deleteRecursively() }
            throw SpeechFailure("离线语音模型准备失败，请检查存储空间后重试")
        }
    }

    private fun copyAssetDirectory(assets: AssetManager, assetPath: String, destination: File) {
        val children = assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            destination.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                FileOutputStream(destination).use { output -> input.copyTo(output) }
            }
            return
        }
        destination.mkdirs()
        for (child in children) {
            copyAssetDirectory(assets, "$assetPath/$child", File(destination, child))
        }
    }
}