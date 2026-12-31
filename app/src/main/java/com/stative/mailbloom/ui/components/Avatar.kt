package com.stative.mailbloom.ui.components

import kotlin.math.sin
import kotlin.math.pow
import kotlin.math.cos
import kotlin.math.PI
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.appStyle

private val AvatarHues = floatArrayOf(275f, 182f, 310f, 35f, 240f, 150f, 5f, 68f)

private val InitialStyle = appStyle(17f, FontWeight.SemiBold)

/** The first letter of [name] on a color that stays the same for that name. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val fill = remember(name) {
        val (from, to) = avatarColors(name)
        Brush.linearGradient(listOf(from, to))
    }
    Box(modifier.size(size).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        Text(initialOf(name), style = InitialStyle, color = Color.White)
    }
}

/** The two ends of the gradient behind [name]'s initial. */
internal fun avatarColors(name: String): Pair<Color, Color> {
    val hue = AvatarHues[name.lowercase().hashCode().mod(AvatarHues.size)]
    return oklch(.66f, .13f, hue) to oklch(.50f, .15f, hue)
}

fun initialOf(name: String): String =
    name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"

/** OKLCH to sRGB: equal lightness keeps the white initial readable on every hue. */
private fun oklch(lightness: Float, chroma: Float, hue: Float): Color {
    val radians = hue * PI / 180.0
    val a = chroma * cos(radians)
    val b = chroma * sin(radians)
    val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
    val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
    val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
    fun encode(linear: Double): Float {
        val value = if (linear <= 0.0031308) 12.92 * linear else 1.055 * linear.pow(1 / 2.4) - 0.055
        return value.toFloat().coerceIn(0f, 1f)
    }
    return Color(
        red = encode(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
        green = encode(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
        blue = encode(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s),
    )
}
