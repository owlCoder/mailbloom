package com.stative.mailbloom.ui.account

import com.stative.mailbloom.ui.components.groupSeparator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.discovery.AuthKind
import com.stative.mailbloom.discovery.DiscoverySource
import com.stative.mailbloom.discovery.DiscoveryStep
import com.stative.mailbloom.discovery.OvhRegion
import com.stative.mailbloom.discovery.ProviderId
import com.stative.mailbloom.discovery.ProviderSettings
import com.stative.mailbloom.discovery.StepState
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.Banner
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailCard
import com.stative.mailbloom.ui.components.MailField
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.NextChevron
import com.stative.mailbloom.ui.components.PlainKeyboard
import com.stative.mailbloom.ui.components.Segmented
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.components.shape
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.Strings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

@Composable
internal fun SearchingStep(viewModel: SetupViewModel, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val steps = listOf(
        DiscoveryStep.KNOWN_PROVIDERS to strings.stepKnown,
        DiscoveryStep.MX_RECORDS to strings.stepMx,
        DiscoveryStep.SERVER_PROBE to strings.stepProbe,
    )
    WizardScreen(
        progress = 1,
        title = strings.wizSearching,
        subtitle = viewModel.email.substringAfter('@'),
        onBack = onBack,
        actions = { MailButton(strings.commonCancel, onBack, Modifier.fillMaxWidth(), kind = ButtonKind.GHOST) },
    ) {
        ListGroup {
            steps.forEachIndexed { index, (step, title) ->
                val progress = viewModel.progress[step]
                ListRow(
                    title = title,
                    subtitle = when (progress?.state) {
                        null -> null
                        StepState.RUNNING -> progress.detail ?: strings.stepRunning
                        StepState.MISSED -> progress.detail ?: strings.stepMissed
                        StepState.DONE -> progress.detail ?: strings.stepDone
                    },
                    leading = { StepTile(progress?.state) },
                    position = groupPosition(index, steps.size),
                    trailing = {},
                )
            }
        }
    }
}

@Composable
private fun StepTile(state: StepState?) {
    val colors = MailTheme.colors
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(colors.hot), contentAlignment = Alignment.Center) {
        val icon = when (state) {
            StepState.DONE -> MailIcons.Check
            StepState.MISSED -> MailIcons.Close
            StepState.RUNNING, null -> MailIcons.Sync
        }
        val spin = if (state == StepState.RUNNING) {
            val transition = rememberInfiniteTransition(label = "spin")
            val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "angle")
            Modifier.rotate(angle)
        } else {
            Modifier
        }
        Icon(icon, contentDescription = null, tint = if (state == null) colors.mu else colors.tx, modifier = Modifier.size(20.dp).then(spin))
    }
}

private data class ProviderChoice(val brand: ProviderBrand, val name: String, val detail: String)

@Composable
internal fun ProvidersStep(viewModel: SetupViewModel, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    val choices = listOf(
        ProviderChoice(ProviderBrand.GMAIL, "Gmail", strings.providerAppPassword),
        ProviderChoice(ProviderBrand.OUTLOOK, "Outlook / Hotmail", strings.providerMicrosoft),
        ProviderChoice(ProviderBrand.INFOMANIAK, "Infomaniak", "mail.infomaniak.com"),
        ProviderChoice(ProviderBrand.OVH_ZIMBRA, "OVHcloud Zimbra", "imap.mail.ovh.net"),
        ProviderChoice(ProviderBrand.OVH_MXPLAN, "OVHcloud MX Plan", "imap.mail.ovh.net"),
        ProviderChoice(ProviderBrand.ZIMBRA, strings.providerOwnZimbra, "mail.…"),
        ProviderChoice(ProviderBrand.YAHOO, "Yahoo", strings.providerAppPassword),
        ProviderChoice(ProviderBrand.ICLOUD, "iCloud", strings.providerAppPassword),
        ProviderChoice(ProviderBrand.ZOHO, "Zoho", "imap.zoho.com"),
        ProviderChoice(ProviderBrand.FASTMAIL, "Fastmail", strings.providerAppPassword),
    )
    MailScreen(header = { AppBar(strings.chooseProviderTitle, onBack = onBack) }, spacing = 8.dp) {
        ListGroup {
            choices.forEachIndexed { index, choice ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(groupPosition(index, choices.size).shape())
                        .background(colors.card)
                        .groupSeparator(groupPosition(index, choices.size), colors.line, inset = 68.dp)
                        .clickable { viewModel.chooseProvider(choice.brand.id) }
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProviderBadge(choice.brand)
                    Column(Modifier.weight(1f)) {
                        Text(choice.name, style = MailType.rowTitle, color = colors.tx)
                        Text(choice.detail, style = MailType.helper, color = colors.mu)
                    }
                    NextChevron()
                }
            }
        }
        MailButton(
            strings.providerOther,
            { viewModel.chooseProvider(ProviderId.OTHER) },
            Modifier.fillMaxWidth(),
            kind = ButtonKind.TONAL,
            icon = MailIcons.Server,
        )
    }
}

