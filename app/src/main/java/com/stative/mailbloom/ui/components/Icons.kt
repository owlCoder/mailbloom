package com.stative.mailbloom.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The app's own line icons: 24dp grid, round 1.8dp strokes. */
object MailIcons {
    val Search by icon("M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0M20 20l-3.5-3.5")
    val Gear by icon("M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0")
    val Pen by icon("M4 20h4L19 9l-4-4L4 16zM13.5 6.5l4 4")
    /** A sheet with a pencil across its corner. */
    val Compose by icon("M11 5H7a3 3 0 0 0-3 3v9a3 3 0 0 0 3 3h9a3 3 0 0 0 3-3v-4M17.6 3.9a1.8 1.8 0 0 1 2.5 2.5L12.5 14 9 15l1-3.5z")
    val Back by icon("M14.5 5.5 8 12l6.5 6.5", strokeWidth = 2.3f)
    val Next by icon("M9 5.5l6.5 6.5L9 18.5", strokeWidth = 2.3f)
    val Down by icon("M6 9l6 6 6-6")
    val Download by icon("M12 4v11M7 10l5 5 5-5M5 20h14")
    val Close by icon("M6 6l12 12M18 6 6 18")
    val Check by icon("M5 12l5 5 9-10")
    val CheckBold by icon("M5 12l5 5 9-10", strokeWidth = 3f)
    val Plus by icon("M12 5v14M5 12h14")
    val Clip by icon("M20 11.5 12 19.5a5 5 0 0 1-7-7L13.5 4a3.3 3.3 0 0 1 4.7 4.7L10 17a1.7 1.7 0 0 1-2.4-2.4L15 7")
    val Star by icon(STAR)
    val StarFilled by icon(STAR, filled = true)
    val Trash by icon("M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13")
    val Mail by icon("M4 6h16v12H4zM4 7l8 6 8-6")
    val Send by icon("M12 19V5.5M6 11l6-6 6 6", strokeWidth = 2.5f)
    val Reply by icon("M10 7 4 12l6 5v-3c6 0 8 2 10 5 0-6-3-10-10-10z")
    val Forward by icon("M14 7l6 5-6 5v-3c-6 0-8 2-10 5 0-6 3-10 10-10z")
    val Bell by icon("M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4")
    val Lock by icon("M6 11h12v9H6zM9 11V8a3 3 0 0 1 6 0v3")
    val Palette by icon("M12 4a8 8 0 1 0 0 16c2 0 1-2 2-3s6 1 6-5-4-8-8-8zM8 11h.01M11 8h.01M15 9h.01")
    val Globe by icon("M4 12a8 8 0 1 0 16 0a8 8 0 1 0-16 0M4 12h16M12 4c3 3 3 13 0 16M12 4c-3 3-3 13 0 16")
    val Info by icon("M4 12a8 8 0 1 0 16 0a8 8 0 1 0-16 0M12 11v5M12 8h.01")
    val Sync by icon("M19 8a8 8 0 0 0-14 1M5 16a8 8 0 0 0 14-1M5 4v5h5M19 20v-5h-5")
    val Tag by icon("M4 4h7l9 9-7 7-9-9zM8 8h.01")
    val Server by icon("M4 5h16v6H4zM4 13h16v6H4zM8 8h.01M8 16h.01")
    val Eye by icon("M3 12s3-6 9-6 9 6 9 6-3 6-9 6-9-6-9-6zM9.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0")
    val EyeOff by icon("M3 12s3-6 9-6 9 6 9 6-3 6-9 6-9-6-9-6zM9.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M4 20 20 4")
    val File by icon("M7 3h7l4 4v14H7zM14 3v4h4")
    val Image by icon("M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4")
    val Camera by icon("M4 8h4l2-3h4l2 3h4v11H4zM9 13a3 3 0 1 0 6 0a3 3 0 1 0-6 0")
    val Warn by icon("M12 4 3 20h18zM12 10v4M12 17h.01")
    val Shield by icon("M12 3 5 6v6c0 5 4 8 7 9 3-1 7-4 7-9V6z")
    val Link by icon("M10 14a4 4 0 0 0 6 0l3-3a4 4 0 0 0-6-6l-1 1M14 10a4 4 0 0 0-6 0l-3 3a4 4 0 0 0 6 6l1-1")
    val Draft by icon("M6 3h9l3 3v15H6zM9 12h6M9 16h4")
    val Clock by icon("M4 12a8 8 0 1 0 16 0a8 8 0 1 0-16 0M12 8v4l3 2")
    val Archive by icon("M4 5h16v4H4zM5.5 9v10h13V9M10 13h4")
    val Folder by icon("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
    val Inbox by icon("M4 13 7 5h10l3 8v6H4zM4 13h5l1 3h4l1-3h5")

    private const val STAR = "M12 4l2.4 5 5.6.7-4 3.9 1 5.4-5-2.7-5 2.7 1-5.4-4-3.9 5.6-.7z"

    private fun icon(path: String, strokeWidth: Float = 1.8f, filled: Boolean = false): Lazy<ImageVector> = lazy {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
    }
}
