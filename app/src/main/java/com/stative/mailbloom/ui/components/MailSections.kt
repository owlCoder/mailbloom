package com.stative.mailbloom.ui.components

import com.stative.mailbloom.ui.i18n.Strings
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The date heading a message is listed under, grouped the way the iPhone groups by age. */
sealed interface MailSection {
    data object Today : MailSection
    data object Yesterday : MailSection
    data object PreviousWeek : MailSection
    data object PreviousMonth : MailSection
    data class Month(val month: YearMonth) : MailSection
}

fun mailSection(sent: LocalDate, today: LocalDate): MailSection {
    val age = ChronoUnit.DAYS.between(sent, today)
    return when {
        // A sender's clock running ahead still means "today".
        age <= 0 -> MailSection.Today
        age == 1L -> MailSection.Yesterday
        age <= 7 -> MailSection.PreviousWeek
        age <= 30 -> MailSection.PreviousMonth
        else -> MailSection.Month(YearMonth.from(sent))
    }
}

/** "Today", "Previous 7 days", "October", or "October 2025" outside this year. */
fun MailSection.title(strings: Strings, locale: Locale, today: LocalDate): String = when (this) {
    MailSection.Today -> strings.dateToday
    MailSection.Yesterday -> strings.dateYesterday
    MailSection.PreviousWeek -> strings.datePrevious7
    MailSection.PreviousMonth -> strings.datePrevious30
    is MailSection.Month -> {
        val pattern = if (month.year == today.year) "MMMM" else "MMMM yyyy"
        month.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }
    }
}
