package com.recallingmemories.domain.usecase

import java.util.Locale

/** 视频附件的时长/体积限制与展示格式化（纯逻辑，便于 JVM 单测）。 */
enum class VideoValidationError {
    EMPTY,
    TOO_LONG,
    TOO_LARGE
}

object VideoAttachmentPolicy {
    const val MAX_DURATION_MS = 60_000L
    const val MAX_SIZE_BYTES = 100L * 1024 * 1024

    fun validate(durationMs: Long, sizeBytes: Long): VideoValidationError? = when {
        sizeBytes <= 0L -> VideoValidationError.EMPTY
        sizeBytes > MAX_SIZE_BYTES -> VideoValidationError.TOO_LARGE
        durationMs > MAX_DURATION_MS -> VideoValidationError.TOO_LONG
        else -> null
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    fun formatSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${bytes / 1024} KB"
    }
}
