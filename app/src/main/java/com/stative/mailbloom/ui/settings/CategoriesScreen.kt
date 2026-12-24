package com.stative.mailbloom.ui.settings

import com.stative.mailbloom.ui.components.GroupFooter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.data.local.entity.RuleMatchField
import com.stative.mailbloom.data.local.entity.RuleMatchType
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.EmptyState
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.IconAction
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailDialog
import com.stative.mailbloom.ui.components.FieldGroup
import com.stative.mailbloom.ui.components.MailField
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.PickerField
import com.stative.mailbloom.ui.components.PlainKeyboard
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.Strings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

private const val NEW_CATEGORY = ""

private fun fieldLabel(field: RuleMatchField, strings: Strings): String = when (field) {
    RuleMatchField.SENDER -> strings.ruleSender
    RuleMatchField.SUBJECT -> strings.ruleSubject
    RuleMatchField.BODY -> strings.ruleBody
}

private fun typeLabel(type: RuleMatchType, strings: Strings): String = when (type) {
    RuleMatchType.CONTAINS -> strings.ruleContains
    RuleMatchType.EQUALS -> strings.ruleEquals
    RuleMatchType.STARTS_WITH -> strings.ruleStartsWith
}

private fun describeRule(field: RuleMatchField, type: RuleMatchType, value: String, strings: Strings): String =
    "${fieldLabel(field, strings)} ${typeLabel(type, strings).lowercase()} $value"

@Composable
fun CategoriesScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val strings = LocalStrings.current
    val loaded by viewModel.categories.collectAsStateWithLifecycle()
    // Keeps the account list warm, so a new category gets the right scope on save.
    viewModel.mail.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val categories = loaded ?: return

    MailScreen(
        header = {
            AppBar(strings.categoriesTitle, onBack = onBack) {
                IconAction(MailIcons.Plus, strings.addCategory, { editing = NEW_CATEGORY })
            }
        },
    ) {
        if (categories.isEmpty()) {
            EmptyState(MailIcons.Tag, strings.noCategories)
        } else {
            ListGroup {
                categories.forEachIndexed { index, item ->
                    val first = item.rules.firstOrNull()
                    ListRow(
                        title = item.category.name,
                        subtitle = first?.let { describeRule(it.matchField, it.matchType, it.matchValue, strings) },
                        position = groupPosition(index, categories.size),
                        onClick = { editing = item.category.id },
                    )
                }
            }
        }
        GroupFooter(strings.categoriesIntro)
    }

    editing?.let { id ->
        CategoryEditorSheet(
            item = categories.find { it.category.id == id },
            viewModel = viewModel,
            onDismiss = { editing = null },
        )
    }
}

/** Name plus sender/subject/body rules; the on-device matcher runs them during sync. */
@Composable
private fun CategoryEditorSheet(item: CategoryItem?, viewModel: SettingsViewModel, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val category = item?.category
    var name by rememberSaveable { mutableStateOf(category?.name.orEmpty()) }
    var ruleField by rememberSaveable { mutableStateOf(RuleMatchField.SENDER) }
    var ruleType by rememberSaveable { mutableStateOf(RuleMatchType.CONTAINS) }
    var ruleValue by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf(emptyList<PendingRule>()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val saved = item?.rules.orEmpty()

    // A rule still sitting in the value field counts: typing one and going straight to
    // Save shouldn't silently drop it.
    fun typed(): PendingRule? = ruleValue.trim().takeIf { it.isNotEmpty() }?.let { PendingRule(ruleField, ruleType, it) }

    MailSheet(onDismiss = onDismiss) {
        Text(if (category == null) strings.newCategory else strings.editCategory, style = MailType.screenTitle, color = MailTheme.colors.tx)
        MailField(
            strings.categoryName,
            name,
            { name = it },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )

        saved.forEach { rule ->
            RuleRow(describeRule(rule.matchField, rule.matchType, rule.matchValue, strings)) { viewModel.deleteRule(rule) }
        }
        pending.forEach { rule ->
            RuleRow(describeRule(rule.field, rule.type, rule.value, strings)) { pending = pending - rule }
        }

        GroupLabel(strings.ruleNumber(saved.size + pending.size + 1))
        FieldGroup {
            Picker(strings.ruleFieldLabel, ruleField, RuleMatchField.entries, { fieldLabel(it, strings) }) { ruleField = it }
            Picker(strings.ruleConditionLabel, ruleType, RuleMatchType.entries, { typeLabel(it, strings) }) { ruleType = it }
            MailField(strings.ruleValueLabel, ruleValue, { ruleValue = it }, keyboardOptions = PlainKeyboard)
        }
        MailButton(
            strings.addRule,
            {
                typed()?.let { pending = pending + it }
                ruleValue = ""
            },
            Modifier.fillMaxWidth(),
            kind = ButtonKind.GHOST,
            icon = MailIcons.Plus,
            enabled = ruleValue.isNotBlank(),
        )
        MailButton(
            strings.saveCategory,
            {
                viewModel.saveCategory(name, category, pending + listOfNotNull(typed()))
                onDismiss()
            },
            Modifier.fillMaxWidth(),
            icon = MailIcons.Check,
            enabled = name.isNotBlank(),
        )
        if (category != null) {
            MailButton(strings.deleteCategory, { confirmDelete = true }, Modifier.fillMaxWidth(), kind = ButtonKind.DANGER, icon = MailIcons.Trash)
        }
    }

    if (confirmDelete && category != null) {
        MailDialog(
            title = strings.deleteCategoryTitle,
            message = strings.deleteCategoryMessage(category.name),
            onDismiss = { confirmDelete = false },
        ) {
            MailButton(
                strings.commonDelete,
                {
                    viewModel.deleteCategory(category)
                    onDismiss()
                },
                Modifier.fillMaxWidth(),
                kind = ButtonKind.DANGER,
            )
            MailButton(strings.commonCancel, { confirmDelete = false }, Modifier.fillMaxWidth(), kind = ButtonKind.GHOST)
        }
    }
}

@Composable
private fun RuleRow(text: String, onDelete: () -> Unit) {
    val strings = LocalStrings.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = MailType.bodySmall, color = MailTheme.colors.tx, modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
        IconAction(MailIcons.Trash, strings.deleteRule, onDelete, tint = MailTheme.colors.err)
    }
}

@Composable
private fun <T> Picker(label: String, value: T, options: List<T>, name: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        PickerField(label, name(value), { open = true })
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(26.dp),
            containerColor = MailTheme.colors.card,
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(name(option), style = MailType.body, color = MailTheme.colors.tx) },
                    onClick = {
                        onSelect(option)
                        open = false
                    },
                )
            }
        }
    }
}
