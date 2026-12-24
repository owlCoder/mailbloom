package com.stative.mailbloom.ui.components

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/** Label above a group. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MailType.groupLabel,
        color = MailTheme.colors.mu,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
    )
}

/** Rows of one group, drawn as one card. */
@Composable
fun ListGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), content = content)
}

private val TileBlue = Color(0xFF007AFF)
private val TileGreen = Color(0xFF34C759)
private val TileRed = Color(0xFFFF3B30)
private val TileOrange = Color(0xFFFF9500)
private val TileIndigo = Color(0xFF5856D6)
private val TileTeal = Color(0xFF30B0C7)
private val TileGray = Color(0xFF8E8E93)

/** Each kind of row keeps its color, as in the iPhone's Settings. */
private fun tileColor(icon: ImageVector) = when (icon) {
    MailIcons.Mail, MailIcons.Inbox, MailIcons.Globe -> TileBlue
    MailIcons.Plus, MailIcons.Shield, MailIcons.Sync -> TileGreen
    MailIcons.Bell -> TileRed
    MailIcons.Tag, MailIcons.Pen, MailIcons.Draft, MailIcons.Lock -> TileOrange
    MailIcons.Palette, MailIcons.Archive -> TileIndigo
    MailIcons.Send, MailIcons.Folder -> TileBlue
    MailIcons.Clock -> TileOrange
    MailIcons.Image, MailIcons.Camera -> TileTeal
    else -> TileGray
}

/** The small colored square in front of a list row. */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, color: Color = tileColor(icon)) {
    Box(
        modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

/** Chevron that marks a row as leading somewhere. */
@Composable
fun NextChevron() {
    Icon(MailIcons.Next, contentDescription = null, tint = MailTheme.colors.mu.copy(alpha = .6f), modifier = Modifier.size(15.dp))
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    position: GroupPosition = GroupPosition.ONLY,
    onClick: (() -> Unit)? = null,
    /** The current setting, shown at the end of the row. */
    value: String? = null,
    titleColor: Color = MailTheme.colors.tx,
    /** Where the hairline starts when [leading] is not the size of an icon tile. */
    separatorInset: Dp? = null,
    trailing: @Composable RowScope.() -> Unit = { if (onClick != null) NextChevron() },
) {
    RowSurface(
        modifier = modifier,
        position = position,
        hasTile = leading != null || icon != null,
        inset = separatorInset,
        interaction = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick),
    ) {
        if (leading != null) leading() else if (icon != null) IconTile(icon)
        RowText(title, subtitle, titleColor)
        if (value != null) {
            Text(
                value,
                style = MailType.rowTitle,
                color = MailTheme.colors.mu,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 190.dp),
            )
        }
        trailing()
    }
}

/** A row that is itself the switch. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    position: GroupPosition = GroupPosition.ONLY,
    enabled: Boolean = true,
) {
    RowSurface(
        modifier = modifier,
        position = position,
        hasTile = icon != null,
        interaction = Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        if (icon != null) IconTile(icon)
        RowText(title, subtitle)
        MailSwitch(checked, onCheckedChange = null)
    }
}

/** A single choice in a list; the chosen one carries a check mark. */
@Composable
fun ChoiceRow(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    position: GroupPosition = GroupPosition.ONLY,
) {
    RowSurface(
        modifier = modifier,
        position = position,
        hasTile = icon != null,
        interaction = Modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        if (icon != null) IconTile(icon)
        RowText(title, subtitle)
        if (selected) {
            Icon(MailIcons.CheckBold, contentDescription = null, tint = MailTheme.colors.pri, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun RowSurface(
    modifier: Modifier,
    position: GroupPosition,
    hasTile: Boolean,
    interaction: Modifier,
    inset: Dp? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(position.shape())
            .background(MailTheme.colors.card)
            .groupSeparator(position, MailTheme.colors.line, inset = inset ?: if (hasTile) 58.dp else 16.dp)
            .then(interaction)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun RowScope.RowText(title: String, subtitle: String?, titleColor: Color = MailTheme.colors.tx) {
    Column(Modifier.weight(1f)) {
        Text(title, style = MailType.rowTitle, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrEmpty()) {
            Text(subtitle, style = MailType.helper, color = MailTheme.colors.mu)
        }
    }
}

/** Explains the group above it. */
@Composable
fun GroupFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MailType.helper,
        color = MailTheme.colors.mu,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
    )
}

/** A rounded card. */
@Composable
fun MailCard(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MailTheme.colors.card)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Inline notice with an optional action. */
@Composable
fun Banner(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    tone: Color = MailTheme.colors.hot,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(tone)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MailTheme.colors.tx, modifier = Modifier.size(20.dp))
        Text(text, style = MailType.chip.copy(fontWeight = FontWeight.Normal), color = MailTheme.colors.tx, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}
