package com.recallingmemories.domain.usecase

/**
 * 把 Open-Meteo 的 WMO weather code 映射成应用内 [com.recallingmemories.domain.model.WeatherOptions] 的 code。
 * 参考 WMO 天气现象编码：晴/多云/阴/雾/毛毛雨与雨/雪/雷暴。
 */
object WeatherCodeMapper {

    private val clearLikeCodes = setOf("sunny", "cloudy", "overcast")

    /**
     * @param weatherCode Open-Meteo `current.weather_code`
     * @param windSpeedKmh 当前风速（km/h）；无降水且风速 ≥ 39 km/h（6 级风）时归为「风」
     * @return 应用内天气 code，未知编码返回 null
     */
    fun fromOpenMeteo(weatherCode: Int?, windSpeedKmh: Double? = null): String? {
        val code = weatherCode ?: return null
        val base = when (code) {
            0, 1 -> "sunny"
            2 -> "cloudy"
            3 -> "overcast"
            45, 48 -> "fog"
            51, 53, 55, 56, 57,
            61, 63, 65, 66, 67,
            80, 81, 82 -> "rain"
            71, 73, 75, 77,
            85, 86 -> "snow"
            95, 96, 99 -> "thunder"
            else -> return null
        }
        if (base in clearLikeCodes && windSpeedKmh != null && windSpeedKmh.isFinite() && windSpeedKmh >= 39.0) {
            return "wind"
        }
        return base
    }
}