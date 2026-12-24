package com.stative.mailbloom.ui.account

import com.stative.mailbloom.ui.components.ConfirmAction
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailDialog
import com.stative.mailbloom.ui.components.FieldGroup
import com.stative.mailbloom.ui.components.MailField
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.PlainKeyboard
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

private enum class ServerSheet { INCOMING, OUTGOING }

@Composable
fun AccountEditScreen(
    onBack: () -> Unit,
    onSignature: (accountId: String) -> Unit,
    onRemovedLast: () -> Unit,
    viewModel: AccountEditViewModel = hiltViewModel(),
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf<ServerSheet?>(null) }
    val account = viewModel.account ?: return
    val form = viewModel.form

    MailScreen(
        header = {
            AppBar(strings.editAccountTitle, onBack = onBack) {
                ConfirmAction(
                    strings.commonSave,
                    { viewModel.save(onBack) },
                    enabled = viewModel.canSave,
                    loading = viewModel.busy,
                )
            }
        },
        bottom = {
            MailButton(strings.removeAccount, { confirmRemove = true }, Modifier.fillMaxWidth(), kind = ButtonKind.DANGER, icon = MailIcons.Trash)
        },
    ) {
        SetupErrorBanner(viewModel.error)
        FieldGroup(
            footer = strings.keepPassword.takeUnless { viewModel.isMicrosoft },
            isError = viewModel.error == SetupError.Rejected,
        ) {
            MailField(strings.fieldDisplayName, viewModel.displayName, viewModel::changeDisplayName, autofill = ContentType.PersonFullName)
            MailField(
                strings.fieldEmailAddress,
                viewModel.email,
                viewModel::changeEmail,
                enabled = !viewModel.isMicrosoft,
                keyboardOptions = PlainKeyboard,
            )
            if (!viewModel.isMicrosoft) {
                MailField(
                    strings.fieldPassword,
                    viewModel.password,
                    viewModel::changePassword,
                    isPassword = true,
                    isError = viewModel.error == SetupError.Rejected,
                    autofill = ContentType.Password,
                )
            }
        }
        if (viewModel.isMicrosoft) {
            MailButton(
                strings.msSignIn,
                { viewModel.microsoftSignInUrl()?.let { context.openWebPage(it) } },
                Modifier.fillMaxWidth(),
                kind = ButtonKind.TONAL,
                icon = MailIcons.Lock,
            )
        }

        GroupLabel(strings.serverSection)
        ListGroup {
            if (!viewModel.isMicrosoft) {
                ListRow(
                    strings.incomingServer,
                    subtitle = "${form.imapHost} · ${form.imapPort}",
                    icon = MailIcons.Server,
                    position = GroupPosition.FIRST,
                    onClick = { sheet = ServerSheet.INCOMING },
                )
                ListRow(
                    strings.outgoingServer,
                    subtitle = "${form.smtpHost} · ${form.smtpPort}",
                    icon = MailIcons.Send,
                    position = GroupPosition.MIDDLE,
                    onClick = { sheet = ServerSheet.OUTGOING },
                )
            }
            ListRow(
                strings.signatureTitle,
                subtitle = account.signature.lineSequence().firstOrNull().orEmpty(),
                icon = MailIcons.Pen,
                position = if (viewModel.isMicrosoft) GroupPosition.ONLY else GroupPosition.LAST,
                onClick = { onSignature(account.id) },
            )
        }
    }

    sheet?.let { open ->
        MailSheet(onDismiss = { sheet = null }) {
            val incoming = open == ServerSheet.INCOMING
            Text(
                if (incoming) strings.incomingServer else strings.outgoingServer,
                style = MailType.screenTitle,
                color = MailTheme.colors.tx,
            )
            ServerFields(
                hostLabel = if (incoming) strings.fieldImapHost else strings.fieldSmtpHost,
                host = if (incoming) form.imapHost else form.smtpHost,
                onHost = { viewModel.changeForm(if (incoming) form.copy(imapHost = it) else form.copy(smtpHost = it)) },
                port = if (incoming) form.imapPort else form.smtpPort,
                onPort = { viewModel.changeForm(if (incoming) form.copy(imapPort = it) else form.copy(smtpPort = it)) },
                security = if (incoming) form.imapSecurity else form.smtpSecurity,
                onSecurity = { viewModel.changeForm(if (incoming) form.copy(imapSecurity = it) else form.copy(smtpSecurity = it)) },
            )
            MailField(
                strings.fieldUsername,
                form.username,
                { viewModel.changeForm(form.copy(username = it)) },
                keyboardOptions = PlainKeyboard,
                autofill = ContentType.Username,
            )
            MailButton(strings.commonSave, { sheet = null }, Modifier.fillMaxWidth(), icon = MailIcons.Check)
        }
    }

    if (confirmRemove) {
        MailDialog(
            title = strings.removeAccountTitle,
            message = strings.removeAccountMessage(account.emailAddress),
            onDismiss = { confirmRemove = false },
        ) {
            MailButton(
                strings.removeConfirm,
                {
                    confirmRemove = false
                    viewModel.remove { anyLeft -> if (anyLeft) onBack() else onRemovedLast() }
                },
                Modifier.fillMaxWidth(),
                kind = ButtonKind.DANGER,
            )
            MailButton(strings.commonCancel, { confirmRemove = false }, Modifier.fillMaxWidth(), kind = ButtonKind.GHOST)
        }
    }
}
