package com.stative.mailbloom.sync

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.IconCompat
import com.stative.mailbloom.ui.components.avatarColors
import com.stative.mailbloom.ui.components.initialOf

/** A full square, as adaptive icons are: the system cuts its own circle out of the middle. */
private const val SIZE_PX = 216

/** The initial's height against the whole square, of which only the middle two thirds show. */
private const val TEXT_SCALE = 0.30f

/** The sender's circle from the message list, for the notification shade. */
internal fun senderIcon(name: String): IconCompat {
    val (from, to) = avatarColors(name)
    val bitmap = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val size = SIZE_PX.toFloat()
    val background = Paint().apply {
        shader = LinearGradient(0f, 0f, size, size, from.toArgb(), to.toArgb(), Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, size, size, background)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = size * TEXT_SCALE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(initialOf(name), size / 2, size / 2 - (text.ascent() + text.descent()) / 2, text)
    return IconCompat.createWithAdaptiveBitmap(bitmap)
}
