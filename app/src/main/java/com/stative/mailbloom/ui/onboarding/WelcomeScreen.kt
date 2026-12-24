package com.stative.mailbloom.ui.onboarding

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailbloomLogo
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.appStyle

@Composable
fun WelcomeScreen(onAddAccount: () -> Unit, onManual: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    MailScreen(
        bottom = {
            MailButton(strings.welcomeAddAccount, onAddAccount, Modifier.fillMaxWidth(), icon = MailIcons.Plus)
            MailButton(strings.welcomeManual, onManual, Modifier.fillMaxWidth(), kind = ButtonKind.TEXT, icon = MailIcons.Server)
        },
        spacing = 20.dp,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(96.dp))
        MailbloomLogo(112.dp)
        Text(
            strings.welcomeHeadline,
            style = appStyle(34f, FontWeight.Bold, 1.12f),
            color = colors.tx,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() },
        )
        Text(
            strings.welcomeText,
            style = appStyle(16f),
            color = colors.mu,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}
