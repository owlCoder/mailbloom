package com.stative.mailbloom.ui.settings

import com.stative.mailbloom.ui.theme.mailColors
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.components.SelectionCircle
import com.stative.mailbloom.ui.components.MailCard
import com.stative.mailbloom.ui.components.GroupFooter
import androidx.compose.runtime.remember
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.core.model.AppIcon
import com.stative.mailbloom.core.model.ThemeMode
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.AppIconImage
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.SwitchRow
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.appStyle

private const val ICON_COLUMNS = 5

@Composable
fun AppearanceScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val strings = LocalStrings.current
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val appIcon by viewModel.appIcon.collectAsStateWithLifecycle()

    val dark = MailTheme.colors.dark

    MailScreen(header = { AppBar(strings.settingsAppearance, onBack = onBack) }, spacing = 22.dp) {
        MailCard(spacing = 0.dp, padding = 0.dp) {
            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp).selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ModePreview(strings.themeLight, dark = false, selected = !dark) { viewModel.setThemeMode(ThemeMode.LIGHT) }
                ModePreview(strings.themeDark, dark = true, selected = dark) { viewModel.setThemeMode(ThemeMode.DARK) }
            }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MailTheme.colors.line)
            SwitchRow(
                strings.themeAuto,
                checked = appearance.mode == ThemeMode.SYSTEM,
                onCheckedChange = { automatic ->
                    viewModel.setThemeMode(
                        when {
                            automatic -> ThemeMode.SYSTEM
                            dark -> ThemeMode.DARK
                            else -> ThemeMode.LIGHT
                        },
                    )
                },
            )
        }

        Column {
            GroupLabel(strings.appIconLabel)
            MailCard(padding = 10.dp) { AppIconGrid(appIcon, viewModel::setAppIcon) }
            GroupFooter(strings.appIconHint)
        }
    }
}

/** A tiny picture of the app in one of the two modes, with the choice under it. */
@Composable
private fun ModePreview(label: String, dark: Boolean, selected: Boolean, onSelect: () -> Unit) {
    val shown = remember(dark) { mailColors(dark) }
    Column(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            Modifier
                .size(width = 76.dp, height = 140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(shown.bg)
                .border(1.dp, MailTheme.colors.line, RoundedCornerShape(16.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.padding(top = 8.dp).size(width = 34.dp, height = 7.dp).clip(CircleShape).background(shown.tx))
            repeat(3) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(shown.card).padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(width = 30.dp, height = 4.dp).clip(CircleShape).background(shown.pri))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(shown.line))
                }
            }
        }
        Text(label, style = MailType.body, color = MailTheme.colors.tx)
        SelectionCircle(selected)
    }
}

@Composable
private fun AppIconGrid(selected: AppIcon, onSelect: (AppIcon) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppIcon.entries.chunked(ICON_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { icon ->
                    AppIconTile(icon, icon == selected, Modifier.weight(1f)) { onSelect(icon) }
                }
                repeat(ICON_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AppIconTile(icon: AppIcon, selected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The ring has its own room, so picking an icon moves nothing.
        Box(
            Modifier
                .border(2.dp, if (selected) MailTheme.colors.pri else Color.Transparent, RoundedCornerShape(17.dp))
                .padding(4.dp),
        ) {
            AppIconImage(icon, 52.dp)
        }
        Text(
            icon.label,
            style = appStyle(11f, if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MailTheme.colors.tx else MailTheme.colors.mu,
            maxLines = 1,
        )
    }
}
