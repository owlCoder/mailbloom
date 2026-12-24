package com.stative.mailbloom.ui.lock

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/** Stands in for the whole app until the phone's owner shows up. */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val strings = LocalStrings.current
    val activity = LocalActivity.current as FragmentActivity
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    fun ask() {
        // Without a screen lock on the phone there is nobody to ask, and no way back in.
        if (canAuthenticate(activity)) authenticate(activity, strings.lockPrompt, onUnlocked) else onUnlocked()
    }

    BackHandler { activity.moveTaskToBack(true) }
    // Asked once on its own; after a cancel the button asks again.
    LaunchedEffect(Unit) {
        lifecycle.withResumed { }
        ask()
    }

    Column(
        Modifier.fillMaxSize().background(MailTheme.colors.bg).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(MailIcons.Lock, contentDescription = null, tint = MailTheme.colors.mu, modifier = Modifier.size(56.dp))
        Text(strings.lockTitle, style = MailType.subtitle, color = MailTheme.colors.tx, textAlign = TextAlign.Center)
        MailButton(strings.lockUnlock, ::ask)
    }
}
