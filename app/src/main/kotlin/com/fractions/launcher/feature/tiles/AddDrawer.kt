package com.fractions.launcher.feature.tiles

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.data.tiles.title
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.icons.FractionsIcons

enum class AddDrawerStep { CATEGORIES, NAME, APPS }

/** Games and Family are left out here. */
private val Offered = listOf(
    AppCategory.CREATIVITY, AppCategory.ENTERTAINMENT, AppCategory.FINANCE, AppCategory.LIFESTYLE,
    AppCategory.MESSAGING, AppCategory.MOBILITY, AppCategory.PRODUCTIVITY, AppCategory.SOCIAL,
)

private val RowHeight = 48.dp

/** A ready-made category, or a drawer with an own name and hand-picked apps. */
@Composable
fun ColumnScope.AddDrawerContent(
    apps: List<Tile>,
    onCategory: (name: String, category: AppCategory) -> Unit,
    onCustom: (name: String, apps: List<AppKey>) -> Unit,
    firstStep: AddDrawerStep = AddDrawerStep.CATEGORIES,
) {
    var step by remember { mutableStateOf(firstStep) }
    var name by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptyList<AppKey>()) }
    BackHandler(step != AddDrawerStep.CATEGORIES) { step = if (step == AddDrawerStep.APPS) AddDrawerStep.NAME else AddDrawerStep.CATEGORIES }
    when (step) {
        AddDrawerStep.CATEGORIES -> Categories({ step = AddDrawerStep.NAME }, onCategory)
        AddDrawerStep.NAME -> {
            val next: () -> Unit = { if (name.isNotBlank()) step = AddDrawerStep.APPS }
            Title(stringResource(R.string.tiles_custom_drawer))
            DrawerNameField(name, { name = it }, next, Modifier.padding(top = Space.x20))
            Row(Modifier.padding(top = Space.x24).fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
                FractionsButton(stringResource(R.string.back), { step = AddDrawerStep.CATEGORIES }, Modifier.weight(1f), filled = false)
                FractionsButton(stringResource(R.string.next), next, Modifier.weight(1f), enabled = name.isNotBlank())
            }
        }
        AddDrawerStep.APPS -> {
            Title(name.trim())
            AppPicker(apps, selected, { selected = it }, { onCustom(name.trim(), selected) }, Modifier.padding(top = Space.x16).weight(1f))
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, style = FractionsType.pageTitle, color = FractionsTheme.colors.title)

@Composable
private fun ColumnScope.Categories(onCustom: () -> Unit, onCategory: (String, AppCategory) -> Unit) {
    val colors = FractionsTheme.colors
    Title(stringResource(R.string.quick_add_drawer))
    Text(stringResource(R.string.tiles_add_drawer_text), Modifier.padding(top = Space.x12, bottom = Space.x12), style = FractionsType.bodySmall, color = colors.description)
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        CategoryRow(stringResource(R.string.tiles_custom_drawer), FractionsIcons.Plus, onCustom)
        Box(Modifier.padding(vertical = Space.x4).fillMaxWidth().height(Dimens.hairline).background(colors.divider))
        Offered.forEach { category ->
            val name = stringResource(category.title)
            CategoryRow(name, category.icon) { onCategory(name, category) }
        }
    }
}

@Composable
private fun CategoryRow(name: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().height(RowHeight).clip(Shapes.medium).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(Dimens.iconSmall), colors.title)
        Text(name, Modifier.padding(start = Space.x16), style = FractionsType.listLetter, color = colors.title, maxLines = 1)
    }
}
