package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.NotificationPermissionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderPolicyTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun millisUntilNextRollsToNextDayWhenTimeAlreadyPassed() {
        val before = LocalDateTime.of(2026, 12, 20, 20, 30).atZone(zone).toInstant().toEpochMilli()
        // 距离当天 21:00 还有 30 分钟
        assertEquals(30 * 60_000L, ReminderPolicy.millisUntilNext(before, 21, 0, zone))

        val after = LocalDateTime.of(2026, 12, 20, 21, 0).atZone(zone).toInstant().toEpochMilli()
        // 刚好到点也顺延到次日 21:00
        assertEquals(24 * 60 * 60_000L, ReminderPolicy.millisUntilNext(after, 21, 0, zone))

        val next = LocalDateTime.of(2026, 12, 20, 21, 30).atZone(zone).toInstant().toEpochMilli()
        // 21:30 -> 次日 08:15，共 10h45m
        assertEquals((10 * 60 + 45) * 60_000L, ReminderPolicy.millisUntilNext(next, 8, 15, zone))
    }

    @Test
    fun hasRecordedOnDateRespectsTimeZoneBoundary() {
        val date = LocalDate.of(2026, 12, 20)
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(ReminderPolicy.hasRecordedOnDate(listOf(start), date, zone))
        assertTrue(ReminderPolicy.hasRecordedOnDate(listOf(end - 1), date, zone))
        assertFalse(ReminderPolicy.hasRecordedOnDate(listOf(end), date, zone))
        assertFalse(ReminderPolicy.hasRecordedOnDate(emptyList(), date, zone))
    }

    @Test
    fun shouldSkipDailyReminderOnlyWhenBothEnabledAndRecorded() {
        assertTrue(ReminderPolicy.shouldSkipDailyReminder(hasRecordedToday = true, skipWhenRecorded = true))
        assertFalse(ReminderPolicy.shouldSkipDailyReminder(hasRecordedToday = true, skipWhenRecorded = false))
        assertFalse(ReminderPolicy.shouldSkipDailyReminder(hasRecordedToday = false, skipWhenRecorded = true))
    }

    @Test
    fun catchUpRequiresThreeFullMissingDaysAndOncePerDay() {
        val today = LocalDate.of(2026, 12, 20)
        // 上次记录 4 天前：昨天、前天、大前天连续 3 天没有记录
        assertTrue(
            ReminderPolicy.shouldSendCatchUp(
                lastRecordDate = today.minusDays(4),
                firstUseDate = today.minusDays(30),
                today = today,
                lastCatchUpDate = null
            )
        )
        // 上次记录 3 天前：只空了 2 天
        assertFalse(
            ReminderPolicy.shouldSendCatchUp(
                lastRecordDate = today.minusDays(3),
                firstUseDate = today.minusDays(30),
                today = today,
                lastCatchUpDate = null
            )
        )
        // 今天已记录不提醒
        assertFalse(
            ReminderPolicy.shouldSendCatchUp(
                lastRecordDate = today,
                firstUseDate = today.minusDays(30),
                today = today,
                lastCatchUpDate = null
            )
        )
        // 今天已经提醒过不重复
        assertFalse(
            ReminderPolicy.shouldSendCatchUp(
                lastRecordDate = today.minusDays(10),
                firstUseDate = today.minusDays(30),
                today = today,
                lastCatchUpDate = today
            )
        )
        // 从未记录：从首次使用起算满 3 天
        assertTrue(
            ReminderPolicy.shouldSendCatchUp(
                lastRecordDate = null,
                firstUseDate = today.minusDays(3),
                today = today,
                lastCatchUpDate = null
            )
        )
        assertFalse(
            ReminderPolicy.shouldSendCatchUp(
                lastRecordDate = null,
                firstUseDate = today.minusDays(2),
                today = today,
                lastCatchUpDate = null
            )
        )
    }

    @Test
    fun permissionStatusDistinguishesGrantedCanAskAndPermanentlyDenied() {
        assertEquals(
            NotificationPermissionStatus.GRANTED,
            ReminderPolicy.evaluatePermission(34, true, true, false, false)
        )
        assertEquals(
            NotificationPermissionStatus.REQUIRES_SETTINGS,
            ReminderPolicy.evaluatePermission(34, true, false, true, true)
        )
        assertEquals(
            NotificationPermissionStatus.CAN_REQUEST,
            ReminderPolicy.evaluatePermission(34, false, true, false, false)
        )
        assertEquals(
            NotificationPermissionStatus.CAN_REQUEST,
            ReminderPolicy.evaluatePermission(34, false, true, true, true)
        )
        assertEquals(
            NotificationPermissionStatus.REQUIRES_SETTINGS,
            ReminderPolicy.evaluatePermission(34, false, true, true, false)
        )
        // Android 13 以下无需运行时通知权限，只看系统总开关
        assertEquals(
            NotificationPermissionStatus.GRANTED,
            ReminderPolicy.evaluatePermission(32, false, true, false, false)
        )
    }
}
