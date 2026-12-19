package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoAttachmentPolicyTest {

    @Test
    fun validateRejectsEmptyTooLargeAndTooLong() {
        assertEquals(VideoValidationError.EMPTY, VideoAttachmentPolicy.validate(0L, 0L))
        assertEquals(
            VideoValidationError.TOO_LARGE,
            VideoAttachmentPolicy.validate(5_000L, VideoAttachmentPolicy.MAX_SIZE_BYTES + 1)
        )
        assertEquals(
            VideoValidationError.TOO_LONG,
            VideoAttachmentPolicy.validate(VideoAttachmentPolicy.MAX_DURATION_MS + 1, 1024L)
        )
        assertNull(VideoAttachmentPolicy.validate(VideoAttachmentPolicy.MAX_DURATION_MS, 1024L))
        assertNull(VideoAttachmentPolicy.validate(15_000L, VideoAttachmentPolicy.MAX_SIZE_BYTES))
    }

    @Test
    fun formatDurationShowsMinutesAndSeconds() {
        assertEquals("0:00", VideoAttachmentPolicy.formatDuration(0L))
        assertEquals("0:45", VideoAttachmentPolicy.formatDuration(45_900L))
        assertEquals("1:00", VideoAttachmentPolicy.formatDuration(60_000L))
        assertEquals("2:05", VideoAttachmentPolicy.formatDuration(125_000L))
    }

    @Test
    fun formatSizeUsesMbAndKb() {
        assertEquals("512 KB", VideoAttachmentPolicy.formatSize(512L * 1024))
        assertEquals("1.5 MB", VideoAttachmentPolicy.formatSize((1.5 * 1024 * 1024).toLong()))
    }
}
