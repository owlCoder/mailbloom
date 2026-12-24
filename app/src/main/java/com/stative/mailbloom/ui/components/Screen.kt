package com.stative.mailbloom.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/** Keeps lines readable on tablets and in landscape. */
val ContentMaxWidth = 640.dp

/** Bottom room that lets the last of the content scroll out from under a floating toolbar. */
private val ToolbarRoom = 84.dp

/**
 * Back button and actions on glass, with the title centered between them, or large underneath
 * on the pages that ask for it.
 */
@Composable
fun AppBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    large: Boolean = false,
    /** Replaces the back button, e.g. with a close button. */
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val heading = Modifier.semantics { heading() }
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Box(Modifier.align(Alignment.CenterStart)) {
                if (leading != null) {
                    leading()
                } else if (onBack != null) {
                    GlassButton(MailIcons.Back, LocalStrings.current.commonBack, onBack)
                }
            }
            if (!large) {
                Text(
                    title,
                    style = MailType.screenTitle,
                    color = MailTheme.colors.tx,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    // Clear of the buttons on both sides, so it stays in the middle.
                    modifier = heading.align(Alignment.Center).fillMaxWidth().padding(horizontal = 96.dp),
                )
            }
            Row(
                Modifier.align(Alignment.CenterEnd).glass(CircleShape),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        if (large) {
            Text(
                title,
                style = MailType.largeTitle,
                color = MailTheme.colors.tx,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = heading.padding(start = 6.dp, top = 8.dp, bottom = 4.dp),
            )
        }
    }
}

/**
 * Standard screen: a fixed [header], scrolling [content] and buttons pinned to the bottom
 * that ride above the keyboard. A [toolbar] instead floats over the content, which scrolls
 * beneath it and shows through, blurred, in any glass given the backdrop.
 */
@Composable
fun MailScreen(
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    toolbar: (@Composable (Backdrop) -> Unit)? = null,
    spacing: Dp = 10.dp,
    scrollable: Boolean = true,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = rememberBackdrop()
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .then(if (toolbar != null) Modifier.backdropSource(backdrop) else Modifier)
                .imePadding()
                .statusBarsPadding()
                .wrapContentWidth()
                .widthIn(max = ContentMaxWidth),
        ) {
            if (header != null) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) { header() }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (scrollable) Modifier.fadeTopEdge().verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 16.dp)
                    // Keeps the first row clear of the fade under the header.
                    .padding(top = if (header == null) 0.dp else 10.dp, bottom = if (toolbar == null) 12.dp else ToolbarRoom)
                    .then(if (bottom == null) Modifier.navigationBarsPadding() else Modifier),
                verticalArrangement = Arrangement.spacedBy(spacing),
                horizontalAlignment = horizontalAlignment,
                content = content,
            )
            if (bottom != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = bottom,
                )
            }
        }

        if (toolbar != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .widthIn(max = ContentMaxWidth)
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            ) { toolbar(backdrop) }
        }
    }
}

/** Content dissolves as it scrolls up under a header instead of being cut off. */
fun Modifier.fadeTopEdge(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = 14.dp.toPx()),
            blendMode = BlendMode.DstIn,
        )
    }

/** The round blue check that confirms a form, where an iPhone puts it. */
@Composable
fun ConfirmAction(label: String, onClick: () -> Unit, enabled: Boolean = true, loading: Boolean = false) {
    val colors = MailTheme.colors
    if (loading) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Spinner(diameter = 20.dp)
        }
    } else {
        IconAction(
            MailIcons.CheckBold,
            label,
            onClick,
            background = if (enabled) colors.pri else Color.Transparent,
            tint = if (enabled) colors.onPri else colors.mu,
            enabled = enabled,
        )
    }
}
