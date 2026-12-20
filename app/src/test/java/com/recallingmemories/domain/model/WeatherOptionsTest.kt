package com.recallingmemories.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherOptionsTest {

    @Test
    fun fromCode_matchesKnownCodesAndIgnoresCaseWhitespace() {
        assertEquals(WeatherOption.SUNNY, WeatherOptions.fromCode("sunny"))
        assertEquals(WeatherOption.THUNDER, WeatherOptions.fromCode("  THUNDER "))
        assertEquals("☀️ 晴", WeatherOptions.displayText("sunny"))
    }

    @Test
    fun fromCode_rejectsNullOrUnknownValues() {
        assertNull(WeatherOptions.fromCode(null))
        assertNull(WeatherOptions.fromCode(""))
        assertNull(WeatherOptions.fromCode("hail"))
        assertNull(WeatherOptions.displayText("legacy-emoji"))
    }

    @Test
    fun allCodesAreUniqueAndAscii() {
        val codes = WeatherOptions.all.map { it.code }
        assertEquals(codes.size, codes.distinct().size)
        assertTrue(codes.all { it.matches(Regex("^[a-z]+$")) })
        assertTrue(WeatherOptions.all.all { it.label.isNotBlank() && it.emoji.isNotBlank() })
    }
}