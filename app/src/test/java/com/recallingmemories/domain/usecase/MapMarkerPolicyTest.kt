package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapMarkerPolicyTest {

    @Test
    fun badgeText_formatsCounts() {
        assertEquals("·", MapMarkerPolicy.badgeText(0))
        assertEquals("·", MapMarkerPolicy.badgeText(-1))
        assertEquals("1", MapMarkerPolicy.badgeText(1))
        assertEquals("12", MapMarkerPolicy.badgeText(12))
        assertEquals("99", MapMarkerPolicy.badgeText(99))
        assertEquals("99+", MapMarkerPolicy.badgeText(100))
    }

    @Test
    fun camera_usesSinglePointFocusOnlyForSingleton() {
        assertFalse(MapMarkerPolicy.shouldFitBounds(0))
        assertFalse(MapMarkerPolicy.shouldFitBounds(1))
        assertTrue(MapMarkerPolicy.shouldFitBounds(2))
        assertTrue(MapMarkerPolicy.SINGLE_POINT_ZOOM >= 15f)
    }

    @Test
    fun markerTitle_prefersLocationThenMemorySnippet() {
        assertEquals("玄武湖", MapMarkerPolicy.markerTitle("  玄武湖 ", "今天天气很好"))
        assertEquals("今天天气 很好", MapMarkerPolicy.markerTitle(null, "  今天天气\n很好 "))
        assertEquals("这里", MapMarkerPolicy.markerTitle("   ", "  "))
    }

    @Test
    fun markerSubtitle_combinesCountAndSnippet() {
        assertEquals("今天很开心", MapMarkerPolicy.markerSubtitle("今天很开心", 1))
        assertEquals("3条打卡 · 今天 很开心", MapMarkerPolicy.markerSubtitle("今天\n很开心", 3))
        assertEquals("2条打卡", MapMarkerPolicy.markerSubtitle("   ", 2))
        assertEquals("查看这条记忆", MapMarkerPolicy.markerSubtitle("", 1))
    }

    @Test
    fun markerAvatarChar_handlesEmptyAndSurrogatePairs() {
        assertEquals("玄", MapMarkerPolicy.markerAvatarChar("玄武湖"))
        assertEquals("忆", MapMarkerPolicy.markerAvatarChar("  "))
        assertEquals("😀", MapMarkerPolicy.markerAvatarChar("😀开心"))
    }
}