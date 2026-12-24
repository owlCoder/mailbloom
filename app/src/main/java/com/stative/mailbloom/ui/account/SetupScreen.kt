package com.stative.mailbloom.ui.account

import com.stative.mailbloom.ui.components.GlassButton
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stative.mailbloom.ui.components.Banner
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailField
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.PlainKeyboard
import com.stative.mailbloom.ui.components.StepBar
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.Strings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

@Composable
fun SetupScreen(
    onBack: () -> Unit,
    onFinished: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    fun back() {
        if (!viewModel.back()) onBack()
    }
    // On the last page the account exists already, so back just finishes.
    BackHandler {
        if (viewModel.step == SetupStep.DONE) viewModel.saveName(onFinished) else back()
    }

    AnimatedContent(
        targetState = viewModel.step,
        transitionSpec = { fadeIn(tween(200, delayMillis = 80)) togetherWith fadeOut(tween(80)) },
        label = "setup",
    ) { step ->
        when (step) {
            SetupStep.EMAIL -> EmailStep(viewModel, ::back)
            SetupStep.SEARCHING -> SearchingStep(viewModel, ::back)
            SetupStep.PROVIDERS -> ProvidersStep(viewModel, ::back)
            SetupStep.SIGN_IN -> SignInStep(viewModel, ::back)
            SetupStep.ZIMBRA -> ZimbraStep(viewModel, ::back)
            SetupStep.MANUAL -> ManualStep(viewModel, ::back)
            SetupStep.DONE -> DoneStep(viewModel, onFinished)
        }
    }
}

/** Back button, three-part progress, title and subtitle above the step's content. */
@Composable
fun WizardScreen(
    progress: Int,
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    actions: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MailTheme.colors
    val strings = LocalStrings.current
    MailScreen(
        header = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onBack != null) GlassButton(MailIcons.Back, strings.commonBack, onBack) else Spacer(Modifier.width(46.dp))
                StepBar(progress, Modifier.weight(1f))
                Spacer(Modifier.width(44.dp))
            }
        },
        bottom = actions,
        spacing = 12.dp,
    ) {
        Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp)) {
            Text(title, style = MailType.largeTitle, color = colors.tx, modifier = Modifier.semantics { heading() })
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MailType.bodySmall, color = colors.mu, modifier = Modifier.padding(top = 6.dp))
            }
        }
        content()
    }
}

/** Section heading inside a wizard page. */
@Composable
fun WizardLabel(text: String) {
    Text(
        text,
        style = appStyle(13f, FontWeight.Bold),
        color = MailTheme.colors.pri,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp),
    )
}

fun SetupError.text(strings: Strings): String = when (this) {
    SetupError.InvalidEmail -> strings.wizInvalidEmail
    SetupError.AlreadyAdded -> strings.accountExists
    SetupError.Rejected -> strings.loginRejected
    SetupError.Unreachable -> strings.loginUnreachable
    SetupError.MicrosoftFailed -> strings.msFailed
    is SetupError.Other -> message.ifBlank { strings.loginUnreachable }
}

@Composable
fun SetupErrorBanner(error: SetupError?) {
    if (error != null) Banner(MailIcons.Warn, error.text(LocalStrings.current))
}

@Composable
private fun EmailStep(viewModel: SetupViewModel, onBack: () -> Unit) {
    val strings = LocalStrings.current
    WizardScreen(
        progress = 1,
        title = strings.wizEmailTitle,
        subtitle = strings.wizEmailSubtitle,
        onBack = onBack,
        actions = {
            MailButton(
                strings.commonNext,
                viewModel::findServer,
                Modifier.fillMaxWidth(),
                icon = MailIcons.Next,
                enabled = viewModel.email.isNotBlank(),
            )
            MailButton(strings.wizChooseProvider, viewModel::showProviders, Modifier.fillMaxWidth(), kind = ButtonKind.TEXT)
        },
    ) {
        MailField(
            label = strings.fieldEmailAddress,
            value = viewModel.email,
            onValueChange = viewModel::changeEmail,
            placeholder = strings.wizEmailPlaceholder,
            isError = viewModel.error != null,
            helper = viewModel.error?.text(strings),
            keyboardOptions = PlainKeyboard.copy(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { viewModel.findServer() }),
            autofill = ContentType.EmailAddress,
        )
        Banner(MailIcons.Shield, strings.wizPrivacyNote)
    }
}
