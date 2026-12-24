package com.stative.mailbloom.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import com.stative.mailbloom.ui.components.FieldGroup
import com.stative.mailbloom.ui.components.MailCard
import com.stative.mailbloom.ui.components.MailField
import com.stative.mailbloom.ui.components.NumberKeyboard
import com.stative.mailbloom.ui.components.PlainKeyboard
import com.stative.mailbloom.ui.components.Segmented
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.appStyle
import androidx.compose.ui.text.font.FontWeight

/** Cleartext is not offered: a mail password must never cross the network unencrypted. */
private val securities = listOf(ConnectionSecurity.SSL_TLS to "SSL/TLS", ConnectionSecurity.STARTTLS to "STARTTLS")

fun ConnectionSecurity.label(): String = securities.firstOrNull { it.first == this }?.second ?: "—"

/** One server's card: host, port and encryption. */
@Composable
fun ServerFields(
    hostLabel: String,
    host: String,
    onHost: (String) -> Unit,
    port: String,
    onPort: (String) -> Unit,
    security: ConnectionSecurity,
    onSecurity: (ConnectionSecurity) -> Unit,
) {
    val strings = LocalStrings.current
    FieldGroup {
        MailField(hostLabel, host, onHost, keyboardOptions = PlainKeyboard)
        MailField(
            strings.fieldPort,
            port,
            { value -> onPort(value.filter { it.isDigit() }.take(5)) },
            keyboardOptions = NumberKeyboard,
        )
        Box(Modifier.padding(8.dp)) {
            Segmented(
                options = securities.map { it.second },
                selectedIndex = securities.indexOfFirst { it.first == security },
                onSelect = { onSecurity(securities[it].first) },
            )
        }
    }
}

/** Read-only "IMAP host · port · encryption" lines. */
@Composable
fun ServerSummary(lines: List<Pair<String, String>>) {
    MailCard(spacing = 6.dp) {
        lines.forEach { (name, value) ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = appStyle(12.5f, FontWeight.Bold), color = MailTheme.colors.mu, modifier = Modifier.width(44.dp))
                Text(value, style = appStyle(13.5f, FontWeight.SemiBold), color = MailTheme.colors.tx, modifier = Modifier.weight(1f))
            }
        }
    }
}
