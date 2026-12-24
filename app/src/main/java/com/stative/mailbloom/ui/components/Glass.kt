package com.stative.mailbloom.ui.components

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.theme.MailTheme

/** The content behind glass surfaces, kept in a layer so that they can blur it. */
@Stable
class Backdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** Marks what [backdrop] shows. The glass drawn over it must not be inside it. */
fun Modifier.backdropSource(backdrop: Backdrop): Modifier =
    onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        }

/**
 * A frosted pane: a soft shadow, whatever [backdrop] holds behind it blurred (Android 12+), a
 * tint and a rim that catches the light along the top.
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    backdrop: Backdrop? = null,
): Modifier {
    val colors = MailTheme.colors
    val blurred = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blur = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val opacity = if (blurred) .66f else .92f
    val rim = remember(colors) {
        Brush.verticalGradient(
            if (colors.dark) listOf(Color.White.copy(alpha = .24f), Color.White.copy(alpha = .05f))
            else listOf(Color.White, colors.tx.copy(alpha = .09f)),
        )
    }
    return onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }
            val shadow = Paint().apply {
                color = colors.plain
                asFrameworkPaint().setShadowLayer(
                    16.dp.toPx(), 0f, 5.dp.toPx(), if (colors.dark) 0x66000000 else 0x1F101828,
                )
            }
            if (blurred) blur.renderEffect = BlurEffect(22.dp.toPx(), 22.dp.toPx(), TileMode.Clamp)
            onDrawWithContent {
                // An action row with nothing in it has no pane either.
                if (size.minDimension >= 1f) {
                    clipPath(path, ClipOp.Difference) { drawIntoCanvas { it.drawOutline(outline, shadow) } }
                    clipPath(path) {
                        if (blurred && backdrop != null) {
                            val offset = origin - backdrop.origin
                            blur.record {
                                drawRect(colors.bg)
                                translate(-offset.x, -offset.y) { drawLayer(backdrop.layer) }
                            }
                            drawLayer(blur)
                        }
                        drawRect(colors.card.copy(alpha = opacity))
                    }
                    drawOutline(outline, rim, style = Stroke(1.dp.toPx()))
                }
                drawContent()
            }
        }
        .clip(shape)
}
