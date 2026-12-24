package com.stative.mailbloom.ui.navigation

import com.stative.mailbloom.ui.i18n.toLocale
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.components.laterLabel
import com.stative.mailbloom.sync.LaterKind
import com.stative.mailbloom.data.repository.LaterNotice
import com.stative.mailbloom.data.repository.PendingMove
import com.stative.mailbloom.data.repository.MoveTarget
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.data.repository.PendingSend
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.NoticeBanner
import com.stative.mailbloom.ui.i18n.LocalStrings
import kotlinx.coroutines.delay

private const val FAILURE_VISIBLE_MILLIS = 10_000L
private const val NOTICE_VISIBLE_MILLIS = 4_000L

/** What is on its way out: "Sending in 5 s · Undo", "Archived · Undo", and what failed. */
@Composable
fun SendStatus(viewModel: AppViewModel, onReopenDraft: (String) -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    val pending by viewModel.pendingSend.collectAsStateWithLifecycle()
    val failure by viewModel.sendFailure.collectAsStateWithLifecycle()
    val move by viewModel.pendingMove.collectAsStateWithLifecycle()
    val moveFailed by viewModel.moveFailed.collectAsStateWithLifecycle()
    val later by viewModel.laterNotice.collectAsStateWithLifecycle()
    var shownLater by remember { mutableStateOf<LaterNotice?>(null) }
    LaunchedEffect(later) {
        val current = later ?: return@LaunchedEffect
        shownLater = current
        delay(NOTICE_VISIBLE_MILLIS)
        viewModel.dismissLaterNotice()
    }
    val locale = LocalAppLanguage.current.toLocale()
    var shownMove by remember { mutableStateOf<PendingMove?>(null) }
    LaunchedEffect(move) { move?.let { shownMove = it } }
    LaunchedEffect(moveFailed) {
        if (moveFailed) {
            delay(FAILURE_VISIBLE_MILLIS)
            viewModel.dismissMoveFailure()
        }
    }

    // The last value is kept so the bar still has text while it slides out.
    var shown by remember { mutableStateOf<PendingSend?>(null) }
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(pending) {
        val current = pending ?: return@LaunchedEffect
        shown = current
        while (true) {
            val left = current.sendAtMillis - System.currentTimeMillis()
            seconds = ((left + 999) / 1000).toInt().coerceAtLeast(0)
            if (left <= 0) break
            delay(200)
        }
    }

    LaunchedEffect(failure) {
        if (failure != null) {
            delay(FAILURE_VISIBLE_MILLIS)
            viewModel.dismissSendFailure()
        }
    }

    AnimatedVisibility(
        visible = pending != null || failure != null || move != null || moveFailed || later != null,
        modifier = modifier,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        val failed = failure
        val moving = move ?: shownMove.takeIf { !moveFailed && pending == null && failed == null }
        val scheduled = later ?: shownLater.takeIf { pending == null && failed == null && moving == null && !moveFailed }
        if (pending == null && !moveFailed && failed == null && scheduled != null) {
            val at = laterLabel(scheduled.atMillis, strings, locale)
            val send = scheduled.kind == LaterKind.SEND
            NoticeBanner(
                icon = MailIcons.Clock,
                message = if (send) strings.scheduledFor(at) else strings.reminderAt(at),
                actionLabel = strings.commonClose,
                onAction = viewModel::dismissLaterNotice,
            )
        } else if (pending == null && moveFailed) {
            NoticeBanner(
                icon = MailIcons.Warn,
                message = strings.moveFailed,
                actionLabel = strings.commonClose,
                onAction = viewModel::dismissMoveFailure,
            )
        } else if (pending == null && failed == null && moving != null) {
            val back = moving.target == MoveTarget.INBOX
            NoticeBanner(
                icon = if (back) MailIcons.Inbox else MailIcons.Archive,
                message = if (back) strings.movedToInbox else strings.archived,
                actionLabel = strings.commonUndo,
                onAction = viewModel::undoMove,
            )
        } else if (pending == null && failed != null) {
            NoticeBanner(
                icon = MailIcons.Warn,
                message = strings.sendFailed,
                actionLabel = strings.commonOpen,
                onAction = {
                    viewModel.dismissSendFailure()
                    failed.message.draftId?.let(onReopenDraft)
                },
            )
        } else if (shown != null) {
            NoticeBanner(
                icon = MailIcons.Send,
                message = strings.sendingIn(seconds),
                actionLabel = strings.commonUndo,
                onAction = { viewModel.undoSend()?.let(onReopenDraft) },
            )
        }
    }
}
