package com.stative.mailbloom.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

enum class ButtonKind { PRIMARY, TONAL, GHOST, DANGER, TEXT }

private val ButtonShape = CircleShape

/**
 * 50dp capsule button that sinks slightly while pressed. A [loading] button shows
 * a spinner in place of its icon and ignores taps.
 */
@Composable
fun MailButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = MailTheme.colors
    // A main action that can't be taken yet turns gray rather than see-through.
    val dormant = kind == ButtonKind.PRIMARY && !enabled
    val content = when (kind) {
        ButtonKind.PRIMARY -> if (dormant) colors.mu else colors.onPri
        ButtonKind.TONAL, ButtonKind.TEXT -> colors.pri
        ButtonKind.GHOST -> colors.tx
        ButtonKind.DANGER -> colors.err
    }
    val fill = when (kind) {
        ButtonKind.PRIMARY -> if (dormant) colors.line else colors.pri
        ButtonKind.TONAL, ButtonKind.GHOST, ButtonKind.DANGER -> colors.tint
        ButtonKind.TEXT -> Color.Transparent
    }
    val active = enabled && !loading
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .975f else 1f, label = "press")

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled || dormant) 1f else .45f
            }
            .heightIn(min = 50.dp)
            .clip(ButtonShape)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = active,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        // A "continue" arrow points onward, so it follows the label.
        val trailing = icon == MailIcons.Next
        if (loading) {
            Spinner(diameter = 18.dp, color = content)
        } else if (icon != null && !trailing) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        }
        Text(text, style = MailType.button, color = content, textAlign = TextAlign.Center)
        if (!loading && trailing) {
            Icon(MailIcons.Next, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        }
    }
}

/** Icon-only button with a spoken [label]. */
@Composable
fun IconAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Color.Transparent,
    tint: Color = MailTheme.colors.tx,
    size: Dp = 44.dp,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else .4f)
            .clip(shape)
            .background(background)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** Small capsule on a card-colored ground, used inside banners and list headers. */
@Composable
fun SmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(MailTheme.colors.card)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MailType.button,
            color = MailTheme.colors.pri,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
    }
}

/** A round button on a glass pane. */
@Composable
fun GlassButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    size: Dp = 44.dp,
) {
    IconAction(icon, label, onClick, modifier.glass(CircleShape, backdrop), size = size)
}
