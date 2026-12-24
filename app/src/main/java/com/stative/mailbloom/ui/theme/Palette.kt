package com.stative.mailbloom.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/** Color roles of the design. */
@Immutable
data class MailColors(
    val dark: Boolean,
    /** Behind grouped cards. */
    val bg: Color,
    /** Behind full-width lists and pages of text. */
    val plain: Color,
    val card: Color,
    /** Highlight: selected rows and notices. */
    val hot: Color,
    val pri: Color,
    val onPri: Color,
    val tx: Color,
    val mu: Color,
    /** Fields and idle chips. */
    val tint: Color,
    val av: Color,
    val line: Color,
    val err: Color,
)

/** The system colors of an iPhone: its grays, and blue for whatever can be tapped. */
fun mailColors(dark: Boolean): MailColors {
    val pri = if (dark) Color(0xFF0091FF) else Color(0xFF0088FF)
    val card = if (dark) Color(0xFF1C1C1E) else Color.White
    return MailColors(
        dark = dark,
        bg = if (dark) Color.Black else Color(0xFFF2F2F7),
        plain = if (dark) Color.Black else Color.White,
        card = card,
        hot = pri.copy(alpha = if (dark) .24f else .12f).compositeOver(card),
        pri = pri,
        onPri = Color.White,
        tx = if (dark) Color.White else Color.Black,
        mu = if (dark) Color(0xFF98989F) else Color(0xFF85858B),
        tint = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9EE),
        av = if (dark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
        line = if (dark) Color(0xFF38383A) else Color(0xFFDCDCE0),
        err = if (dark) Color(0xFFFF453A) else Color(0xFFFF3B30),
    )
}
