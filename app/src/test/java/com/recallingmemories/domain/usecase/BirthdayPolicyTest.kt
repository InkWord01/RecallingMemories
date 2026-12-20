package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BirthdayPolicyTest {

    @Test
    fun status_todayTomorrowAndRolloverToNextYear() {
        val today = LocalDate.of(2026, 1, 1)
        val todayStatus = BirthdayPolicy.status("1995-01-01", today)!!
        assertEquals(0, todayStatus.daysUntil)
        assertEquals(31, todayStatus.nextAge)
        assertEquals("今天生日 · 将满 31 岁", todayStatus.descriptionWithAge)

        val tomorrow = BirthdayPolicy.status("1995-01-02", today)!!
        assertEquals(1, tomorrow.daysUntil)
        assertEquals("还有 1 天", tomorrow.description)

        val past = BirthdayPolicy.status("1990-12-31", today)!!
        assertEquals(LocalDate.of(2026, 12, 31), past.nextBirthday)
        assertEquals(364, past.daysUntil)
    }

    @Test
    fun status_rejectsBlankAndMalformedBirthdays() {
        val today = LocalDate.of(2026, 12, 20)
        assertNull(BirthdayPolicy.status(null, today))
        assertNull(BirthdayPolicy.status("", today))
        assertNull(BirthdayPolicy.status("2000/02/29", today))
        assertNull(BirthdayPolicy.status("not-a-date", today))
    }

    @Test
    fun leapDay_fallsBackToFeb28InNonLeapYear() {
        val before = BirthdayPolicy.status("2000-02-29", LocalDate.of(2026, 2, 1))!!
        assertEquals(LocalDate.of(2026, 2, 28), before.nextBirthday)
        assertEquals(27, before.daysUntil)
        assertEquals(26, before.nextAge)

        val after = BirthdayPolicy.status("2000-02-29", LocalDate.of(2027, 3, 1))!!
        assertEquals(LocalDate.of(2028, 2, 29), after.nextBirthday)
        assertEquals(28, after.nextAge)
    }

    @Test
    fun upcoming_filtersWindowSortsAndSkipsInvalidOrMissing() {
        val today = LocalDate.of(2026, 12, 20)
        val people = listOf(
            BirthdayPerson("1", "阿明", "1990-01-19"), // 30 天后（边界内）
            BirthdayPerson("2", "小周", null),
            BirthdayPerson("3", "坏日期", "1990-13-40"),
            BirthdayPerson("4", "小美", "1992-12-20"), // 今天
            BirthdayPerson("5", "阿强", "1988-12-21"), // 明天
            BirthdayPerson("6", "阿远", "1991-01-20") // 31 天后（窗外）
        )
        val upcoming = BirthdayPolicy.upcoming(people, today, withinDays = 30)
        assertEquals(listOf("小美", "阿强", "阿明"), upcoming.map { it.name })
        assertEquals(listOf(0, 1, 30), upcoming.map { it.status.daysUntil })
        assertEquals("小美", BirthdayPolicy.nextReminder(people, today)?.name)
    }

    @Test
    fun todayCelebrants_onlyIncludesTodayAndBuildsNotificationBody() {
        val today = LocalDate.of(2026, 12, 20)
        val people = listOf(
            BirthdayPerson("1", "小美", "1992-12-20"),
            BirthdayPerson("2", "阿强", "1988-12-21"),
            BirthdayPerson("3", "阿明", null),
            BirthdayPerson("4", "小美", "1990-12-20") // 同名只提示一次
        )
        val celebrants = BirthdayPolicy.todayCelebrants(people, today)
        assertEquals(listOf("小美", "小美"), celebrants.map { it.name })
        assertEquals("今天是" + "小美的生日，记得送上祝福", BirthdayPolicy.notificationBody(celebrants))
        assertNull(BirthdayPolicy.notificationBody(emptyList()))

        val two = BirthdayPolicy.todayCelebrants(
            listOf(
                BirthdayPerson("5", "小周", "1990-12-20"),
                BirthdayPerson("6", "阿强", "1988-12-20")
            ),
            today
        )
        assertEquals("今天是小周和阿强的生日，记得送上祝福", BirthdayPolicy.notificationBody(two))

        val three = BirthdayPolicy.todayCelebrants(
            listOf(
                BirthdayPerson("7", "甲", "1990-12-20"),
                BirthdayPerson("8", "乙", "1990-12-20"),
                BirthdayPerson("9", "丙", "1990-12-20")
            ),
            today
        )
        assertEquals(
            "今天是${three.map { it.name }.take(2).joinToString("、")}等 3 位朋友的生日，记得送上祝福",
            BirthdayPolicy.notificationBody(three)
        )
    }

    @Test
    fun nextReminder_returnsNullWhenNoValidBirthday() {
        val today = LocalDate.of(2026, 12, 20)
        assertNull(BirthdayPolicy.nextReminder(emptyList(), today))
        assertNull(
            BirthdayPolicy.nextReminder(
                listOf(BirthdayPerson("1", "甲", null), BirthdayPerson("2", "乙", "bad")),
                today
            )
        )
        assertTrue(BirthdayPolicy.upcoming(emptyList(), today).isEmpty())
    }
}