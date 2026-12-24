package com.stative.mailbloom.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.stative.mailbloom.R
import com.stative.mailbloom.core.model.AppIcon

val LocalAppIcon = staticCompositionLocalOf { AppIcon.ORIGAMI }

/** Launchers show the middle 72dp of an adaptive icon's 108dp layers. */
private const val LAYER_SCALE = 1.5f

/** The app's logo: whichever icon the user has on the home screen. */
@Composable
fun MailbloomLogo(size: Dp, modifier: Modifier = Modifier) {
    AppIconImage(LocalAppIcon.current, size, modifier.semantics { contentDescription = "Mailbloom" })
}

@Composable
fun AppIconImage(icon: AppIcon, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(percent = 23)), contentAlignment = Alignment.Center) {
        Image(painterResource(icon.background), null, Modifier.requiredSize(size * LAYER_SCALE))
        Image(painterResource(icon.foreground), null, Modifier.requiredSize(size * LAYER_SCALE))
    }
}

@get:DrawableRes
private val AppIcon.background: Int
    get() = when (this) {
        AppIcon.ORIGAMI -> R.drawable.ic_app_origami_bg
        AppIcon.SPROUT -> R.drawable.ic_app_sprout_bg
        AppIcon.TULIP -> R.drawable.ic_app_tulip_bg
        AppIcon.CUT -> R.drawable.ic_app_cut_bg
        AppIcon.SEAL -> R.drawable.ic_app_seal_bg
        AppIcon.MONOGRAM -> R.drawable.ic_app_monogram_bg
        AppIcon.LINE -> R.drawable.ic_app_line_bg
        AppIcon.LAYERS -> R.drawable.ic_app_layers_bg
        AppIcon.ORBIT -> R.drawable.ic_app_orbit_bg
        AppIcon.LETTER -> R.drawable.ic_app_letter_bg
    }

@get:DrawableRes
private val AppIcon.foreground: Int
    get() = when (this) {
        AppIcon.ORIGAMI -> R.drawable.ic_app_origami_fg
        AppIcon.SPROUT -> R.drawable.ic_app_sprout_fg
        AppIcon.TULIP -> R.drawable.ic_app_tulip_fg
        AppIcon.CUT -> R.drawable.ic_app_cut_fg
        AppIcon.SEAL -> R.drawable.ic_app_seal_fg
        AppIcon.MONOGRAM -> R.drawable.ic_app_monogram_fg
        AppIcon.LINE -> R.drawable.ic_app_line_fg
        AppIcon.LAYERS -> R.drawable.ic_app_layers_fg
        AppIcon.ORBIT -> R.drawable.ic_app_orbit_fg
        AppIcon.LETTER -> R.drawable.ic_app_letter_fg
    }

/** The splash theme carrying this icon (used by Android 12+). */
@get:StyleRes
val AppIcon.splashTheme: Int
    get() = when (this) {
        AppIcon.ORIGAMI -> R.style.Theme_Mailbloom_Splash_Origami
        AppIcon.SPROUT -> R.style.Theme_Mailbloom_Splash_Sprout
        AppIcon.TULIP -> R.style.Theme_Mailbloom_Splash_Tulip
        AppIcon.CUT -> R.style.Theme_Mailbloom_Splash_Cut
        AppIcon.SEAL -> R.style.Theme_Mailbloom_Splash_Seal
        AppIcon.MONOGRAM -> R.style.Theme_Mailbloom_Splash_Monogram
        AppIcon.LINE -> R.style.Theme_Mailbloom_Splash_Line
        AppIcon.LAYERS -> R.style.Theme_Mailbloom_Splash_Layers
        AppIcon.ORBIT -> R.style.Theme_Mailbloom_Splash_Orbit
        AppIcon.LETTER -> R.style.Theme_Mailbloom_Splash_Letter
    }
