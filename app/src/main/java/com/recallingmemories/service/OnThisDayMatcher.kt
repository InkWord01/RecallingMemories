package com.recallingmemories.service

import com.recallingmemories.domain.model.Memory
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OnThisDayMatcher @Inject constructor() {
    fun match(
        memories: List<Memory>,
        targetDate: Long = System.currentTimeMillis()
    ): List<Memory> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = targetDate
        val targetMonth = cal.get(Calendar.MONTH)
        val targetDay = cal.get(Calendar.DAY_OF_MONTH)
        val targetStart = cal.apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 非闰年 2-28 额外匹配 2-29 的记忆（闰年 2-29 无对应日）。
        val matchFeb29 = targetMonth == Calendar.FEBRUARY && targetDay == 28 &&
            !isLeapYear(cal.get(Calendar.YEAR))

        return memories.filter { memory ->
            val memCal = Calendar.getInstance().apply { time = memory.createdAt }
            val sameDay = memCal.get(Calendar.MONTH) == targetMonth &&
                memCal.get(Calendar.DAY_OF_MONTH) == targetDay
            val isFeb29 = memCal.get(Calendar.MONTH) == Calendar.FEBRUARY &&
                memCal.get(Calendar.DAY_OF_MONTH) == 29
            (sameDay || (matchFeb29 && isFeb29)) && memory.createdAt.time < targetStart
        }.sortedByDescending { it.createdAt }
    }

    private fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
}
