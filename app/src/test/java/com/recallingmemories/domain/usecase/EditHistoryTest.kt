package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {

    @Test
    fun undoAndRedo_restoreStatesInOrder() {
        val history = EditHistory<String>()
        history.reset("initial")
        history.commit("a", now = 1_000)
        history.commit("b", now = 2_000)
        assertEquals("a", history.undo())
        assertEquals("initial", history.undo())
        assertNull(history.undo())
        assertEquals("initial", history.current())
        assertEquals("a", history.redo())
        assertEquals("b", history.redo())
        assertNull(history.redo())
    }

    @Test
    fun newCommit_afterUndo_clearsRedoStack() {
        val history = EditHistory<String>()
        history.reset("start")
        history.commit("a", now = 1_000)
        assertEquals("start", history.undo())
        assertTrue(history.canRedo)
        history.commit("b", now = 2_000)
        assertFalse(history.canRedo)
        assertEquals(0, history.redoDepth)
    }

    @Test
    fun sameCoalesceKeyWithinWindow_mergesTypingIntoOneStep() {
        val history = EditHistory<String>(coalesceWindowMs = 800)
        history.reset("")
        history.commit("你", coalesceKey = "text", now = 1_000)
        history.commit("你好", coalesceKey = "text", now = 1_500)
        history.commit("你好呀", coalesceKey = "text", now = 2_100)
        assertEquals(1, history.undoDepth)
        assertEquals("", history.undo())
        // 超过时间窗口或切换字段时不合并
        history.commit("你", coalesceKey = "text", now = 5_000)
        history.commit("你好", coalesceKey = "text", now = 6_000)
        history.commit("你好！", coalesceKey = "other", now = 6_100)
        assertEquals(3, history.undoDepth)
    }

    @Test
    fun maxSteps_boundsUndoDepth() {
        val history = EditHistory<Int>(maxSteps = 3)
        history.reset(0)
        repeat(5) { i -> history.commit(i + 1, now = 1_000L + i) }
        assertEquals(3, history.undoDepth)
        assertEquals(4, history.undo())
        assertEquals(3, history.undo())
        assertEquals(2, history.undo())
        assertNull(history.undo())
    }

    @Test
    fun reset_clearsStacksAndSetsCurrent() {
        val history = EditHistory<String>()
        history.reset("x")
        history.commit("y", now = 1_000)
        history.reset("fresh")
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
        assertEquals("fresh", history.current())
    }
}