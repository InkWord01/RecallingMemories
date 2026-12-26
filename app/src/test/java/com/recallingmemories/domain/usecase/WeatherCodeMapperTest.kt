package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.WeatherOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherCodeMapperTest {

    @Test
    fun mapsClearCloudyOvercastAndFog() {
        assertEquals("sunny", WeatherCodeMapper.fromOpenMeteo(0, 5.9))
        assertEquals("sunny", WeatherCodeMapper.fromOpenMeteo(1))
        assertEquals("cloudy", WeatherCodeMapper.fromOpenMeteo(2))
        assertEquals("overcast", WeatherCodeMapper.fromOpenMeteo(3))
        assertEquals("fog", WeatherCodeMapper.fromOpenMeteo(45))
        assertEquals("fog", WeatherCodeMapper.fromOpenMeteo(48))
    }

    @Test
    fun mapsRainSnowAndThunderCodes() {
        listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82).forEach { code ->
            assertEquals("rain", WeatherCodeMapper.fromOpenMeteo(code))
        }
        listOf(71, 73, 75, 77, 85, 86).forEach { code ->
            assertEquals("snow", WeatherCodeMapper.fromOpenMeteo(code))
        }
        listOf(95, 96, 99).forEach { code ->
            assertEquals("thunder", WeatherCodeMapper.fromOpenMeteo(code))
        }
    }

    @Test
    fun strongWindOverridesOnlyDrySkyCodes() {
        assertEquals("wind", WeatherCodeMapper.fromOpenMeteo(0, 39.0))
        assertEquals("wind", WeatherCodeMapper.fromOpenMeteo(2, 55.0))
        assertEquals("sunny", WeatherCodeMapper.fromOpenMeteo(0, 38.9))
        assertEquals("rain", WeatherCodeMapper.fromOpenMeteo(61, 55.0))
    }

    @Test
    fun unknownOrMissingCodeReturnsNull() {
        assertNull(WeatherCodeMapper.fromOpenMeteo(null))
        assertNull(WeatherCodeMapper.fromOpenMeteo(42))
    }

    @Test
    fun everyMappedCodeIsSelectableInWeatherOptions() {
        val allMapped = listOf(0, 2, 3, 45, 61, 71, 95).mapNotNull { WeatherCodeMapper.fromOpenMeteo(it) } + "wind"
        allMapped.forEach { code ->
            assertTrue(code, WeatherOptions.fromCode(code) != null)
        }
    }
}