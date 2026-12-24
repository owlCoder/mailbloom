package com.stative.mailbloom.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Where one segment sits inside the track, in pixels. */
private data class Span(val x: Float, val width: Float)

/**
 * The iOS segmented control: one track with a thumb that slides to the chosen segment.
 * Segments share the width when they all fit; otherwise the track scrolls.
 */
@Composable
fun <T> SegmentedTabs(
    items: List<Chip<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MailTheme.colors
    val thumb = if (colors.dark) Color.White.copy(alpha = .18f) else Color.White
    val shade = Color.Black.copy(alpha = if (colors.dark) 0f else .08f)
    val scroll = rememberScrollState()
    var spans by remember { mutableStateOf(emptyList<Span>()) }
    val index = items.indexOfFirst { it.value == selected }
    val target = spans.getOrNull(index)
    val x = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.tint)
            .padding(3.dp),
    ) {
        val viewport = constraints.maxWidth

        LaunchedEffect(target) {
            if (target == null) return@LaunchedEffect
            if (width.value == 0f) {
                x.snapTo(target.x)
                width.snapTo(target.width)
                return@LaunchedEffect
            }
            coroutineScope {
                val slide = spring<Float>(dampingRatio = .82f, stiffness = 420f)
                launch { x.animateTo(target.x, slide) }
                launch { width.animateTo(target.width, slide) }
                launch { scroll.animateScrollTo((target.x + target.width / 2 - viewport / 2).roundToInt()) }
            }
        }

        Layout(
            content = {
                items.forEach { item ->
                    val active = item.value == selected
                    Box(
                        Modifier
                            .height(34.dp)
                            .selectable(
                                selected = active,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(item.value) },
                            )
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            item.label,
                            style = MailType.chip.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                            color = if (active) colors.tx else colors.mu,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            },
            modifier = Modifier
                .horizontalScroll(scroll)
                // Read while drawing, so the slide never recomposes anything.
                .drawBehind {
                    if (width.value <= 0f) return@drawBehind
                    val radius = CornerRadius(size.height / 2)
                    val at = Offset(x.value, 0f)
                    val area = Size(width.value, size.height)
                    drawRoundRect(shade, at + Offset(0f, 1.5.dp.toPx()), area, radius)
                    drawRoundRect(thumb, at, area, radius)
                },
        ) { measurables, _ ->
            val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
            val count = natural.size.coerceAtLeast(1)
            val total = natural.sum()
            val widths = when {
                natural.all { it <= viewport / count } -> List(natural.size) { viewport / count }
                total <= viewport -> natural.map { it + (viewport - total) / count }
                else -> natural
            }
            val placed = measurables.mapIndexed { i, it -> it.measure(Constraints.fixedWidth(widths[i])) }
            val height = placed.maxOfOrNull { it.height } ?: 0
            var left = 0
            val measured = placed.map { item -> Span(left.toFloat(), item.width.toFloat()).also { left += item.width } }
            if (measured != spans) spans = measured
            layout(left.coerceAtLeast(viewport), height) {
                var at = 0
                placed.forEach {
                    it.placeRelative(at, 0)
                    at += it.width
                }
            }
        }
    }
}
