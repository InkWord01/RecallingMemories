package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordTextEditPolicyTest {

    @Test
    fun singleCharacterInsertAndDelete_areContinuousTyping() {
        assertTrue(RecordTextEditPolicy.isContinuousTyping("", "你"))
        assertTrue(RecordTextEditPolicy.isContinuousTyping("你", "你好"))
        assertTrue(RecordTextEditPolicy.isContinuousTyping("你好", "你"))
    }

    @Test
    fun emojiInsertion_countsAsSingleCodePoint() {
        assertTrue(RecordTextEditPolicy.isContinuousTyping("今天", "今天😊"))
        assertTrue(RecordTextEditPolicy.isContinuousTyping("今天😊", "今天"))
    }

    @Test
    fun pasteAndReplace_areNotMergedWithTyping() {
        assertFalse(RecordTextEditPolicy.isContinuousTyping("", "粘贴的一段话"))
        assertFalse(RecordTextEditPolicy.isContinuousTyping("abc", "aXYZ"))
        assertFalse(RecordTextEditPolicy.isContinuousTyping("abc", "abc"))
    }

    @Test
    fun coalesceKey_marksOnlySingleCharacterEditsAsTyping() {
        assertEquals(
            RecordTextEditPolicy.TYPING_COALESCE_KEY,
            RecordTextEditPolicy.coalesceKey("abc", "abcd")
        )
        assertNull(RecordTextEditPolicy.coalesceKey("abc", "abc"))
        assertNull(RecordTextEditPolicy.coalesceKey("abc", "aXYZ"))
    }

    @Test
    fun history_keepsTypingBurstAsOneUndoStepAndRestoresSnapshot() {
        val history = EditHistory<RecordTextSnapshot>(
            maxSteps = RecordTextEditPolicy.MAX_UNDO_STEPS,
            coalesceWindowMs = 800L
        )
        history.reset(RecordTextSnapshot("", 0, 0))

        var text = ""
        listOf("你" to 1_000L, "你好" to 1_400L, "你好呀" to 2_000L).forEach { (next, now) ->
            val key = RecordTextEditPolicy.coalesceKey(text, next)
            history.commit(RecordTextSnapshot(next, next.length, next.length), key, now)
            text = next
        }

        assertEquals(1, history.undoDepth)
        val undone = history.undo()
        assertEquals(RecordTextSnapshot("", 0, 0), undone)
        assertEquals(RecordTextSnapshot("你好呀", 3, 3), history.redo())
    }

    @Test
    fun history_isolatedInsertBreaksTypingBurstAndClearsRedo() {
        val history = EditHistory<RecordTextSnapshot>(
            maxSteps = RecordTextEditPolicy.MAX_UNDO_STEPS,
            coalesceWindowMs = 800L
        )
        history.reset(RecordTextSnapshot("", 0, 0))
        history.commit(RecordTextSnapshot("你", 1, 1), RecordTextEditPolicy.TYPING_COALESCE_KEY, 1_000L)
        history.commit(RecordTextSnapshot("你好", 2, 2), RecordTextEditPolicy.TYPING_COALESCE_KEY, 1_200L)
        history.commit(RecordTextSnapshot("你好@林夏 ", 6, 6), coalesceKey = null, now = 1_300L)

        assertEquals(2, history.undoDepth)
        assertEquals(RecordTextSnapshot("你好", 2, 2), history.undo())
        assertEquals(RecordTextSnapshot("", 0, 0), history.undo())
        assertNull(history.undo())
        assertTrue(history.canRedo)

        history.commit(RecordTextSnapshot("新内容", 3, 3), coalesceKey = null, now = 2_000L)
        assertFalse(history.canRedo)
        assertEquals(1, history.undoDepth)
    }
}