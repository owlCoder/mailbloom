package com.stative.mailbloom.ui.account

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Carries the `com.stative.mailbloom://oauth` redirect from the activity to whichever screen
 * started the sign-in. Held until taken, so it also survives the screen being recreated.
 */
object OAuthRedirects {
    private val redirect = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = redirect

    fun offer(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "com.stative.mailbloom" && data.host == "oauth") redirect.value = data.toString()
    }

    /** Returns the waiting redirect once. */
    fun take(): String? = redirect.value?.takeIf { redirect.compareAndSet(it, null) }
}