private fun detectedHow(settings: ProviderSettings, strings: Strings): String = when (settings.source) {
    DiscoverySource.KNOWN_DOMAIN -> strings.foundKnown
    DiscoverySource.MX_RECORD -> strings.foundMx
    DiscoverySource.AUTOCONFIG -> strings.foundAutoconfig
    DiscoverySource.GUESS -> strings.foundGuess
    DiscoverySource.MANUAL -> strings.foundManual
}

@Composable
private fun DetectedCard(settings: ProviderSettings, detail: String) {
    val colors = MailTheme.colors
    MailCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProviderBadge(ProviderBrand.of(settings.provider))
            Column(Modifier.weight(1f)) {
                Text(settings.displayName, style = appStyle(16f, FontWeight.Bold), color = colors.tx)
                Text(detail, style = MailType.helper, color = colors.mu)
            }
            Icon(MailIcons.CheckBold, contentDescription = null, tint = colors.pri, modifier = Modifier.size(24.dp))
        }
    }
}

/** Shown when the first page was skipped, so the address is still unknown. */
@Composable
private fun LateEmailField(viewModel: SetupViewModel) {
    if (!viewModel.emailMissing) return
    val strings = LocalStrings.current
    MailField(
        label = strings.fieldEmailAddress,
        value = viewModel.email,
        onValueChange = viewModel::changeEmail,
        placeholder = strings.wizEmailPlaceholder,
        keyboardOptions = PlainKeyboard,
        autofill = ContentType.EmailAddress,
    )
}

@Composable
internal fun SignInStep(viewModel: SetupViewModel, onBack: () -> Unit) {
    val settings = viewModel.settings ?: return
    when {
        settings.auth == AuthKind.MICROSOFT_OAUTH -> MicrosoftSignIn(viewModel, settings, onBack)
        settings.auth == AuthKind.APP_PASSWORD && settings.provider != ProviderId.INFOMANIAK ->
            AppPasswordSignIn(viewModel, settings, onBack)
        else -> PasswordSignIn(viewModel, settings, onBack)
    }
}

@Composable
private fun PasswordSignIn(viewModel: SetupViewModel, settings: ProviderSettings, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val failed = viewModel.error == SetupError.Rejected || viewModel.error == SetupError.Unreachable
    val isOvh = settings.provider == ProviderId.OVH_ZIMBRA || settings.provider == ProviderId.OVH_MXPLAN
    val helpUrl = ProviderBrand.of(settings.provider).helpUrl

    WizardScreen(
        progress = 2,
        title = if (failed) strings.loginFailedTitle else strings.wizPasswordTitle,
        subtitle = viewModel.email,
        onBack = onBack,
        actions = {
            MailButton(
                if (failed) strings.commonRetry else strings.wizSignIn,
                viewModel::signIn,
                Modifier.fillMaxWidth(),
                icon = if (failed) MailIcons.Sync else MailIcons.Check,
                enabled = viewModel.password.isNotEmpty(),
                loading = viewModel.busy,
            )
            if (!failed) {
                if (isOvh) {
                    MailButton(strings.wizNotMyProvider, viewModel::showProviders, Modifier.fillMaxWidth(), kind = ButtonKind.TEXT)
                } else {
                    MailButton(
                        strings.wizEditSettings,
                        viewModel::showManual,
                        Modifier.fillMaxWidth(),
                        kind = ButtonKind.TEXT,
                        icon = MailIcons.Gear,
                    )
                }
            }
        },
    ) {
        if (failed) SetupErrorBanner(viewModel.error) else DetectedCard(settings, detectedHow(settings, strings))
        LateEmailField(viewModel)
        MailField(
            label = strings.fieldPassword,
            value = viewModel.password,
            onValueChange = viewModel::changePassword,
            isPassword = true,
            isError = failed,
            helper = when {
                failed -> strings.loginHint
                settings.provider == ProviderId.INFOMANIAK -> strings.infomaniakHelp
                else -> null
            },
            autofill = ContentType.Password,
        )
        if (!failed) SetupErrorBanner(viewModel.error)
        if (failed) {
            ListGroup {
                if (helpUrl != null) {
                    ListRow(
                        title = strings.whatToCheck,
                        subtitle = strings.helpFor(settings.displayName),
                        icon = MailIcons.Info,
                        position = GroupPosition.FIRST,
                        onClick = { context.openWebPage(helpUrl) },
                    )
                }
                ListRow(
                    title = strings.serverSettings,
                    subtitle = settings.imap.host,
                    icon = MailIcons.Server,
                    position = if (helpUrl != null) GroupPosition.LAST else GroupPosition.ONLY,
                    onClick = viewModel::showManual,
                )
            }
        } else {
            if (isOvh) {
                WizardLabel(strings.ovhRegion)
                Segmented(
                    options = listOf(strings.ovhEurope, strings.ovhAmericas),
                    selectedIndex = if (viewModel.region == OvhRegion.EUROPE) 0 else 1,
                    onSelect = { viewModel.setOvhRegion(if (it == 0) OvhRegion.EUROPE else OvhRegion.AMERICAS) },
                )
            } else {
                WizardLabel(strings.serverSettingsAuto)
            }
            ServerSummary(
                listOf(
                    "IMAP" to "${settings.imap.host} · ${settings.imap.port} · ${settings.imap.security.label()}",
                    "SMTP" to "${settings.smtp.host} · ${settings.smtp.port} · ${settings.smtp.security.label()}",
                ),
            )
        }
    }
}

