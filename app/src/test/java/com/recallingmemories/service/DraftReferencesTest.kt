package com.recallingmemories.service

import com.recallingmemories.data.model.AttachmentEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftReferencesTest {

    private fun attachment(path: String, id: String = path) = AttachmentEntity(
        id = id,
        kindRaw = "photo",
        path = path,
        createdAt = 1L
    )

    private fun draft(id: String, vararg paths: String, text: String = "草稿$id") =
        DraftService.DraftRecord(
            id = id,
            updatedAt = 1L,
            state = DraftService.DraftState(
                text = text,
                attachments = paths.map { attachment(it) }
            )
        )

    @Test
    fun returnsOnlyAttachmentsExclusiveToDeletedDraft() {
        val deleted = draft("a", "a1.jpg", "shared.jpg")
        val remaining = listOf(draft("b", "shared.jpg", "b1.jpg"))

        val paths = DraftReferences.exclusiveAttachmentPaths(deleted, remaining)

        assertEquals(listOf("a1.jpg"), paths)
    }

    @Test
    fun keepsAttachmentsReferencedByRemainingDraftOrSavedMemory() {
        val deleted = draft("a", "shared.jpg", "saved.jpg", "mine.jpg")
        val remaining = listOf(draft("b", "shared.jpg"))

        val paths = DraftReferences.exclusiveAttachmentPaths(
            deleted = deleted,
            remainingDrafts = remaining,
            savedAttachmentPaths = setOf("saved.jpg")
        )

        assertEquals(listOf("mine.jpg"), paths)
    }

    @Test
    fun deduplicatesDuplicateAttachmentPathsInDeletedDraft() {
        val deleted = DraftService.DraftRecord(
            id = "a",
            state = DraftService.DraftState(
                text = "重复引用",
                attachments = listOf(
                    attachment("same.jpg", id = "1"),
                    attachment("same.jpg", id = "2")
                )
            )
        )

        val paths = DraftReferences.exclusiveAttachmentPaths(deleted, emptyList())

        assertEquals(listOf("same.jpg"), paths)
    }

    @Test
    fun autoCapturedAnchorAloneIsNotMeaningfulDraftContent() {
        val autoAnchorOnly = DraftService.DraftState(
            anchorTimestamp = 1_700_000_000_000L,
            anchorLocationName = "南京"
        )
        val editedAnchor = autoAnchorOnly.copy(anchorEdited = true)

        assertTrue(autoAnchorOnly.isEmpty)
        assertFalse(editedAnchor.isEmpty)
    }

    @Test
    fun textOrMoodMakesDraftNonEmpty() {
        assertFalse(DraftService.DraftState(text = "今天很开心").isEmpty)
        assertFalse(DraftService.DraftState(mood = "平静").isEmpty)
        assertFalse(DraftService.DraftState(attachments = listOf(attachment("a.jpg"))).isEmpty)
        assertFalse(DraftService.DraftState(personIds = listOf("p1")).isEmpty)
        assertTrue(DraftService.DraftState().isEmpty)
    }
}