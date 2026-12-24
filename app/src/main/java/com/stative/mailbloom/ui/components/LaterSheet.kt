package com.stative.mailbloom.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.stative.mailbloom.core.model.LaterChoice
import com.stative.mailbloom.core.model.laterTime
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.Strings
import com.stative.mailbloom.ui.i18n.toLocale
import com.stative.mailbloom.ui.theme.MailTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "today at 20:00", "tomorrow at 08:00", "28 Dec at 08:00". */
fun laterLabel(atMillis: Long, strings: Strings, locale: Locale): String {
    val at = Instant.ofEpochMilli(atMillis).atZone(ZoneId.systemDefault())
    val time = at.format(DateTimeFormatter.ofPattern("HH:mm", locale))
    return when (at.toLocalDate()) {
        LocalDate.now() -> strings.todayAt(time)
        LocalDate.now().plusDays(1) -> strings.tomorrowAt(time)
        else -> "${MailDateFormat.shortDate(at.toLocalDate(), locale)}, $time"
    }
}

private fun choiceTitle(choice: LaterChoice, strings: Strings): String = when (choice) {
    LaterChoice.IN_AN_HOUR -> strings.laterInHour
    LaterChoice.IN_THREE_HOURS -> strings.laterInThreeHours
    LaterChoice.TONIGHT -> strings.laterTonight
    LaterChoice.TOMORROW -> strings.laterTomorrow
    LaterChoice.NEXT_MONDAY -> strings.laterMonday
}

/**
 * Picks a moment in the future: the ready-made [choices] or any date and time. [clearLabel]
 * adds a first row that takes the current choice back.
 */
@Composable
fun LaterSheet(
    title: String,
    choices: List<LaterChoice>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
    clearLabel: String? = null,
    onClear: () -> Unit = {},
) {
    val strings = LocalStrings.current
    val locale = LocalAppLanguage.current.toLocale()
    var custom by rememberSaveable { mutableStateOf(false) }

    MailSheet(onDismiss = onDismiss) {
        SheetTitle(title)
        if (custom) {
            CustomTime(onPick)
        } else {
            val now = remember { ZonedDateTime.now() }
            val times = choices.mapNotNull { choice -> laterTime(choice, now)?.let { choice to it.toInstant().toEpochMilli() } }
            if (clearLabel != null) {
                ListRow(clearLabel, titleColor = MailTheme.colors.pri, onClick = onClear, trailing = {})
            }
            ListGroup {
                times.forEachIndexed { index, (choice, at) ->
                    ListRow(
                        choiceTitle(choice, strings),
                        value = laterLabel(at, strings, locale),
                        position = groupPosition(index, times.size + 1),
                        onClick = { onPick(at) },
                        trailing = {},
                    )
                }
                ListRow(strings.laterCustom, position = GroupPosition.LAST, onClick = { custom = true })
            }
        }
        ExactAlarmNotice()
    }
}

/** Day, hour and minute on three wheels. */
@Composable
private fun CustomTime(onPick: (Long) -> Unit) {
    val strings = LocalStrings.current
    val locale = LocalAppLanguage.current.toLocale()
    val today = remember { LocalDate.now() }
    val days = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale)
    }
    // Tomorrow morning to begin with.
    var day by remember { mutableIntStateOf(1) }
    var minute by remember { mutableIntStateOf(8 * 60) }
    val picked = today.plusDays(day.toLong()).atTime(LocalTime.of(minute / 60, minute % 60))
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    WheelGroup {
        Wheel(
            count = DAYS_AHEAD,
            initial = 1,
            label = { if (it == 0) strings.dateToday else today.plusDays(it.toLong()).format(days) },
            onSelected = { day = it },
            modifier = Modifier.weight(2.2f),
        )
        ClockWheels(8 * 60) { minute = it }
    }
    MailButton(
        strings.laterConfirm,
        onClick = { onPick(picked) },
        modifier = Modifier.fillMaxWidth(),
        enabled = picked > System.currentTimeMillis(),
    )
}

private const val DAYS_AHEAD = 366
