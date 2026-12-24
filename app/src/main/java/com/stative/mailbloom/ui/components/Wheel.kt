package com.stative.mailbloom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.appStyle
import kotlinx.coroutines.launch

private val RowHeight = 36.dp
private const val ROWS_AROUND = 2

/** What a wheel cannot scroll any further must not drag the sheet it sits in. */
private val KeepScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

/** Side by side wheels with one selection band across them, as on the iPhone. */
@Composable
fun WheelGroup(modifier: Modifier = Modifier, wheels: @Composable RowScope.() -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().height(RowHeight)
                .clip(RoundedCornerShape(10.dp)).background(MailTheme.colors.tint),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), content = wheels)
    }
}

/** One scrolling column of [count] values; whatever rests in the middle is chosen. */
@Composable
fun Wheel(count: Int, initial: Int, label: (Int) -> String, onSelected: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MailTheme.colors
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val scope = rememberCoroutineScope()
    val half = with(LocalDensity.current) { RowHeight.toPx() / 2 }
    val selected by remember(state, half) {
        derivedStateOf { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > half) 1 else 0 }
    }
    val report by rememberUpdatedState(onSelected)
    LaunchedEffect(selected) { report(selected) }

    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = RowHeight * ROWS_AROUND),
        modifier = modifier.height(RowHeight * (2 * ROWS_AROUND + 1)).nestedScroll(KeepScroll),
    ) {
        items(count) { index ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(RowHeight)
                    .semantics { this.selected = index == selected }
                    .clickable { scope.launch { state.animateScrollToItem(index) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(index), style = appStyle(20f), color = if (index == selected) colors.tx else colors.mu, maxLines = 1)
            }
        }
    }
}

/** Hours and minutes; [minute] counts from midnight. */
@Composable
fun RowScope.ClockWheels(minute: Int, onChange: (Int) -> Unit) {
    val hours = remember { intArrayOf(minute / 60) }
    val minutes = remember { intArrayOf(minute % 60) }
    Wheel(24, minute / 60, ::twoDigits, { hours[0] = it; onChange(it * 60 + minutes[0]) }, Modifier.weight(1f))
    Wheel(60, minute % 60, ::twoDigits, { minutes[0] = it; onChange(hours[0] * 60 + it) }, Modifier.weight(1f))
}

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')
