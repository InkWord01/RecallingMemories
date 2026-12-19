package com.recallingmemories.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyPromptTest {

    @Test
    fun sameDateAlwaysReturnsSamePrompt() {
        val date = LocalDate.of(2026, 12, 19)

        val first = DailyPromptProvider.promptForDate(date)
        val second = DailyPromptProvider.promptForDate(date)

        assertEquals(first, second)
        assertTrue(first.question.isNotBlank())
    }

    @Test
    fun consecutiveDaysRotateToNextPrompt() {
        val date = LocalDate.of(2026, 12, 19)

        val today = DailyPromptProvider.promptForDate(date)
        val tomorrow = DailyPromptProvider.promptForDate(date.plusDays(1))

        assertNotEquals(today.question, tomorrow.question)
    }

    @Test
    fun promptCycleRepeatsAfterPoolSize() {
        val date = LocalDate.of(2026, 1, 1)
        val cycle = DailyPromptProvider.prompts.size

        assertEquals(
            DailyPromptProvider.promptForDate(date),
            DailyPromptProvider.promptForDate(date.plusDays(cycle.toLong()))
        )
    }

    @Test
    fun promptPoolHasEnoughVarietyAndNoBlankQuestions() {
        assertTrue(DailyPromptProvider.prompts.size >= 20)
        assertTrue(DailyPromptProvider.prompts.all { it.question.isNotBlank() })
        assertEquals(
            DailyPromptProvider.prompts.size,
            DailyPromptProvider.prompts.map { it.question }.distinct().size
        )
    }

    @Test
    fun presetTemplatesCoverExpectedThemes() {
        val ids = DailyPromptProvider.templates.map { it.id }

        assertEquals(setOf("gratitude", "daily_review", "travel", "together"), ids.toSet())
        assertEquals(4, DailyPromptProvider.templates.size)
        DailyPromptProvider.templates.forEach { template ->
            assertTrue(template.title.isNotBlank())
            assertTrue(template.body.isNotBlank())
            val offset = DailyPromptProvider.cursorOffset(template)
            assertTrue(offset in 0..template.body.length)
        }
    }

    @Test
    fun reminderTemplateExistsAndCursorLandsAtFirstPromptLine() {
        val template = DailyPromptProvider.templateById(DailyPromptProvider.TEMPLATE_DAILY_REVIEW)
        assertNotNull(template)
        val review = template!!
        val offset = DailyPromptProvider.cursorOffset(review)
        assertEquals("今天做得不错的一件事：\n", review.body.substring(0, offset))
    }
}