package com.stative.mailbloom.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.IconTile
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.account.openWebPage
import com.stative.mailbloom.ui.components.MailCard
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

private const val PRIVACY_URL = "https://stative.nl/mailbloom/privacy/"

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    val context = LocalContext.current
    val points = listOf(
        Point(MailIcons.Lock, Color(0xFF34C759), strings.privacyDirectTitle, strings.privacyDirectText),
        Point(MailIcons.Shield, Color(0xFFFF9500), strings.privacyPasswordsTitle, strings.privacyPasswordsText),
        Point(MailIcons.Inbox, Color(0xFF007AFF), strings.privacyMessagesTitle, strings.privacyMessagesText),
        Point(MailIcons.Search, Color(0xFF5856D6), strings.privacyLookupTitle, strings.privacyLookupText),
        Point(MailIcons.Eye, Color(0xFF8E8E93), strings.privacyTrackingTitle, strings.privacyTrackingText),
    )
    MailScreen(header = { AppBar("", onBack = onBack) }, spacing = 22.dp) {
        MailCard(spacing = 8.dp, padding = 22.dp) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier.size(60.dp).clip(RoundedCornerShape(15.dp)).background(colors.pri),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(MailIcons.Shield, contentDescription = null, tint = colors.onPri, modifier = Modifier.size(34.dp))
                }
                Text(
                    strings.settingsPrivacy,
                    style = appStyle(22f, FontWeight.Bold),
                    color = colors.tx,
                    modifier = Modifier.semantics { heading() },
                )
                Text(strings.privacyIntro, style = MailType.bodySmall, color = colors.mu, textAlign = TextAlign.Center)
            }
        }

        MailCard(spacing = 0.dp, padding = 0.dp) {
            points.forEachIndexed { index, point ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = colors.line)
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(point.icon, color = point.color)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(point.title, style = MailType.rowTitle, color = colors.tx)
                        Text(point.text, style = MailType.bodySmall, color = colors.mu)
                    }
                }
            }
        }

        ListGroup {
            ListRow(strings.privacyPolicy, value = "stative.nl", onClick = { context.openWebPage(PRIVACY_URL) })
        }
    }
}

private class Point(
    val icon: ImageVector,
    val color: Color,
    val title: String,
    val text: String,
)
