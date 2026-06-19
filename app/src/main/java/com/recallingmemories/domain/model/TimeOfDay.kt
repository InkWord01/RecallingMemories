package com.recallingmemories.domain.model

import androidx.compose.ui.graphics.Color
import java.util.Calendar

enum class TimeOfDay {
    LATE_NIGHT,
    EARLY_MORNING,
    MORNING,
    NOON,
    AFTERNOON,
    DUSK,
    EVENING;

    companion object {
        fun now(): TimeOfDay {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return when (hour) {
                in 0 until 5 -> LATE_NIGHT
                in 5 until 8 -> EARLY_MORNING
                in 8 until 11 -> MORNING
                in 11 until 14 -> NOON
                in 14 until 17 -> AFTERNOON
                in 17 until 19 -> DUSK
                in 19 until 22 -> EVENING
                else -> LATE_NIGHT
            }
        }
    }

    val chineseName: String
        get() = when (this) {
            LATE_NIGHT -> "深夜"
            EARLY_MORNING -> "清晨"
            MORNING -> "上午"
            NOON -> "正午"
            AFTERNOON -> "午后"
            DUSK -> "黄昏"
            EVENING -> "夜晚"
        }

    val greeting: String
        get() = "${chineseName}的此刻"

    val tint: Color
        get() = when (this) {
            LATE_NIGHT -> Color(0xFF8C8CF2)
            EARLY_MORNING -> Color(0xFFFFCC99)
            MORNING -> Color(0xFFFFE68C)
            NOON -> Color(0xFFFFD98C)
            AFTERNOON -> Color(0xFFFFC780)
            DUSK -> Color(0xFFFF8C8C)
            EVENING -> Color(0xFFA699F2)
        }
}
