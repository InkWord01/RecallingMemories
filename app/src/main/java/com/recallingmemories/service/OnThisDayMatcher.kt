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

        return memories.filter { memory ->
            val memCal = Calendar.getInstance().apply { time = memory.createdAt }
            memCal.get(Calendar.MONTH) == targetMonth &&
                memCal.get(Calendar.DAY_OF_MONTH) == targetDay &&
                memory.createdAt.time < targetStart
        }.sortedByDescending { it.createdAt }
    }
}
