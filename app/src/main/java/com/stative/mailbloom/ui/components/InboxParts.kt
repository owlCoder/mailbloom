package com.stative.mailbloom.ui.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

/** The mailbox's name, small, over the list once the large one has scrolled away. */
@Composable
fun CollapsedTitle(title: String, visible: Boolean, modifier: Modifier = Modifier) {
    val ground = MailTheme.colors.bg
    AnimatedVisibility(visible, modifier, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                // The rows fade out under it instead of running into the status bar.
                .background(Brush.verticalGradient(0f to ground, .72f to ground.copy(alpha = .97f), 1f to ground.copy(alpha = 0f))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title,
                style = MailType.screenTitle,
                color = MailTheme.colors.tx,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
    }
}

/** The mailbox's name in large type, scrolling away with the list. */
@Composable
fun LargeHeading(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    /** Makes the subtitle a switcher, marked with a chevron. */
    onSubtitleClick: (() -> Unit)? = null,
) {
    val colors = MailTheme.colors
    Column(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp)) {
        Text(
            title,
            style = appStyle(34f, FontWeight.Bold, 1.15f),
            color = colors.tx,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            if (onSubtitleClick == null) Modifier
            else Modifier.clickable(role = Role.Button, onClick = onSubtitleClick).padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val color = if (onSubtitleClick == null) colors.mu else colors.pri
            Text(
                subtitle,
                style = MailType.bodySmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (onSubtitleClick != null) Icon(MailIcons.Down, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        }
    }
}

/** Settings, search and compose, floating over the list. */
@Composable
fun InboxToolbar(
    backdrop: Backdrop,
    searchLabel: String,
    composeLabel: String,
    settingsLabel: String,
    onSearch: () -> Unit,
    onCompose: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MailTheme.colors
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassButton(MailIcons.Gear, settingsLabel, onSettings, backdrop = backdrop, size = 52.dp)
        Row(
            Modifier
                .weight(1f)
                .height(52.dp)
                .glass(CircleShape, backdrop)
                .clickable(role = Role.Button, onClick = onSearch)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(MailIcons.Search, contentDescription = null, tint = colors.mu, modifier = Modifier.size(20.dp))
            Text(searchLabel, style = MailType.body, color = colors.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        GlassButton(MailIcons.Compose, composeLabel, onCompose, backdrop = backdrop, size = 52.dp)
    }
}

/** A large, quiet symbol above a message. */
@Composable
fun Blob(icon: ImageVector, size: Int = 96, modifier: Modifier = Modifier, tint: Color = MailTheme.colors.mu) {
    Icon(icon, contentDescription = null, tint = tint.copy(alpha = .8f), modifier = modifier.size((size * .6f).dp))
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = MailTheme.colors
    Column(
        modifier.fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Blob(icon)
        Text(title, style = appStyle(22f, FontWeight.Bold), color = colors.tx, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Text(subtitle, style = MailType.bodySmall, color = colors.mu, textAlign = TextAlign.Center)
        }
        action?.invoke()
    }
}
