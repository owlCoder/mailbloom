package com.stative.mailbloom.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import com.stative.mailbloom.ui.components.FieldGroup
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailField
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.PlainKeyboard
import com.stative.mailbloom.ui.i18n.LocalStrings

/** A self-hosted Zimbra: one server name serves both directions. */
@Composable
internal fun ZimbraStep(viewModel: SetupViewModel, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val form = viewModel.form
    WizardScreen(
        progress = 2,
        title = strings.zimbraTitle,
        subtitle = viewModel.email,
        onBack = onBack,
        actions = {
            MailButton(
                strings.testAndSignIn,
                viewModel::signInManually,
                Modifier.fillMaxWidth(),
                icon = MailIcons.Check,
                enabled = form.copy(smtpHost = form.imapHost).isComplete && viewModel.password.isNotEmpty(),
                loading = viewModel.busy,
            )
        },
    ) {
        SetupErrorBanner(viewModel.error)
        if (viewModel.emailMissing) {
            MailField(
                strings.fieldEmailAddress,
                viewModel.email,
                viewModel::changeEmail,
                placeholder = strings.wizEmailPlaceholder,
                keyboardOptions = PlainKeyboard,
            )
        }
        MailField(
            label = strings.fieldServer,
            value = form.imapHost,
            onValueChange = { viewModel.changeForm(form.copy(imapHost = it, smtpHost = it)) },
            placeholder = "mail.…",
            helper = strings.zimbraHelp,
            keyboardOptions = PlainKeyboard,
        )
        FieldGroup {
            MailField(
                label = strings.fieldUsername,
                value = form.username,
                onValueChange = { viewModel.changeForm(form.copy(username = it)) },
                keyboardOptions = PlainKeyboard,
                autofill = ContentType.Username,
            )
            MailField(strings.fieldPassword, viewModel.password, viewModel::changePassword, isPassword = true, autofill = ContentType.Password)
        }
        ServerSummary(
            listOf(
                "IMAP" to "${form.imapPort} · ${form.imapSecurity.label()}",
                "SMTP" to "${form.smtpPort} · ${form.smtpSecurity.label()}",
            ),
        )
    }
}

@Composable
internal fun ManualStep(viewModel: SetupViewModel, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val form = viewModel.form
    WizardScreen(
        progress = 2,
        title = strings.manualTitle,
        subtitle = if (viewModel.notFound) strings.manualNotFound else strings.manualChosen,
        onBack = onBack,
        actions = {
            MailButton(
                strings.testConnection,
                viewModel::signInManually,
                Modifier.fillMaxWidth(),
                icon = MailIcons.Sync,
                enabled = form.isComplete && viewModel.password.isNotEmpty(),
                loading = viewModel.busy,
            )
        },
    ) {
        SetupErrorBanner(viewModel.error)
        if (viewModel.emailMissing) {
            MailField(
                strings.fieldEmailAddress,
                viewModel.email,
                viewModel::changeEmail,
                placeholder = strings.wizEmailPlaceholder,
                keyboardOptions = PlainKeyboard,
                autofill = ContentType.EmailAddress,
            )
        }
        ServerFields(
            hostLabel = strings.fieldImapHost,
            host = form.imapHost,
            onHost = { viewModel.changeForm(form.copy(imapHost = it)) },
            port = form.imapPort,
            onPort = { viewModel.changeForm(form.copy(imapPort = it)) },
            security = form.imapSecurity,
            onSecurity = { viewModel.changeForm(form.copy(imapSecurity = it)) },
        )
        ServerFields(
            hostLabel = strings.fieldSmtpHost,
            host = form.smtpHost,
            onHost = { viewModel.changeForm(form.copy(smtpHost = it)) },
            port = form.smtpPort,
            onPort = { viewModel.changeForm(form.copy(smtpPort = it)) },
            security = form.smtpSecurity,
            onSecurity = { viewModel.changeForm(form.copy(smtpSecurity = it)) },
        )
        FieldGroup {
            MailField(
                label = strings.fieldUsername,
                value = form.username,
                onValueChange = { viewModel.changeForm(form.copy(username = it)) },
                keyboardOptions = PlainKeyboard,
                autofill = ContentType.Username,
            )
            MailField(strings.fieldPassword, viewModel.password, viewModel::changePassword, isPassword = true, autofill = ContentType.Password)
        }
    }
}

@Composable
internal fun DoneStep(viewModel: SetupViewModel, onFinished: () -> Unit) {
    val strings = LocalStrings.current
    WizardScreen(
        progress = 3,
        title = strings.doneTitle,
        subtitle = strings.doneSubtitle,
        onBack = null,
        actions = {
            MailButton(strings.openInbox, { viewModel.saveName(onFinished) }, Modifier.fillMaxWidth(), icon = MailIcons.Inbox)
        },
    ) {
        MailField(strings.fieldDisplayName, viewModel.displayName, viewModel::changeDisplayName, autofill = ContentType.PersonFullName)
    }
}
