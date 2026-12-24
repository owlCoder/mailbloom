package com.stative.mailbloom.ui.compose

import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.stative.mailbloom.ui.i18n.toLocale
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.components.laterLabel
import com.stative.mailbloom.ui.components.LaterSheet
import com.stative.mailbloom.ui.components.Avatar
import com.stative.mailbloom.data.repository.completeRecipient
import com.stative.mailbloom.data.repository.Contact
import com.stative.mailbloom.core.model.LaterChoice
import com.stative.mailbloom.ui.components.SheetTitle
import com.stative.mailbloom.ui.components.GlassButton
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.groupSeparator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.Banner
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.ChoiceRow
import com.stative.mailbloom.ui.components.IconAction
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailDialog
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.PlainKeyboard
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

private enum class Overlay { NONE, ACCOUNTS, ATTACH, DISCARD, SEND_LATER }

private enum class AddressField { TO, CC, BCC }

@Composable
fun ComposeScreen(onClose: () -> Unit, viewModel: ComposeViewModel = hiltViewModel()) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    var overlay by rememberSaveable { mutableStateOf(Overlay.NONE) }
    val pickers = rememberAttachmentPickers(viewModel::addAttachments)
    val fields = viewModel.fields
    /** The address field being typed in, which is where suggestions go. */
    var typingIn by remember { mutableStateOf<AddressField?>(null) }
    val locale = LocalAppLanguage.current.toLocale()

    fun requestExit() {
        if (viewModel.hasChanges) overlay = Overlay.DISCARD else viewModel.close(onClose)
    }

    fun focus(field: AddressField, focused: Boolean) {
        if (focused) typingIn = field else if (typingIn == field) typingIn = null
    }
    BackHandler(onBack = ::requestExit)

    MailScreen(
        header = {
            AppBar(
                title = when (viewModel.kind) {
                    ComposeKind.NEW -> strings.composeNew
                    ComposeKind.REPLY -> strings.composeReply
                    ComposeKind.FORWARD -> strings.composeForward
                },
                actions = {
                    IconAction(MailIcons.Clip, strings.composeAddAttachment, { overlay = Overlay.ATTACH })
                    IconAction(
                        icon = MailIcons.Send,
                        label = strings.composeSend,
                        onClick = { viewModel.send(onQueued = onClose) },
                        background = colors.pri,
                        tint = colors.onPri,
                        size = 44.dp,
                        enabled = viewModel.canSend,
                    )
                },
                leading = { GlassButton(MailIcons.Close, strings.commonClose, ::requestExit) },
            )
        },
    ) {
        val canSwitchAccount = viewModel.accounts.size > 1 && viewModel.kind == ComposeKind.NEW
        Column {
            FieldRow(strings.composeFrom, first = true, onClick = if (canSwitchAccount) ({ overlay = Overlay.ACCOUNTS }) else null) {
                Text(viewModel.account?.email.orEmpty(), style = MailType.body, color = colors.tx, modifier = Modifier.weight(1f))
                if (canSwitchAccount) IconAction(MailIcons.Down, strings.accountsTitle, { overlay = Overlay.ACCOUNTS })
            }
            FieldRow(strings.composeTo) {
                LineInput(
                    strings.composeTo, fields.to, viewModel::setTo, PlainKeyboard,
                    Modifier.weight(1f).onFocusChanged { focus(AddressField.TO, it.isFocused) },
                )
                if (!viewModel.showCopies) IconAction(MailIcons.Plus, strings.composeShowCopies, viewModel::toggleCopies)
            }
            if (typingIn == AddressField.TO) Suggestions(viewModel.suggestions(fields.to)) { viewModel.setTo(completeRecipient(fields.to, it)) }
            if (viewModel.showCopies) {
                FieldRow(strings.composeCc) {
                    LineInput(
                        strings.composeCc, fields.cc, viewModel::setCc, PlainKeyboard,
                        Modifier.weight(1f).onFocusChanged { focus(AddressField.CC, it.isFocused) },
                    )
                }
                if (typingIn == AddressField.CC) Suggestions(viewModel.suggestions(fields.cc)) { viewModel.setCc(completeRecipient(fields.cc, it)) }
                FieldRow(strings.composeBcc) {
                    LineInput(
                        strings.composeBcc, fields.bcc, viewModel::setBcc, PlainKeyboard,
                        Modifier.weight(1f).onFocusChanged { focus(AddressField.BCC, it.isFocused) },
                    )
                }
                if (typingIn == AddressField.BCC) Suggestions(viewModel.suggestions(fields.bcc)) { viewModel.setBcc(completeRecipient(fields.bcc, it)) }
            }
            FieldRow(strings.composeSubject) {
                LineInput(
                    strings.composeSubject,
                    fields.subject,
                    viewModel::setSubject,
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    Modifier.weight(1f),
                )
            }
            FieldRow(strings.sendWhen, onClick = { overlay = Overlay.SEND_LATER }) {
                val at = viewModel.sendAt
                Text(
                    at?.let { laterLabel(it, strings, locale) } ?: strings.sendNow,
                    style = MailType.body,
                    color = if (at == null) colors.tx else colors.pri,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                )
                Icon(MailIcons.Clock, contentDescription = null, tint = colors.mu, modifier = Modifier.size(20.dp))
            }
        }

        if (viewModel.scheduleFailed) Banner(MailIcons.Warn, strings.scheduleFailed)
        viewModel.invalidRecipient?.let { Banner(MailIcons.Warn, strings.invalidRecipient(it)) }

        BodyCard(
            body = fields.body,
            signature = signatureBlock(viewModel.account, viewModel.kind),
            onChange = viewModel::setBody,
        )

        if (fields.attachments.isNotEmpty()) {
            ListGroup {
                fields.attachments.forEachIndexed { index, attachment ->
                    ListRow(
                        title = attachment.displayName,
                        icon = MailIcons.File,
                        position = groupPosition(index, fields.attachments.size),
                    ) {
                        IconAction(MailIcons.Close, strings.composeRemoveAttachment, { viewModel.removeAttachment(attachment.uri) })
                    }
                }
            }
        }
    }

    when (overlay) {
        Overlay.NONE -> Unit
        Overlay.ACCOUNTS -> MailSheet(onDismiss = { overlay = Overlay.NONE }) {
            SheetTitle(strings.composeFrom)
            ListGroup {
                viewModel.accounts.forEachIndexed { index, account ->
                    ChoiceRow(
                        title = account.email,
                        icon = MailIcons.Mail,
                        selected = account.id == viewModel.accountId,
                        onSelect = {
                            viewModel.selectAccount(account.id)
                            overlay = Overlay.NONE
                        },
                        position = groupPosition(index, viewModel.accounts.size),
                    )
                }
            }
        }
        Overlay.ATTACH -> MailSheet(onDismiss = { overlay = Overlay.NONE }) {
            SheetTitle(strings.composeAddAttachment)
            val choices = listOf(
                Triple(MailIcons.Camera, strings.composeTakePhoto, pickers.takePhoto),
                Triple(MailIcons.Image, strings.composeAddImage, pickers.pickImage),
                Triple(MailIcons.File, strings.composeAddFile, pickers.pickFile),
            )
            ListGroup {
                choices.forEachIndexed { index, (icon, title, launch) ->
                    ListRow(
                        title = title,
                        icon = icon,
                        position = groupPosition(index, choices.size),
                        onClick = {
                            overlay = Overlay.NONE
                            launch()
                        },
                    )
                }
            }
        }
        Overlay.SEND_LATER -> LaterSheet(
            title = strings.sendLater,
            choices = SEND_CHOICES,
            onPick = {
                viewModel.chooseSendTime(it)
                overlay = Overlay.NONE
            },
            onDismiss = { overlay = Overlay.NONE },
            clearLabel = strings.sendNow.takeIf { viewModel.sendAt != null },
            onClear = {
                viewModel.chooseSendTime(null)
                overlay = Overlay.NONE
            },
        )
        Overlay.DISCARD -> MailDialog(strings.discardTitle, strings.discardMessage, { overlay = Overlay.NONE }) {
            MailButton(
                strings.saveDraft,
                onClick = {
                    overlay = Overlay.NONE
                    viewModel.saveDraft(onDone = onClose)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            MailButton(
                strings.discard,
                onClick = {
                    overlay = Overlay.NONE
                    viewModel.discard(onDone = onClose)
                },
                modifier = Modifier.fillMaxWidth(),
                kind = ButtonKind.DANGER,
            )
            MailButton(strings.commonCancel, { overlay = Overlay.NONE }, Modifier.fillMaxWidth(), kind = ButtonKind.GHOST)
        }
    }
}

/** One row of the From / To / Subject block. */
@Composable
private fun FieldRow(
    label: String,
    first: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .groupSeparator(if (first) GroupPosition.FIRST else GroupPosition.MIDDLE, MailTheme.colors.line, inset = 0.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("$label:", style = MailType.body, color = MailTheme.colors.mu)
        content()
    }
}

@Composable
private fun LineInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    // The cursor goes to the end whenever the text is replaced from outside, by a suggestion.
    var typed by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (typed.text == value) typed else TextFieldValue(value, TextRange(value.length))
    BasicTextField(
        value = shown,
        onValueChange = {
            typed = it
            if (it.text != value) onChange(it.text)
        },
        singleLine = true,
        textStyle = MailType.body.copy(color = MailTheme.colors.tx),
        cursorBrush = SolidColor(MailTheme.colors.pri),
        keyboardOptions = keyboard,
        modifier = modifier.padding(vertical = 12.dp).semantics { contentDescription = label },
    )
}

