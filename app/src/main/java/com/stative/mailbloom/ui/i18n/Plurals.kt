package com.stative.mailbloom.ui.i18n

/** 1 nalog, 2-4 naloga, 5+ and 11-14 naloga: Serbian picks the form from the last digits. */
internal fun serbianPlural(count: Int, one: String, few: String, many: String): String {
    val mod10 = count % 10
    val mod100 = count % 100
    return when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}

internal fun plural(count: Int, one: String, other: String): String = if (count == 1) one else other

/** French treats zero like one. */
internal fun frenchPlural(count: Int, one: String, other: String): String = if (count <= 1) one else other
