@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.stative.mailbloom.ui.components

import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

private val Scrim = Color(0x8C080E0A)

/** Bottom sheet with wide corners and a grab handle. */
@Composable
fun MailSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = MailTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
        containerColor = colors.bg,
        contentColor = colors.tx,
        scrimColor = Scrim,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 12.dp)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.line),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** An alert: title, a line of explanation and stacked capsules. */
@Composable
fun MailDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    val colors = MailTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(34.dp))
                .background(colors.card)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 16.dp)
                .semantics { paneTitle = title },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MailType.subtitle, color = colors.tx, modifier = Modifier.padding(horizontal = 8.dp))
            Text(message, style = MailType.bodySmall, color = colors.mu, modifier = Modifier.padding(horizontal = 8.dp))
            Column(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = actions,
            )
        }
    }
}

/** The centered title of a sheet. */
@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MailType.subtitle,
        color = MailTheme.colors.tx,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().semantics { heading() },
    )
}

/**
 * A dark pill just above the toolbar that says what happened and offers one way back.
 * It is darker than anything behind it, in both modes, so it can't be missed.
 */
@Composable
fun NoticeBanner(
    icon: ImageVector,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ground = if (MailTheme.colors.dark) Color(0xFF3A3A3C) else Color(0xF21C1C1E)
    Row(
        modifier
            .fillMaxWidth()
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(ground)
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(
            message,
            style = appStyle(15f, FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Box(
            Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = .14f))
                .clickable(role = Role.Button, onClick = onAction)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(actionLabel, style = appStyle(15f, FontWeight.SemiBold), color = Color(0xFF52A8FF))
        }
    }
}
