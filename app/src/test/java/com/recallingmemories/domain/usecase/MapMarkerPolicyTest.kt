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
}