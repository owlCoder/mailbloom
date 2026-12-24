package com.stative.mailbloom.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme

private const val SPOKES = 8
private const val TURN_MILLIS = 800

/**
 * The iPhone's activity indicator: eight spokes, the bright one moving round in steps.
 * With [spinning] false it stands still and shows only the [revealed] share of them,
 * which is how a pull to refresh builds it up.
 */
@Composable
fun Spinner(
    modifier: Modifier = Modifier,
    diameter: Dp = 22.dp,
    color: Color = MailTheme.colors.mu,
    spinning: Boolean = true,
    revealed: () -> Float = { 1f },
) {
    val turn = if (spinning) {
        rememberInfiniteTransition(label = "spinner").animateFloat(
            initialValue = 0f,
            targetValue = SPOKES.toFloat(),
            animationSpec = infiniteRepeatable(tween(TURN_MILLIS, easing = LinearEasing)),
            label = "spoke",
        )
    } else {
        null
    }
    // Both values are read while drawing, so turning never recomposes anything.
    Canvas(modifier.size(diameter).then(if (spinning) Modifier.progressSemantics() else Modifier)) {
        val head = turn?.value?.toInt() ?: 0
        val shown = if (spinning) SPOKES else (revealed() * SPOKES).toInt().coerceIn(0, SPOKES)
        val inner = size.minDimension * .27f
        val outer = size.minDimension * .46f
        for (spoke in 0 until shown) {
            val strength = if (spinning) 1f - (head - spoke).mod(SPOKES) * .11f else .6f
            rotate(spoke * 360f / SPOKES) {
                drawLine(
                    color.copy(alpha = color.alpha * strength),
                    Offset(center.x, center.y - inner),
                    Offset(center.x, center.y - outer),
                    strokeWidth = size.minDimension * .11f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