/** People matching what is being typed; a tap fills the address in. */
@Composable
private fun Suggestions(contacts: List<Contact>, onPick: (String) -> Unit) {
    if (contacts.isEmpty()) return
    ListGroup(Modifier.padding(vertical = 6.dp)) {
        contacts.forEachIndexed { index, contact ->
            ListRow(
                title = contact.name.ifBlank { contact.address },
                subtitle = contact.address.takeIf { contact.name.isNotBlank() },
                leading = { Avatar(contact.name.ifBlank { contact.address }, size = 32.dp) },
                separatorInset = 60.dp,
                position = groupPosition(index, contacts.size),
                onClick = { onPick(contact.address) },
                trailing = {},
            )
        }
    }
}

private val SEND_CHOICES = listOf(
    LaterChoice.IN_AN_HOUR, LaterChoice.TONIGHT, LaterChoice.TOMORROW, LaterChoice.NEXT_MONDAY,
)

@Composable
private fun BodyCard(body: String, signature: String, onChange: (String) -> Unit) {
    val colors = MailTheme.colors
    val strings = LocalStrings.current
    val style = appStyle(17f, lineHeight = 1.4f)
    BasicTextField(
        value = body,
        onValueChange = onChange,
        textStyle = style.copy(color = colors.tx),
        cursorBrush = SolidColor(colors.pri),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.semantics { contentDescription = strings.composeBodyPlaceholder },
        decorationBox = { field ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .groupSeparator(GroupPosition.LAST, colors.line, inset = 0.dp)
                    .heightIn(min = 260.dp)
                    .padding(top = 12.dp),
            ) {
                // Also shown above an untouched signature, where the first line is still empty.
                if (body.isEmpty() || (signature.isNotEmpty() && body.startsWith(signature))) {
                    Text(strings.composeBodyPlaceholder, style = style, color = colors.mu)
                }
                field()
            }
        },
    )
}
