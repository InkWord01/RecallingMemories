package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechTranscriptFormatterTest {

    @Test
    fun normalize_removesSpacesBetweenChineseWords() {
        assertEquals("今天天气很好", SpeechTranscriptFormatter.normalize("今天 天气 很 好"))
    }

    @Test
    fun normalize_keepsSpacesBetweenEnglishWords() {
        assertEquals("我用Android Studio写代码", SpeechTranscriptFormatter.normalize("我 用 Android   Studio 写 代码"))
    }

    @Test
    fun normalize_removesSpacesAroundChinesePunctuation() {
        assertEquals("你好，世界！", SpeechTranscriptFormatter.normalize("你好 ， 世界 ！"))
    }

    @Test
    fun normalize_blankReturnsEmpty() {
        assertEquals("", SpeechTranscriptFormatter.normalize(""))
        assertEquals("", SpeechTranscriptFormatter.normalize("   \u3000  "))
    }
}