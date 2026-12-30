@file:OptIn(ExperimentalTextApi::class)

package com.fractions.launcher.core.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.fractions.launcher.R

private fun inter(weight: FontWeight) = Font(
    resId = R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", 18f),
    ),
)

val Inter = FontFamily(
    inter(FontWeight.Light),
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
    inter(FontWeight.ExtraBold),
    inter(FontWeight.Black),
)

private fun style(size: Double, weight: FontWeight, lineHeight: TextUnit = TextUnit.Unspecified, spacing: TextUnit = TextUnit.Unspecified) =
    TextStyle(
        fontFamily = Inter,
        fontSize = size.sp,
        fontWeight = weight,
        lineHeight = lineHeight,
        letterSpacing = spacing,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

/** Named text styles. Colours come from [FractionsColors]. */
object FractionsType {
    val drawerName = style(26.5, FontWeight.Bold)
    val drawerTime = style(10.8, FontWeight.Normal)

    /** Only for samples. A real tile derives the size from its height. */
    val tileName = style(10.9, FontWeight.Normal)
    val letter = style(26.0, FontWeight.Bold)
    val listLetter = style(20.0, FontWeight.Bold)
    val input = style(14.0, FontWeight.Normal)
    val quickAction = style(15.0, FontWeight.Black)
    val searchLabel = style(10.0, FontWeight.Normal)
    val searchRow = style(14.0, FontWeight.Normal)
    val pill = style(15.8, FontWeight.Normal)

    val display = style(32.0, FontWeight.Black, spacing = (-0.005).em)
    val largeTitle = style(28.0, FontWeight.Black)
    val sheetTitle = style(26.0, FontWeight.Bold)
    val pageTitle = style(28.0, FontWeight.Bold)
    val cardTitle = style(18.0, FontWeight.ExtraBold, lineHeight = 21.6.sp, spacing = (-0.005).em)
    val itemTitle = style(16.0, FontWeight.Bold, lineHeight = 19.2.sp)
    val body = style(16.0, FontWeight.Normal)
    val bodySmall = style(14.0, FontWeight.Normal, lineHeight = 16.8.sp)
    val bodyMedium = style(14.0, FontWeight.Medium, lineHeight = 16.8.sp)
    val labelStrong = style(14.0, FontWeight.ExtraBold, lineHeight = 16.8.sp)
    val smallStrong = style(12.0, FontWeight.Bold, lineHeight = 14.4.sp)
    val small = style(12.0, FontWeight.Normal)
    val button = style(16.0, FontWeight.Medium)
    val caption = style(10.0, FontWeight.Normal)
    val captionStrong = style(10.0, FontWeight.ExtraBold, lineHeight = 12.sp)

    val conversationsTitle = style(26.25, FontWeight.Bold, spacing = 0.01.em)
    val superscript = style(9.0, FontWeight.Black)
    val threadName = style(18.0, FontWeight.Black)
    val chip = style(15.8, FontWeight.Normal)

    val settingsTitle = style(35.0, FontWeight.ExtraBold)
    val settingsTitleLight = style(35.0, FontWeight.Normal)
    val settingsSection = style(26.5, FontWeight.ExtraBold)
    val settingsEntry = style(15.5, FontWeight.Normal)

    /** For the few places where the size depends on the layout, such as tiles. */
    fun sized(size: TextUnit, weight: FontWeight = FontWeight.Normal) =
        body.copy(fontSize = size, fontWeight = weight)

    /** The user can change the size of the texts on the home page. */
    fun scaled(style: TextStyle, percent: Int) = if (percent == 100) style else style.copy(fontSize = style.fontSize * (percent / 100f))
}
