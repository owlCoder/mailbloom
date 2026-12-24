package com.stative.mailbloom.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/**
 * 52x32 switch. Pass `onCheckedChange = null` when the surrounding row does the toggling,
 * so screen readers announce one control, not two.
 */
@Composable
fun MailSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val colors = MailTheme.colors
    val offset by animateDpAsState(if (checked) 22.dp else 2.dp, label = "thumb")
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(
                if (checked) colors.pri else colors.av,
            )
            .then(
                if (onCheckedChange == null) Modifier
                else Modifier
                    .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
                    .semantics { if (label != null) contentDescription = label },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset { IntOffset(offset.roundToPx(), 0) }
                .size(28.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** A capsule track with a raised thumb under the selected option. */
@Composable
fun Segmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MailTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.tint)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .then(if (selected) Modifier.shadow(3.dp, CircleShape) else Modifier)
                    .clip(CircleShape)
                    .background(
                        when {
                            !selected -> Color.Transparent
                            colors.dark -> Color(0xFF636366)
                            else -> colors.card
                        },
                    )
                    .selectable(selected, role = Role.RadioButton, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option,
                    style = MailType.chip,
                    color = colors.tx,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}

data class Chip<T>(val value: T, val label: String)

/** Horizontally scrolling filter capsules; the selected one takes the primary color. */
@Composable
fun <T> ChipRow(
    chips: List<Chip<T>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    /** Room at both ends that the chips scroll through. */
    edge: Dp = 0.dp,
) {
    val colors = MailTheme.colors
    Row(
        modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = edge),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        chips.forEach { chip ->
            val active = isSelected(chip.value)
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(if (active) colors.pri else colors.tint)
                    .selectable(active, role = Role.Tab, onClick = { onSelect(chip.value) })
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(chip.label, style = MailType.chip, color = if (active) colors.onPri else colors.tx, maxLines = 1)
            }
        }
    }
}

/** Three-part progress bar of the setup wizard. */
@Composable
fun StepBar(step: Int, modifier: Modifier = Modifier, total: Int = 3) {
    val colors = MailTheme.colors
    Row(modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (index < step) colors.pri else colors.line),
            )
        }
    }
}
