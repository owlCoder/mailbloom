@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.stative.mailbloom.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.stative.mailbloom.R

/** Inter at one optical size: large titles get its display cut, running text its text cut. */
private fun inter(opticalSize: Float) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.inter,
            weight = weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.Setting("opsz", opticalSize),
            ),
        )
    },
)

private val InterText = inter(14f)
private val InterDisplay = inter(28f)

/** Inter at [size] sp, tracked a little tighter the larger it gets. */
fun appStyle(size: Float, weight: FontWeight = FontWeight.Normal, lineHeight: Float = 1.3f) = TextStyle(
    fontFamily = if (size >= 20f) InterDisplay else InterText,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.em,
    letterSpacing = when {
        size >= 28f -> (-0.022).em
        size >= 17f -> (-0.014).em
        else -> (-0.004).em
    },
)

/** The text roles the screens share, on the iPhone's scale. */
object MailType {
    val screenTitle = appStyle(17f, FontWeight.SemiBold)
    val largeTitle = appStyle(34f, FontWeight.Bold, 1.15f)
    val subtitle = appStyle(17f, FontWeight.SemiBold)
    val rowTitle = appStyle(17f)
    val body = appStyle(17f)
    val bodySmall = appStyle(15f)
    val helper = appStyle(13f)
    val label = appStyle(13f, FontWeight.Medium)
    val groupLabel = appStyle(15f, FontWeight.SemiBold)
    val button = appStyle(17f, FontWeight.SemiBold)
    val chip = appStyle(15f, FontWeight.Medium)
}

internal val MailTypography: Typography = Typography().run {
    fun TextStyle.inInter() = copy(fontFamily = InterText)
    copy(
        displayLarge = displayLarge.inInter(),
        displayMedium = displayMedium.inInter(),
        displaySmall = displaySmall.inInter(),
        headlineLarge = headlineLarge.inInter(),
        headlineMedium = headlineMedium.inInter(),
        headlineSmall = headlineSmall.inInter(),
        titleLarge = titleLarge.inInter(),
        titleMedium = titleMedium.inInter(),
        titleSmall = titleSmall.inInter(),
        bodyLarge = MailType.body,
        bodyMedium = MailType.bodySmall,
        bodySmall = MailType.helper,
        labelLarge = MailType.button,
        labelMedium = MailType.label,
        labelSmall = labelSmall.inInter(),
    )
}
