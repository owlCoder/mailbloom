package com.stative.mailbloom.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.toLocale
import com.stative.mailbloom.ui.model.MessageListItemUi
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.appStyle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SenderStyle = appStyle(17f, FontWeight.SemiBold)
private val SubjectStyle = appStyle(15f)
private val PreviewStyle = appStyle(15f)
private val TimeStyle = appStyle(15f)

/** Where a row's text starts, which is also where the hairline above it does. */
private val TextStart = 70.dp

/** Extra room the selection circle takes in front of the avatar. */
private val CheckWidth = 34.dp

private val CardRadius = 22.dp

/** Insets a row into the card of its date group, rounding the ends of the card. */
fun Modifier.mailCardRow(position: GroupPosition): Modifier =
    padding(horizontal = 16.dp).clip(position.shape(outer = CardRadius))

/** One message. Unread ones carry a dot after the sender; while [selecting], each gets a circle. */
@OptIn(ExperimentalFoundationApi::class)
/** Lines of message text a row shows under the subject: 0, 1 or 2. */
val LocalPreviewLines = staticCompositionLocalOf { 2 }

@Composable
fun MessageRow(
    message: MessageListItemUi,
    position: GroupPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selecting: Boolean = false,
    selected: Boolean = false,
    draftLabel: Boolean = false,
    /** Replaces the preview with what is going to happen to the message, in the accent color. */
    note: String? = null,
) {
    val colors = MailTheme.colors
    val strings = LocalStrings.current
    val locale = LocalAppLanguage.current.toLocale()
    val unread = !message.isRead
    val previewLines = LocalPreviewLines.current

    // In Sent and Drafts every row is from the user, so the recipient identifies it.
    val counterpart = if (message.isOutgoing) {
        message.toAddresses.substringBefore(',').trim()
    } else {
        message.fromName.ifBlank { message.fromAddress }
    }
    val sender = when {
        draftLabel -> strings.draftSender
        !message.isOutgoing -> counterpart
        counterpart.isBlank() -> strings.messageNoRecipient
        else -> "${strings.messageToPrefix}: $counterpart"
    }
    val time = remember(message.sentAt, locale) { MailDateFormat.rowTimestamp(message.sentAt, locale) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card)
            .background(if (selected) colors.hot else Color.Transparent)
            .groupSeparator(position, colors.line, inset = if (selecting) TextStart + CheckWidth else TextStart)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics {
                if (unread) stateDescription = strings.stateUnread
                if (selected) this.selected = true
            }
            .padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
    ) {
        if (selecting) {
            Box(Modifier.width(CheckWidth).height(44.dp), contentAlignment = Alignment.CenterStart) {
                SelectionCircle(selected)
            }
        }
        Avatar(counterpart, size = 44.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        sender,
                        style = SenderStyle,
                        color = colors.tx,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (message.threadSize > 1) {
                        Text(
                            message.threadSize.toString(),
                            style = TimeStyle,
                            color = colors.mu,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .background(colors.tint, CircleShape)
                                .padding(horizontal = 7.dp),
                        )
                    }
                    if (unread) Box(Modifier.padding(start = 7.dp).size(9.dp).clip(CircleShape).background(colors.pri))
                }
                if (message.hasAttachments) {
                    Icon(MailIcons.Clip, contentDescription = strings.stateHasAttachment, tint = colors.mu, modifier = Modifier.size(14.dp))
                }
                if (message.isStarred) {
                    Icon(MailIcons.StarFilled, contentDescription = strings.stateStarred, tint = colors.pri, modifier = Modifier.size(14.dp))
                }
                Text(time, style = TimeStyle, color = colors.mu)
                Icon(MailIcons.Next, contentDescription = null, tint = colors.mu.copy(alpha = .6f), modifier = Modifier.size(13.dp))
            }
            Text(
                message.subject.ifBlank { strings.detailNoSubject },
                style = SubjectStyle,
                color = colors.tx,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note != null) {
                Text(note, style = PreviewStyle, color = colors.pri, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else if (previewLines > 0 && message.snippet.isNotBlank()) {
                Text(
                    message.snippet,
                    style = PreviewStyle,
                    color = colors.mu,
                    maxLines = previewLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SelectionCircle(selected: Boolean) {
    val colors = MailTheme.colors
    Box(
        Modifier
            .size(23.dp)
            .clip(CircleShape)
            .background(if (selected) colors.pri else Color.Transparent)
            .border(1.5.dp, if (selected) colors.pri else colors.mu.copy(alpha = .5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(MailIcons.CheckBold, contentDescription = null, tint = colors.onPri, modifier = Modifier.size(14.dp))
    }
}

/** What swiping in one direction does, and how the revealed strip looks. */
data class SwipeAction(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val run: () -> Unit,
)

/**
 * Drag a row sideways to run an action. The row always springs back; whether it then
 * leaves the list is up to the data. A `null` action disables that direction.
 */
@Composable
fun SwipeRow(
    toRight: SwipeAction?,
    toLeft: SwipeAction?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MailTheme.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var width by remember { mutableIntStateOf(0) }
    var drag by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    val right by rememberUpdatedState(toRight)
    val left by rememberUpdatedState(toLeft)

    fun offsetNow() = if (settle.isRunning) settle.value else drag
    fun threshold() = width * .35f
    val direction by remember { derivedStateOf { if (offsetNow() > 0.5f) 1 else if (offsetNow() < -0.5f) -1 else 0 } }

    val draggable = rememberDraggableState { delta ->
        val min = if (left == null) 0f else -width.toFloat()
        val max = if (right == null) 0f else width.toFloat()
        val before = abs(drag) >= threshold()
        drag = (drag + delta).coerceIn(min, max)
        if (!before && abs(drag) >= threshold()) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Box(
        modifier
            .onSizeChanged { width = it.width }
            .semantics {
                customActions = listOfNotNull(toRight, toLeft).map { action ->
                    CustomAccessibilityAction(action.label) { action.run(); true }
                }
            }
            .draggable(
                state = draggable,
                orientation = Orientation.Horizontal,
                enabled = toRight != null || toLeft != null,
                onDragStopped = {
                    val released = drag
                    if (abs(released) >= threshold()) (if (released > 0) right else left)?.run?.invoke()
                    scope.launch {
                        settle.snapTo(released)
                        drag = 0f
                        settle.animateTo(0f)
                    }
                },
            ),
    ) {
        val action = when (direction) {
            1 -> toRight
            -1 -> toLeft
            else -> null
        }
        if (action != null) {
            Row(
                Modifier
                    .matchParentSize()
                    .background(action.color)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, if (direction == 1) Alignment.Start else Alignment.End),
            ) {
                Icon(action.icon, contentDescription = null, tint = colors.onPri)
                Text(action.label, style = appStyle(13f, FontWeight.Bold), color = colors.onPri)
            }
        }
        Box(Modifier.offset { IntOffset(offsetNow().roundToInt(), 0) }) { content() }
    }
}

/** Placeholder shown while the first page of mail loads. */
@Composable
fun SkeletonRow(index: Int, position: GroupPosition, modifier: Modifier = Modifier) {
    val colors = MailTheme.colors
    Row(
        modifier
            .mailCardRow(position)
            .fillMaxWidth()
            .background(colors.card)
            .groupSeparator(position, colors.line, inset = TextStart)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(colors.tint))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            fun bar(height: Int) = Modifier.height(height.dp).clip(RoundedCornerShape(6.dp))
            Box(bar(13).fillMaxWidth(.4f + index % 6 * .05f).background(colors.tint))
            Box(bar(11).fillMaxWidth(.9f - index % 6 * .06f).background(colors.tint))
            Box(bar(11).fillMaxWidth(.7f).background(colors.tint))
        }
    }
}
