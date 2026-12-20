package com.recallingmemories.domain.model

/** 记录与展示可选的天气类型；存储 code（ASCII）而不是 emoji，避免兼容与检索问题。 */
enum class WeatherOption(
    val code: String,
    val label: String,
    val emoji: String
) {
    SUNNY("sunny", "晴", "☀️"),
    CLOUDY("cloudy", "多云", "⛅"),
    OVERCAST("overcast", "阴", "☁️"),
    RAIN("rain", "雨", "🌧️"),
    SNOW("snow", "雪", "❄️"),
    WIND("wind", "风", "🌬️"),
    FOG("fog", "雾", "🌫️"),
    THUNDER("thunder", "雷阵雨", "⛈️");

    val displayText: String get() = "$emoji $label"
}

object WeatherOptions {
    val all: List<WeatherOption> = WeatherOption.entries

    /** 兼容空白/大小写差异；未知值返回 null，不把历史脏数据当成有效天气展示。 */
    fun fromCode(code: String?): WeatherOption? {
        val normalized = code?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return all.firstOrNull { it.code == normalized }
    }

    fun displayText(code: String?): String? = fromCode(code)?.displayText
}