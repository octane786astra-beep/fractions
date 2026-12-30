package com.fractions.launcher.core.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing steps used everywhere. */
object Space {
    val x1 = 1.dp
    val x2 = 2.dp
    val x4 = 4.dp
    val x6 = 6.dp
    val x8 = 8.dp
    val x10 = 10.dp
    val x12 = 12.dp
    val x14 = 14.dp
    val x16 = 16.dp
    val x20 = 20.dp
    val x24 = 24.dp
    val x28 = 28.dp
    val x30 = 30.dp
    val x32 = 32.dp
    val x40 = 40.dp
    val x48 = 48.dp
    val x64 = 64.dp
}

object Shapes {
    val small = RoundedCornerShape(5.dp)
    val medium = RoundedCornerShape(8.dp)
    val tile = RoundedCornerShape(10.dp)
    val panel = RoundedCornerShape(12.dp)
    val inner = RoundedCornerShape(16.dp)
    val card = RoundedCornerShape(22.5.dp)
    val picker = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val sheet = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    val pill = RoundedCornerShape(percent = 50)
}

object Dimens {
    val sideMargin = 16.dp
    val barHeight = 45.dp
    /** Distance from the bar to the gesture area or the keyboard. */
    val barBottomGap = 31.dp
    val barHintInset = 23.dp
    val barIconBox = 45.dp
    val barIcon = 21.dp
    /** Room that lists leave free so that their last row clears the bar. */
    val listEndGap = 16.dp

    val iconSmall = 20.dp
    val iconTiny = 16.dp

    val quickCircle = 44.dp
    val quickIcon = 20.dp
    val quickPitch = 60.dp
    val quickSlide = 71.dp
    val quickCenterFromEnd = 43.dp
    val quickLabelGap = 10.dp
    val quickGapAboveBar = 17.dp

    val sheetSide = 30.dp
    val sheetHandleWidth = 60.dp
    val sheetHandleHeight = 4.dp
    val sheetBottom = 28.dp
    val buttonHeight = 40.dp
    val fieldHeight = 48.dp

    val pillHeight = 30.dp
    val pillGap = 7.dp
    val hairline = 1.dp

    val switchWidth = 50.dp
    val switchHeight = 25.dp
    val switchBarWidth = 2.5.dp
    val switchThumb = 11.4.dp
    val switchStroke = 1.5.dp
}