@Composable
private fun AppPasswordSignIn(viewModel: SetupViewModel, settings: ProviderSettings, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val colors = MailTheme.colors
    val gmail = settings.provider == ProviderId.GMAIL
    val helpUrl = ProviderBrand.of(settings.provider).helpUrl
    val steps = if (gmail) {
        listOf(strings.gmailStep1, strings.appStepCreate, strings.gmailStep3)
    } else {
        listOf(strings.appStep1, strings.appStepCreate, strings.appStep3)
    }
    WizardScreen(
        progress = 2,
        title = strings.appPasswordTitle,
        subtitle = viewModel.email,
        onBack = onBack,
        actions = {
            MailButton(
                strings.wizSignIn,
                viewModel::signIn,
                Modifier.fillMaxWidth(),
                icon = MailIcons.Check,
                enabled = viewModel.password.isNotBlank(),
                loading = viewModel.busy,
            )
        },
    ) {
        SetupErrorBanner(viewModel.error)
        DetectedCard(settings, "${settings.imap.host} · ${settings.smtp.host}")
        MailCard {
            steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(colors.pri), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", style = appStyle(13f, FontWeight.Bold), color = colors.onPri)
                    }
                    Text(step, style = appStyle(13.5f), color = colors.tx, modifier = Modifier.weight(1f))
                }
            }
            if (helpUrl != null) {
                MailButton(
                    if (gmail) strings.openGoogleSettings else strings.openProviderSettings,
                    { context.openWebPage(helpUrl) },
                    Modifier.fillMaxWidth(),
                    kind = ButtonKind.TONAL,
                    icon = MailIcons.Link,
                )
            }
        }
        LateEmailField(viewModel)
        MailField(
            label = strings.appPasswordField,
            value = viewModel.password,
            onValueChange = viewModel::changePassword,
            placeholder = "xxxx xxxx xxxx xxxx",
            isPassword = true,
            isError = viewModel.error == SetupError.Rejected,
            autofill = ContentType.Password,
        )
    }
}

@Composable
private fun MicrosoftSignIn(viewModel: SetupViewModel, settings: ProviderSettings, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    WizardScreen(
        progress = 2,
        title = strings.msTitle,
        subtitle = viewModel.email,
        onBack = onBack,
        actions = {
            MailButton(
                strings.msSignIn,
                { viewModel.microsoftSignInUrl()?.let { context.openWebPage(it) } },
                Modifier.fillMaxWidth(),
                icon = MailIcons.Lock,
                enabled = viewModel.microsoftConfigured,
                loading = viewModel.busy,
            )
        },
    ) {
        if (!viewModel.microsoftConfigured) Banner(MailIcons.Warn, strings.msUnavailable)
        SetupErrorBanner(viewModel.error)
        DetectedCard(settings, strings.msNoPassword)
        LateEmailField(viewModel)
        MailCard {
            Text(strings.msExplain, style = MailType.bodySmall, color = MailTheme.colors.mu)
        }
    }
}
