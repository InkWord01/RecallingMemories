package com.recallingmemories.service

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** 一次成功停止后的录音结果：filename 为 Attachments 目录下的相对文件名。 */
data class RecordedAudio(
    val filename: String,
    val durationMs: Long
)

/**
 * 应用内语音附件录制器：使用 MediaRecorder 直接录制 AAC/M4A 到 Attachments 目录。
 * 与语音转文字（SpeechRecognizer）互不干扰，作为真正的音频附件保存并可回放。
 */
@Singleton
class AudioRecorder @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    val elapsedMs: Long
        get() = if (isRecording) (SystemClock.elapsedRealtime() - startedAtMs).coerceAtLeast(0L) else 0L

    /** 开始录音；失败时释放资源并删除半成品文件。须在主线程调用。 */
    fun start(): Boolean {
        if (recorder != null) return false
        val filename = "${UUID.randomUUID()}.m4a"
        val file = File(AttachmentStore.getRootDir(), filename)
        var created: MediaRecorder? = null
        return try {
            created = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            created.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = created
            currentFile = file
            startedAtMs = SystemClock.elapsedRealtime()
            true
        } catch (_: Exception) {
            runCatching { created?.reset() }
            runCatching { created?.release() }
            runCatching { file.delete() }
            recorder = null
            currentFile = null
            false
        }
    }

    /**
     * 停止录音并返回结果；录音过短/编码器异常时返回 null 并删除文件。
     * 调用后无论成功与否都会释放 MediaRecorder。
     */
    fun stop(): RecordedAudio? {
        val active = recorder ?: return null
        val file = currentFile
        val duration = elapsedMs
        recorder = null
        currentFile = null
        return try {
            val stopped = runCatching { active.stop() }
            runCatching { active.reset() }
            runCatching { active.release() }
            if (stopped.isSuccess && file != null && file.exists() && file.length() > 0L) {
                RecordedAudio(filename = file.name, durationMs = duration)
            } else {
                runCatching { file?.delete() }
                null
            }
        } catch (_: Exception) {
            runCatching { active.release() }
            runCatching { file?.delete() }
            null
        }
    }

    /** 取消录音：停止并释放资源，同时删除已写入的临时音频文件。 */
    fun cancel() {
        val active = recorder
        val file = currentFile
        recorder = null
        currentFile = null
        if (active != null) {
            runCatching { active.stop() }
            runCatching { active.reset() }
            runCatching { active.release() }
        }
        runCatching { file?.delete() }
    }
}