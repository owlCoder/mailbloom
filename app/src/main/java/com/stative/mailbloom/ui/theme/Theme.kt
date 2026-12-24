package com.stative.mailbloom.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.stative.mailbloom.core.model.Appearance
import com.stative.mailbloom.core.model.ThemeMode

val LocalMailColors = staticCompositionLocalOf { mailColors(dark = false) }

/** Shorthand for the active color roles: `MailTheme.colors.pri`. */
object MailTheme {
    val colors: MailColors
        @Composable get() = LocalMailColors.current
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailbloomTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val dark = when (appearance.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = remember(dark) { mailColors(dark) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(LocalMailColors provides colors) {
        MaterialTheme(
            colorScheme = remember(colors) { colors.toColorScheme() },
            typography = MailTypography,
            content = {
                CompositionLocalProvider(
                    LocalIndication provides PressHighlight(colors.tx.copy(alpha = .08f)),
                    LocalRippleConfiguration provides null,
                    content = content,
                )
            },
        )
    }
}

/** Material components (ripples, cursors, pickers) follow the same roles. */
private fun MailColors.toColorScheme(): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = pri, onPrimary = onPri, primaryContainer = hot, onPrimaryContainer = tx,
        secondary = pri, onSecondary = onPri, secondaryContainer = hot, onSecondaryContainer = tx,
        tertiary = pri, onTertiary = onPri,
        background = bg, onBackground = tx,
        surface = bg, onSurface = tx, surfaceVariant = tint, onSurfaceVariant = mu,
        surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = card,
        surfaceContainerHigh = card, surfaceContainerHighest = tint,
        outline = line, outlineVariant = line,
        error = err, onError = bg,
        inverseSurface = tx, inverseOnSurface = bg, inversePrimary = hot,
    )
}
