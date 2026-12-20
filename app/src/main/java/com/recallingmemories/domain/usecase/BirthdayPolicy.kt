package com.recallingmemories.domain.usecase

import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 人物生日提醒的纯日期计算（不依赖 Android / Room，可 JVM 单测）。 */
data class BirthdayStatus(
    val daysUntil: Int,
    /** 下一次生日时的周岁；出生年份异常（过于久远/未来）时为 null。 */
    val nextAge: Int?,
    val nextBirthday: LocalDate
) {
    val description: String
        get() = when (daysUntil) {
            0 -> "今天生日"
            else -> "还有 $daysUntil 天"
        }

    val descriptionWithAge: String
        get() = nextAge?.let { "$description · 将满 $it 岁" } ?: description
}

data class BirthdayPerson(
    val id: String,
    val name: String,
    val birthday: String?
)

data class BirthdayReminder(
    val personId: String,
    val name: String,
    val status: BirthdayStatus
)

object BirthdayPolicy {
    /**
     * 计算下一次生日：当年生日已过则取次年；2 月 29 日在平年按 2 月 28 日提醒。
     * 返回 null 表示未填写或格式不是合法的 yyyy-MM-dd。
     */
    fun status(birthday: String?, today: LocalDate): BirthdayStatus? {
        val date = parseBirthday(birthday) ?: return null
        val next = nextOccurrence(date, today)
        val days = ChronoUnit.DAYS.between(today, next).toInt()
        val age = (next.year - date.year).takeIf { it in 0..150 }
        return BirthdayStatus(daysUntil = days, nextAge = age, nextBirthday = next)
    }

    fun parseBirthday(birthday: String?): LocalDate? {
        val raw = birthday?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    private fun nextOccurrence(date: LocalDate, today: LocalDate): LocalDate {
        val thisYear = occurrenceInYear(date.monthValue, date.dayOfMonth, today.year)
        return if (thisYear.isBefore(today)) {
            occurrenceInYear(date.monthValue, date.dayOfMonth, today.year + 1)
        } else {
            thisYear
        }
    }

    private fun occurrenceInYear(month: Int, day: Int, year: Int): LocalDate {
        val safeDay = if (month == 2 && day == 29 && !Year.isLeap(year.toLong())) {
            28
        } else {
            day
        }
        val clampedDay = minOf(safeDay, YearMonth.of(year, month).lengthOfMonth())
        return LocalDate.of(year, month, clampedDay)
    }

    /** 未来 [withinDays] 天内（含今天与边界）的生日，按剩余天数升序、同天按姓名排序。 */
    fun upcoming(
        people: List<BirthdayPerson>,
        today: LocalDate,
        withinDays: Int = 30
    ): List<BirthdayReminder> {
        return people.mapNotNull { person ->
            status(person.birthday, today)?.let { st ->
                BirthdayReminder(person.id, person.name, st)
            }
        }
            .filter { it.status.daysUntil in 0..withinDays }
            .sortedWith(compareBy<BirthdayReminder> { it.status.daysUntil }.thenBy { it.name })
    }

    /** 所有今天过生日的人（同名去重前保留原始条目，通知文案内部再去重）。 */
    fun todayCelebrants(
        people: List<BirthdayPerson>,
        today: LocalDate
    ): List<BirthdayReminder> = upcoming(people, today, withinDays = 0)

    /** 生日当天通知文案；没有人过生日时返回 null，调用方据此跳过通知。 */
    fun notificationBody(celebrants: List<BirthdayReminder>): String? {
        val names = celebrants.map { it.name.trim().ifEmpty { "朋友" } }.distinct()
        if (names.isEmpty()) return null
        return when (names.size) {
            1 -> "今天是${names[0]}的生日，记得送上祝福"
            2 -> "今天是${names[0]}和${names[1]}的生日，记得送上祝福"
            else -> "今天是${names.take(2).joinToString("、")}等 ${names.size} 位朋友的生日，记得送上祝福"
        }
    }

    /** 所有人中距离下一次生日最近的一位；没有设置生日时返回 null。 */
    fun nextReminder(people: List<BirthdayPerson>, today: LocalDate): BirthdayReminder? {
        return people.mapNotNull { person ->
            status(person.birthday, today)?.let { st ->
                BirthdayReminder(person.id, person.name, st)
            }
        }.minWithOrNull(compareBy<BirthdayReminder> { it.status.daysUntil }.thenBy { it.name })
    }
}