package com.stative.mailbloom.ui.components

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class MailSectionsTest {
    private val today = LocalDate.of(2026, 12, 24)
    private fun daysAgo(days: Long) = mailSection(today.minusDays(days), today)

    @Test
    fun `recent mail is grouped by age`() {
        assertEquals(MailSection.Today, daysAgo(0))
        assertEquals(MailSection.Yesterday, daysAgo(1))
        assertEquals(MailSection.PreviousWeek, daysAgo(2))
        assertEquals(MailSection.PreviousWeek, daysAgo(7))
        assertEquals(MailSection.PreviousMonth, daysAgo(8))
        assertEquals(MailSection.PreviousMonth, daysAgo(30))
    }

    @Test
    fun `older mail is grouped by month`() {
        assertEquals(MailSection.Month(YearMonth.of(2026, 11)), daysAgo(31))
        assertEquals(MailSection.Month(YearMonth.of(2025, 12)), daysAgo(365))
    }

    @Test
    fun `a date ahead of the phone counts as today`() {
        assertEquals(MailSection.Today, daysAgo(-1))
    }
}
