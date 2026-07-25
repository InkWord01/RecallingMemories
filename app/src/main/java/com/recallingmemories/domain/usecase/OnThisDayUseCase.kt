package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import java.util.Calendar
import javax.inject.Inject

class OnThisDayUseCase @Inject constructor() {
    operator fun invoke(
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

        // 闰年 2-29 的记忆在非闰年没有对应日，按惯例在 2-28 也提醒；
        // 当今天是 2-28 且今年非闰年时，额外匹配 2-29 的记忆。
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
