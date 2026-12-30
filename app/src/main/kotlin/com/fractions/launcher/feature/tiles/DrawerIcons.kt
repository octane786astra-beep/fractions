package com.fractions.launcher.feature.tiles

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.tiles.title
import com.fractions.launcher.core.ui.icons.FractionsIcons

internal val AppCategory.icon: ImageVector
    get() = when (this) {
        AppCategory.CREATIVITY -> FractionsIcons.Pencil
        AppCategory.ENTERTAINMENT -> FractionsIcons.Music
        AppCategory.FAMILY -> FractionsIcons.Group
        AppCategory.FINANCE -> FractionsIcons.Calculator
        AppCategory.GAMES -> FractionsIcons.Categorize
        AppCategory.LIFESTYLE -> FractionsIcons.Lotus
        AppCategory.MESSAGING -> FractionsIcons.Chat
        AppCategory.MOBILITY -> FractionsIcons.Location
        AppCategory.PRODUCTIVITY -> FractionsIcons.Document
        AppCategory.SOCIAL -> FractionsIcons.Share
    }

/** Drawers carry only a name, so a drawer named like a category gets that category's icon. */
@Composable
internal fun drawerIcon(label: String, isNew: Boolean): ImageVector {
    if (isNew) return FractionsIcons.Plus
    AppCategory.entries.forEach { if (stringResource(it.title).equals(label, ignoreCase = true)) return it.icon }
    return FractionsIcons.Drawers
}
