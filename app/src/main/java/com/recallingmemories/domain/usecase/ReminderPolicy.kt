package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.NotificationPermissionStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 提醒相关纯计算：下次触发时间、当日已记录跳过、连续未记录补记、通知权限状态。
 * 不依赖 Android 框架，便于单元测试与重启后行为核对。
 */
object ReminderPolicy {
    /** 连续未记录达到该天数后触发一次补记提醒。 */
    const val CATCH_UP_DAYS = 3

    /** 计算距离下一次 [hour]:[minute] 的毫秒数（已过则顺延到次日）。 */
    fun millisUntilNext(
        nowMillis: Long,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var target = now.toLocalDate().atTime(safeHour, safeMinute).atZone(zone)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli() - nowMillis
    }

    /** 指定日期（按给定时区）是否有记忆创建。 */
    fun hasRecordedOnDate(
        createdAtMillis: List<Long>,
        date: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): Boolean = createdAtMillis.any { millis ->
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate() == date
    }

    /** 开启「已记录则跳过」且当天已有记录时跳过每日提醒。 */
    fun shouldSkipDailyReminder(
        hasRecordedToday: Boolean,
        skipWhenRecorded: Boolean
    ): Boolean = skipWhenRecorded && hasRecordedToday

    /**
     * 是否发送补记提醒：昨天及之前连续 3 天没有记录，且当天尚未发过。
     * 从未记录过时以首次使用日期起算；当天已有记录则不提醒。
     */
    fun shouldSendCatchUp(
        lastRecordDate: LocalDate?,
        firstUseDate: LocalDate?,
        today: LocalDate,
        lastCatchUpDate: LocalDate?
    ): Boolean {
        if (lastCatchUpDate == today) return false
        if (lastRecordDate == today) return false
        if (lastRecordDate == null) {
            if (firstUseDate == null) return false
            return ChronoUnit.DAYS.between(firstUseDate, today) >= CATCH_UP_DAYS
        }
        // 例如上次记录为 4 天前，则昨天、前天、大前天这 3 天均未记录。
        return ChronoUnit.DAYS.between(lastRecordDate, today) > CATCH_UP_DAYS
    }

    /** 综合系统权限、通知总开关、是否申请过与是否可再次弹窗判断页面状态。 */
    fun evaluatePermission(
        sdkInt: Int,
        permissionGranted: Boolean,
        notificationsEnabled: Boolean,
        requestedBefore: Boolean,
        shouldShowRationale: Boolean
    ): NotificationPermissionStatus {
        if (!notificationsEnabled) return NotificationPermissionStatus.REQUIRES_SETTINGS
        if (sdkInt >= 33 && !permissionGranted) {
            return if (requestedBefore && !shouldShowRationale) {
                NotificationPermissionStatus.REQUIRES_SETTINGS
            } else {
                NotificationPermissionStatus.CAN_REQUEST
            }
        }
        return NotificationPermissionStatus.GRANTED
    }
}
