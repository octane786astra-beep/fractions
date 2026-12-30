package com.fractions.launcher.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.ConfirmContent
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.FractionsSwitch
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.PermissionCard
import com.fractions.launcher.core.ui.PillAction
import com.fractions.launcher.core.ui.PillMenu
import com.fractions.launcher.core.ui.SegmentedControl
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.ShellState
import com.fractions.launcher.shell.HomeScaffold
import com.fractions.launcher.shell.QuickActionsState
import com.fractions.launcher.shell.quickActions

@Composable
private fun QuickMenu(mode: ThemeMode, page: HomePage, selected: Int) {
    val quick = remember { QuickActionsState() }
    quick.actions = quickActions(page, mode, false, {}, {}, {}, {})
    remember { quick.open(); quick.previewSelect(selected) }
    HomeScaffold(remember { ShellState().apply { this.page = page } }, quick) {}
}

@Preview(device = PHONE)
@Composable
fun QuickActionsDark() = PhonePreview(ThemeMode.DARK) { QuickMenu(ThemeMode.DARK, HomePage.TILES, 1) }

@Preview(device = FOUR_PHONES)
@Composable
fun QuickActionsAll() = FourThemes { mode -> QuickMenu(mode, HomePage.ROOT, 3) }

@Preview(device = FOUR_PHONES)
@Composable
fun ControlsAll() = FourThemes { mode ->
    PagePreview(if (mode == ThemeMode.LIGHT) HomePage.CONVERSATIONS else HomePage.TILES) {
        Column(Modifier.padding(16.dp).padding(top = 40.dp), Arrangement.spacedBy(16.dp)) {
            PermissionCard("Usage access", "Shows how long you use each app today.", "Grant access", {}, icon = FractionsIcons.Hourglass)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("Switches", style = FractionsType.pageTitle, color = FractionsTheme.colors.title)
                FractionsSwitch(true)
                FractionsSwitch(false)
            }
        }
    }
}

@Preview(device = FOUR_PHONES)
@Composable
fun SheetAll() = FourThemes {
    PagePreview(HomePage.TILES) {}
    FractionsSheet(true, {}) {
        FractionsTextField("", {}, "e.g. Essentials, Favorites")
        SegmentedControl(listOf("Today", "Last week"), 0, {}, Modifier.padding(vertical = 16.dp))
        ConfirmContent("Delete note?", "This cannot be undone.", "Delete", "Cancel", {}, {})
    }
}

@Preview(device = FOUR_PHONES)
@Composable
fun PillMenuAll() = FourThemes {
    PagePreview(HomePage.TILES) {}
    PillMenu(
        Rect(80f, 400f, 146f, 498f),
        listOf(
            PillAction("Remove", FractionsIcons.Remove) {}, PillAction("Dock", FractionsIcons.Dock) {}, PillAction("Select", FractionsIcons.Select) {},
            PillAction("Usage goal", FractionsIcons.Hourglass) {}, PillAction("App dashboard", FractionsIcons.Dashboard) {},
        ),
        {},
    )
}
