package com.recallingmemories.domain.model

import java.util.Calendar
import java.util.Date

data class SpacetimeAnchor(
    val timestamp: Date = Date(),
    val locationName: String? = null,
    val coordinate: Pair<Double, Double>? = null,
    val weatherIcon: String? = null,
    val moodTag: String? = null
) {
    val timeDescription: String
        get() {
            val hour = Calendar.getInstance().apply { time = timestamp }.get(Calendar.HOUR_OF_DAY)
            return when (hour) {
                in 0 until 5 -> "深夜"
                in 5 until 8 -> "清晨"
                in 8 until 11 -> "上午"
                in 11 until 14 -> "正午"
                in 14 until 17 -> "午后"
                in 17 until 19 -> "黄昏"
                in 19 until 22 -> "夜晚"
                else -> "深夜"
            }
        }
}
