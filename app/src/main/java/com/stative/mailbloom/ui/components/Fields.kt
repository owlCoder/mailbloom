package com.stative.mailbloom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

private val GroupShape = RoundedCornerShape(24.dp)
private val LabelWidth = 116.dp
private val RowPadding = 18.dp
private val RowHeight = 52.dp

private val LocalInFieldGroup = staticCompositionLocalOf { false }

/** Keyboard for addresses, host names and user names: no auto-capitalization or correction. */
val PlainKeyboard = KeyboardOptions(
    keyboardType = KeyboardType.Email,
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
)
val NumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

/**
 * Fields drawn as the rows of one card, with hairlines between them, as in an iPhone
 * form. A [footer] explains the group from below it.
 */
@Composable
fun FieldGroup(
    modifier: Modifier = Modifier,
    footer: String? = null,
    isError: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MailTheme.colors
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(colors.card)
                .drawWithContent {
                    drawContent()
                    // Every row draws the line above itself; this hides the first one.
                    drawRect(colors.card, size = Size(size.width, 2.dp.toPx()))
                },
        ) {
            CompositionLocalProvider(LocalInFieldGroup provides true) { content() }
        }
        if (footer != null) FieldNote(footer, isError)
    }
}

@Composable
private fun FieldNote(text: String, isError: Boolean) {
    val colors = MailTheme.colors
    Text(
        text,
        style = MailType.helper,
        color = if (isError) colors.err else colors.mu,
        modifier = Modifier.padding(start = RowPadding, end = RowPadding, top = 6.dp),
    )
}

/**
 * A form row: the label on the left, the text on the right. Outside a [FieldGroup] it
 * is a card of its own. [isPassword] adds the show/hide toggle. A multi-line field
 * takes the whole width and shows no label.
 */
@Composable
fun MailField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    helper: String? = null,
    isError: Boolean = false,
    isPassword: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    autofill: ContentType? = null,
    /** More than one makes a multi-line box that grows with its text. */
    minLines: Int = 1,
) {
    val colors = MailTheme.colors
    var revealed by rememberSaveable { mutableStateOf(false) }
    val multiline = minLines > 1
    Grouped(modifier, helper, isError) {
        FieldRow(label.takeUnless { multiline }, isError) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = !multiline,
                minLines = minLines,
                textStyle = MailType.body.copy(color = if (enabled) colors.tx else colors.mu),
                cursorBrush = SolidColor(colors.pri),
                visualTransformation = if (isPassword && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = if (isPassword) keyboardOptions.copy(keyboardType = KeyboardType.Password) else keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = label
                        if (autofill != null) contentType = autofill
                    },
                decorationBox = { field ->
                    // The box is as tall as the row, so a tap anywhere in it starts typing.
                    Box(
                        Modifier.heightIn(min = RowHeight).padding(vertical = if (multiline) 14.dp else 0.dp),
                        contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart,
                    ) {
                        if (value.isEmpty()) {
                            Text(placeholder, style = MailType.body, color = colors.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        field()
                    }
                },
            )
            if (isPassword) {
                val strings = LocalStrings.current
                IconAction(
                    icon = if (revealed) MailIcons.EyeOff else MailIcons.Eye,
                    label = if (revealed) strings.hidePassword else strings.showPassword,
                    onClick = { revealed = !revealed },
                    size = 40.dp,
                )
            }
        }
    }
}

/** A field whose value is chosen elsewhere (a sheet or menu). */
@Composable
fun PickerField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MailTheme.colors
    Grouped(modifier, helper = null, isError = false) {
        FieldRow(label, isError = false, modifier = Modifier.clickable(role = Role.DropdownList, onClick = onClick)) {
            Text(value, style = MailType.body, color = colors.mu, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(MailIcons.Down, contentDescription = null, tint = colors.mu, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        }
    }
}

/** Gives a row outside any group a card of its own. */
@Composable
private fun Grouped(modifier: Modifier, helper: String?, isError: Boolean, row: @Composable () -> Unit) {
    if (LocalInFieldGroup.current) {
        Column(modifier) {
            row()
            if (helper != null) FieldNote(helper, isError)
        }
    } else {
        FieldGroup(modifier, footer = helper, isError = isError) { row() }
    }
}

@Composable
private fun FieldRow(
    label: String?,
    isError: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MailTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RowHeight)
            .drawWithContent {
                drawContent()
                drawLine(colors.line, Offset(RowPadding.toPx(), 0f), Offset(size.width, 0f), 1.dp.toPx())
            }
            .padding(start = RowPadding, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (label != null) {
            Text(label, style = MailType.body, color = if (isError) colors.err else colors.tx, modifier = Modifier.width(LabelWidth))
        }
        content()
    }
}
