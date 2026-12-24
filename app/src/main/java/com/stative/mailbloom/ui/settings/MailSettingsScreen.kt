package com.stative.mailbloom.ui.settings

import com.stative.mailbloom.ui.components.SheetTitle
import com.stative.mailbloom.ui.components.GroupFooter
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.data.local.entity.SwipeAction
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.Chip
import com.stative.mailbloom.ui.components.ChipRow
import com.stative.mailbloom.ui.components.ChoiceRow
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.SwitchRow
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.Strings

private val SYNC_INTERVALS = listOf(15, 30, 60, 180)

private fun swipeLabel(action: SwipeAction, strings: Strings): String = when (action) {
    SwipeAction.DELETE -> strings.commonDelete
    SwipeAction.MARK_READ -> strings.markRead
    SwipeAction.MARK_UNREAD -> strings.markUnread
    SwipeAction.ARCHIVE -> strings.actionArchive
    SwipeAction.SNOOZE -> strings.actionSnooze
    SwipeAction.NONE -> strings.swipeActionNone
}

private fun previewLabel(lines: Int, strings: Strings): String = when (lines) {
    0 -> strings.previewNone
    1 -> strings.previewOne
    else -> strings.previewTwo
}

private fun intervalLabel(minutes: Int, strings: Strings): String =
    if (minutes < 60) strings.minutesShort(minutes) else strings.hoursShort(minutes / 60)

@Composable
fun MailSettingsScreen(
    onBack: () -> Unit,
    onCategories: () -> Unit,
    onSignature: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val strings = LocalStrings.current
    val state by viewModel.mail.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    /** True/false while picking the action for the right/left swipe, null when closed. */
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var pickingInterval by rememberSaveable { mutableStateOf(false) }
    var pickingPreview by rememberSaveable { mutableStateOf(false) }
    var pickingSender by rememberSaveable { mutableStateOf(false) }

    val account = state.selectedAccount
    // The same fallbacks the message list uses until a choice has been saved.
    val right = state.swipeConfig?.swipeRightAction ?: SwipeAction.MARK_READ
    val left = state.swipeConfig?.swipeLeftAction ?: SwipeAction.DELETE

    MailScreen(header = { AppBar(strings.settingsMail, onBack = onBack) }) {
        if (account != null) {
            ListRow(
                strings.checkEvery,
                value = intervalLabel(account.syncIntervalMinutes, strings),
                onClick = { pickingInterval = true },
            )

            GroupLabel(strings.sectionSwipe)
            if (state.accounts.size > 1) {
                ChipRow(
                    chips = state.accounts.map { Chip(it.id, it.emailAddress) },
                    isSelected = { it == account.id },
                    onSelect = viewModel::selectAccount,
                )
            }
            ListGroup {
                ListRow(strings.swipeRightShort, value = swipeLabel(right, strings), position = GroupPosition.FIRST, onClick = { picking = true })
                ListRow(strings.swipeLeftShort, value = swipeLabel(left, strings), position = GroupPosition.LAST, onClick = { picking = false })
            }
        }

        GroupLabel(strings.sectionSorting)
        ListGroup {
            ListRow(
                strings.categoriesAndRules,
                value = categories?.size?.toString(),
                position = GroupPosition.FIRST,
                onClick = onCategories,
            )
            ListRow(strings.signatureTitle, position = GroupPosition.LAST, onClick = onSignature)
        }

        if (state.accounts.size > 1) {
            val sender = state.accounts.firstOrNull { it.id == state.defaultAccountId } ?: state.accounts.first()
            ListRow(strings.sendFrom, value = sender.emailAddress, onClick = { pickingSender = true })
        }

        GroupLabel(strings.sectionReading)
        ListRow(strings.previewLines, value = previewLabel(state.previewLines, strings), onClick = { pickingPreview = true })
        Column {
            SwitchRow(strings.blockImages, checked = state.blockRemoteImages, onCheckedChange = viewModel::setBlockRemoteImages)
            GroupFooter(strings.blockImagesSub)
        }
        Column {
            SwitchRow(strings.undoSend, checked = state.undoSend, onCheckedChange = viewModel::setUndoSend)
            GroupFooter(strings.undoSendSub)
        }
        SwitchRow(strings.groupThreads, checked = state.groupThreads, onCheckedChange = viewModel::setGroupThreads)
        SwitchRow(strings.confirmDelete, checked = state.confirmDelete, onCheckedChange = viewModel::setConfirmDelete)
    }

    if (pickingInterval && account != null) {
        MailSheet(onDismiss = { pickingInterval = false }) {
            SheetTitle(strings.checkEvery)
            ListGroup {
                SYNC_INTERVALS.forEachIndexed { index, minutes ->
                    ChoiceRow(
                        title = intervalLabel(minutes, strings),
                        selected = minutes == account.syncIntervalMinutes,
                        onSelect = {
                            viewModel.setSyncInterval(minutes)
                            pickingInterval = false
                        },
                        position = groupPosition(index, SYNC_INTERVALS.size),
                    )
                }
            }
        }
    }

    if (pickingPreview) {
        MailSheet(onDismiss = { pickingPreview = false }) {
            SheetTitle(strings.previewLines)
            ListGroup {
                (0..2).forEach { lines ->
                    ChoiceRow(
                        title = previewLabel(lines, strings),
                        selected = lines == state.previewLines,
                        onSelect = {
                            viewModel.setPreviewLines(lines)
                            pickingPreview = false
                        },
                        position = groupPosition(lines, 3),
                    )
                }
            }
        }
    }

    if (pickingSender) {
        MailSheet(onDismiss = { pickingSender = false }) {
            SheetTitle(strings.sendFrom)
            ListGroup {
                val chosen = state.accounts.firstOrNull { it.id == state.defaultAccountId } ?: state.accounts.firstOrNull()
                state.accounts.forEachIndexed { index, option ->
                    ChoiceRow(
                        title = option.emailAddress,
                        selected = option.id == chosen?.id,
                        onSelect = {
                            viewModel.setDefaultAccount(option.id)
                            pickingSender = false
                        },
                        position = groupPosition(index, state.accounts.size),
                    )
                }
            }
        }
    }

    val side = picking
    if (side != null && account != null) {
        MailSheet(onDismiss = { picking = null }) {
            SheetTitle(if (side) strings.swipeRightLabel else strings.swipeLeftLabel)
            ListGroup {
                SwipeAction.entries.forEachIndexed { index, action ->
                    ChoiceRow(
                        title = swipeLabel(action, strings),
                        selected = action == if (side) right else left,
                        onSelect = {
                            viewModel.setSwipeConfig(account.id, if (side) left else action, if (side) action else right)
                            picking = null
                        },
                        position = groupPosition(index, SwipeAction.entries.size),
                    )
                }
            }
        }
    }
}
