package com.stative.mailbloom.ui.onboarding

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailbloomLogo
import com.stative.mailbloom.ui.i18n.AppLanguage
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.settings.LanguageList
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/** First screen of first run, so everything after it is already in the chosen language. */
@Composable
fun LanguagePickerScreen(selected: AppLanguage, onSelect: (AppLanguage) -> Unit, onNext: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    MailScreen(
        bottom = { MailButton(strings.commonNext, onNext, Modifier.fillMaxWidth(), icon = MailIcons.Next) },
    ) {
        MailbloomLogo(64.dp, Modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp))
        Text(
            strings.languagePickerTitle,
            style = MailType.largeTitle,
            color = colors.tx,
            modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() },
        )
        Text(
            strings.languagePickerSubtitle,
            style = MailType.bodySmall,
            color = colors.mu,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        )
        LanguageList(selected, onSelect)
    }
}
