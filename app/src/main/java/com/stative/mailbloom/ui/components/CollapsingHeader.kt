package com.stative.mailbloom.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val CompactHeight = 44.dp

/** How far a large title has been scrolled away. Feed it the list's scrolling through [connection]. */
@Stable
class HeaderState(initial: Float = 0f) {
    var offset by mutableFloatStateOf(initial)
        private set
    internal var range by mutableIntStateOf(0)

    internal val fraction: Float get() = if (range == 0) 0f else (-offset / range).coerceIn(0f, 1f)

    val connection = object : NestedScrollConnection {
        // Going up, the title gives way before the list moves.
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (available.y < 0) take(available.y) else Offset.Zero

        // Going down, it comes back once the list is at its top.
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0) take(available.y) else Offset.Zero
    }

    private fun take(delta: Float): Offset {
        val old = offset
        // Before the first layout the range is unknown, so nothing is taken.
        offset = (old + delta).coerceIn(-range.toFloat(), 0f)
        return Offset(0f, offset - old)
    }

    suspend fun expand() {
        if (offset != 0f) animate(offset, 0f) { value, _ -> offset = value }
    }
}

@Composable
fun rememberHeaderState(): HeaderState =
    rememberSaveable(saver = Saver({ it.offset }, { HeaderState(it) })) { HeaderState() }

/** [large] scrolls away under the top edge while [compact] fades in, centered, in its place. */
@Composable
fun CollapsingHeader(
    state: HeaderState,
    large: @Composable () -> Unit,
    compact: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            Box { large() }
            Box { compact() }
        },
        modifier = modifier.clipToBounds(),
    ) { (largeBox, compactBox), constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val big = largeBox.measure(loose)
        val bar = CompactHeight.roundToPx()
        val small = compactBox.measure(Constraints(maxWidth = (constraints.maxWidth - 64.dp.roundToPx()).coerceAtLeast(0)))
        state.range = (big.height - bar).coerceAtLeast(0)
        val y = state.offset.roundToInt().coerceAtLeast(-state.range)
        layout(constraints.maxWidth, big.height + y) {
            big.placeRelativeWithLayer(0, y) { alpha = (1f - state.fraction * 1.6f).coerceIn(0f, 1f) }
            // Only once it can be seen, so it never swallows a tap meant for the large title.
            if (state.fraction > .6f) {
                small.placeRelativeWithLayer((constraints.maxWidth - small.width) / 2, (bar - small.height) / 2) {
                    alpha = ((state.fraction - .6f) / .4f).coerceIn(0f, 1f)
                }
            }
        }
    }
}
