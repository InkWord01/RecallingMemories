package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordSavePolicyTest {

    @Test
    fun canSaveWithTextOrAttachmentsOnly() {
        assertTrue(RecordSavePolicy.canSave("今天很开心", hasAttachments = false))
        assertTrue(RecordSavePolicy.canSave("", hasAttachments = true))
        assertTrue(RecordSavePolicy.canSave("   ", hasAttachments = true))
        assertFalse(RecordSavePolicy.canSave("", hasAttachments = false))
        assertFalse(RecordSavePolicy.canSave("   ", hasAttachments = false))
    }

    @Test
    fun selectedMoodTakesPrecedenceOverScore() {
        assertEquals("🌿温柔", RecordSavePolicy.deriveMoodTag("🌿温柔", 95f))
        assertEquals("💡顿悟", RecordSavePolicy.deriveMoodTag("💡顿悟", 10f))
        assertEquals("平静", RecordSavePolicy.deriveMoodTag(null, 50f))
    }

    @Test
    fun scoreBoundariesMapToExpectedMoodLabels() {
        assertEquals("低落", RecordSavePolicy.deriveMoodTag(null, 0f))
        assertEquals("低落", RecordSavePolicy.deriveMoodTag(null, 19.9f))
        assertEquals("忧郁", RecordSavePolicy.deriveMoodTag(null, 20f))
        assertEquals("忧郁", RecordSavePolicy.deriveMoodTag(null, 39.9f))
        assertEquals("平静", RecordSavePolicy.deriveMoodTag(null, 40f))
        assertEquals("平静", RecordSavePolicy.deriveMoodTag(null, 59.9f))
        assertEquals("舒畅", RecordSavePolicy.deriveMoodTag(null, 60f))
        assertEquals("舒畅", RecordSavePolicy.deriveMoodTag(null, 79.9f))
        assertEquals("愉悦", RecordSavePolicy.deriveMoodTag(null, 80f))
        assertEquals("愉悦", RecordSavePolicy.deriveMoodTag(null, 100f))
    }

    @Test
    fun blankSelectedMoodFallsBackToScore() {
        assertEquals("平静", RecordSavePolicy.deriveMoodTag("   ", 50f))
        assertEquals("愉悦", RecordSavePolicy.deriveMoodTag(null, 99f))
    }
}
