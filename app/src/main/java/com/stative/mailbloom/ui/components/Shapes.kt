package com.stative.mailbloom.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Where a row sits in a group: outer corners are large, joins between rows small. */
enum class GroupPosition { ONLY, FIRST, MIDDLE, LAST }

fun groupPosition(index: Int, count: Int): GroupPosition = when {
    count <= 1 -> GroupPosition.ONLY
    index == 0 -> GroupPosition.FIRST
    index == count - 1 -> GroupPosition.LAST
    else -> GroupPosition.MIDDLE
}

fun GroupPosition.shape(outer: Dp = 24.dp, inner: Dp = 0.dp): RoundedCornerShape = when (this) {
    GroupPosition.ONLY -> RoundedCornerShape(outer)
    GroupPosition.FIRST -> RoundedCornerShape(outer, outer, inner, inner)
    GroupPosition.MIDDLE -> RoundedCornerShape(inner)
    GroupPosition.LAST -> RoundedCornerShape(inner, inner, outer, outer)
}

/** A hairline above every row of a group but the first, starting where the row's text does. */
fun Modifier.groupSeparator(position: GroupPosition, color: Color, inset: Dp): Modifier =
    if (position == GroupPosition.ONLY || position == GroupPosition.FIRST) {
        this
    } else {
        drawWithContent {
            drawContent()
            drawLine(color, Offset(inset.toPx(), 0f), Offset(size.width, 0f), 1.dp.toPx())
        }
    }
