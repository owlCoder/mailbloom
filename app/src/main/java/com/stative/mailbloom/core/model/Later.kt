package com.stative.mailbloom.core.model

import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** The ready-made times offered for "send later" and "remind me". */
enum class LaterChoice {
    IN_AN_HOUR,
    IN_THREE_HOURS,
    TONIGHT,
    TOMORROW,
    NEXT_MONDAY,
}

private const val MORNING = 8
private const val EVENING = 20

/** When [choice] is, seen from [now]; `null` if it makes no sense any more. */
fun laterTime(choice: LaterChoice, now: ZonedDateTime): ZonedDateTime? {
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    val today = now.truncatedTo(ChronoUnit.DAYS)
    return when (choice) {
        LaterChoice.IN_AN_HOUR -> minute.plusHours(1)
        LaterChoice.IN_THREE_HOURS -> minute.plusHours(3)
        // Not offered once the evening is less than an hour away.
        LaterChoice.TONIGHT -> today.withHour(EVENING).takeIf { it.isAfter(now.plusHours(1)) }
        LaterChoice.TOMORROW -> today.plusDays(1).withHour(MORNING)
        // On a Sunday that is tomorrow, which is listed already.
        LaterChoice.NEXT_MONDAY -> today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).withHour(MORNING)
            .takeIf { now.dayOfWeek != DayOfWeek.SUNDAY }
    }
}
