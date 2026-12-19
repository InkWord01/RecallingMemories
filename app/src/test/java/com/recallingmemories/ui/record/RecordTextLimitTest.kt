package com.recallingmemories.ui.record

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordTextLimitTest {

    @Test
    fun limitsByCodePointsWithoutSplittingEmojiSurrogatePairs() {
        val input = "a".repeat(499) + "😊" + "tail"
        val limited = RecordViewModel.limitText(input)
        assertEquals(500, limited.codePointCount(0, limited.length))
        assertEquals("a".repeat(499) + "😊", limited)
    }

    @Test
    fun keepsShortTextUnchanged() {
        val text = "今天很开心 😊"
        assertEquals(text, RecordViewModel.limitText(text))
    }
}