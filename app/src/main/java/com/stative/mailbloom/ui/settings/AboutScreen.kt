package com.stative.mailbloom.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.BuildConfig
import com.stative.mailbloom.ui.account.openWebPage
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailCard
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailbloomLogo
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle
import java.time.Year

private const val WEBSITE = "https://stative.nl"
private const val SUPPORT_EMAIL = "support@stative.nl"

@Composable
fun AboutScreen(onBack: () -> Unit, onPrivacy: () -> Unit, onLicenses: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    val context = LocalContext.current

    MailScreen(header = { AppBar(strings.settingsAbout, onBack = onBack) }, spacing = 18.dp) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MailbloomLogo(96.dp)
            Text("mailbloom", style = appStyle(30f, FontWeight.Bold), color = colors.tx)
            Text(strings.versionLabel(BuildConfig.VERSION_NAME), style = MailType.label, color = colors.mu)
        }
        MailCard(spacing = 6.dp) {
            Text("Stative Software Solution", style = appStyle(18f, FontWeight.Bold), color = colors.tx)
            Text(strings.aboutStatement, style = MailType.bodySmall, color = colors.mu)
        }
        ListGroup {
            ListRow(strings.website, value = "stative.nl", position = GroupPosition.FIRST, onClick = { context.openWebPage(WEBSITE) })
            ListRow(strings.support, value = SUPPORT_EMAIL, position = GroupPosition.LAST, onClick = { context.openWebPage("mailto:$SUPPORT_EMAIL") })
        }
        ListGroup {
            ListRow(strings.privacyPolicy, position = GroupPosition.FIRST, onClick = onPrivacy)
            ListRow(strings.openSourceLicenses, position = GroupPosition.LAST, onClick = onLicenses)
        }
        Text(
            strings.copyright(Year.now().value.toString()),
            style = appStyle(12f, FontWeight.SemiBold),
            color = colors.mu,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    }
}
