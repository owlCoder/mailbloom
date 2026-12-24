package com.stative.mailbloom.ui.settings

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.ChoiceRow
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.AppLanguage
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.i18n.LocalStrings

/** The language list, shared by settings and the first-run picker. */
@Composable
fun LanguageList(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    ListGroup {
        AppLanguage.entries.forEachIndexed { index, language ->
            ChoiceRow(
                title = language.nativeName,
                selected = language == selected,
                onSelect = { onSelect(language) },
                position = groupPosition(index, AppLanguage.entries.size),
            )
        }
    }
}

@Composable
fun LanguageScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    MailScreen(header = { AppBar(LocalStrings.current.settingsLanguage, onBack = onBack) }) {
        LanguageList(LocalAppLanguage.current, viewModel::setLanguage)
    }
}
