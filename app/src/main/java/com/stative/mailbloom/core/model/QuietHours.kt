package com.stative.mailbloom.core.model

/** The hours in which new mail arrives without a sound, as minutes after midnight. */
data class QuietHours(
    val enabled: Boolean = false,
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 7 * 60,
) {
    /** Start is included, end is not; a range may run over midnight. */
    fun covers(minuteOfDay: Int): Boolean = enabled && when {
        startMinute <= endMinute -> minuteOfDay >= startMinute && minuteOfDay < endMinute
        else -> minuteOfDay >= startMinute || minuteOfDay < endMinute
    }
}
