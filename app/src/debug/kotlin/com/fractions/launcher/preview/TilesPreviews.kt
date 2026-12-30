package com.fractions.launcher.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.tooling.preview.Preview
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppShortcut
import com.fractions.launcher.core.data.search.SearchEngine
import com.fractions.launcher.core.data.settings.DrawerHorizontal
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.system.AppDetails
import com.fractions.launcher.core.system.Contact
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.theme.TileStyle
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.feature.tiles.AddDrawerContent
import com.fractions.launcher.feature.tiles.AddDrawerStep
import com.fractions.launcher.feature.tiles.AppDrawerState
import com.fractions.launcher.feature.tiles.DashboardScreen
import com.fractions.launcher.feature.tiles.DashboardUiState
import com.fractions.launcher.feature.tiles.EngineContent
import com.fractions.launcher.feature.tiles.Held
import com.fractions.launcher.feature.tiles.HiddenAppsContent
import com.fractions.launcher.feature.tiles.NoDashboardActions
import com.fractions.launcher.feature.tiles.NoSearchActions
import com.fractions.launcher.feature.tiles.NoTilesActions
import com.fractions.launcher.feature.tiles.SearchScreen
import com.fractions.launcher.feature.tiles.SearchUiState
import com.fractions.launcher.feature.tiles.TilePlace
import com.fractions.launcher.feature.tiles.TilesMenu
import com.fractions.launcher.feature.tiles.TilesPageState
import com.fractions.launcher.feature.tiles.TilesScreen
import com.fractions.launcher.feature.tiles.TilesSheet
import com.fractions.launcher.feature.tiles.TilesUiState
import com.fractions.launcher.feature.tiles.ref

private const val MINUTE = 60_000L

private fun drawer(id: Long, label: String, open: Boolean, vararg apps: String, change: (Int, Tile) -> Tile = { _, tile -> tile }) = Drawer(
    id = id, label = label, open = open, locked = false, sorted = false, isNew = false,
    tiles = SampleApps.named(*apps).mapIndexed { index, app -> change(index, Tile(app, id = id * 100 + index)) },
)

private fun usageOf(vararg minutes: Pair<String, Int>) = minutes.associate { (name, value) -> SampleApps.named(name).single().packageName to value * MINUTE }

private val AllTiles = SampleApps.all.map { Tile(it) }

/** Six and eight tiles open, the middle drawer closed. */
private val SampleState = TilesUiState(
    loaded = true,
    drawers = listOf(
        drawer(1, "Messaging", true, "Messages", "Chatter", "Voice Memo", "Phone", "Friendly", "Wavelength"),
        drawer(2, "Entertainment", false, "Movie Night", "Moonlight Radio"),
        drawer(3, "Lifestyle", true, "Fit Track", "Recipes", "Green Garden", "Parcel", "Bookworm", "Travel Book", "Spendwise", "Ideas"),
    ),
    apps = AllTiles,
    usage = usageOf("Wavelength" to 27, "Movie Night" to 19, "Parcel" to 11),
)

/** Every look that a tile can have, and a dock. */
private val Everything = TilesUiState(
    loaded = true,
    drawers = listOf(
        drawer(1, "Creativity", true, "Camera", "Sketch", "Paint Box", "Gallery", "Beat Studio", "Ideas", "Voice Memo", "Learnly") { index, tile ->
            when (index) {
                1 -> tile.copy(style = TileStyle.DARK_HIGHLIGHT)
                2 -> tile.copy(style = TileStyle.BRIGHT_HIGHLIGHT)
                3 -> tile.copy(style = TileStyle.MARKER)
                5 -> tile.copy(locked = true)
                6 -> tile.copy(isNew = true)
                else -> tile
            }
        },
        drawer(2, "Mobility", false, "Maps", "Ride Share", "City Transit"),
        drawer(3, "Family", false, "Kids World").copy(locked = true),
    ),
    dock = SampleApps.named("Phone", "Messages", "Camera", "Maps").map { Tile(it) },
    apps = AllTiles,
    usage = usageOf("Camera" to 34, "Sketch" to 125, "Paint Box" to 12, "Gallery" to 48, "Beat Studio" to 21, "Maps" to 60, "Messages" to 18),
    goals = usageOf("Beat Studio" to 1, "Messages" to 1).mapValues { 30 },
    notified = SampleApps.named("Camera", "Maps", "Messages").map { it.packageName to it.key.userSerial }.toSet(),
)

@Composable
private fun TilesPreview(state: TilesUiState, ui: TilesPageState.() -> Unit = {}, open: Boolean = false) = PagePreview(HomePage.TILES) { shell ->
    TilesScreen(state, NoTilesActions, shell, appDrawer = remember { AppDrawerState(open) }, ui = remember { TilesPageState().apply(ui) })
}

@Preview(device = PHONE)
@Composable
fun TilesDark() = PhonePreview(ThemeMode.DARK) { TilesPreview(SampleState) }

@Preview(device = PHONE)
@Composable
fun TilesClosedDark() = PhonePreview(ThemeMode.DARK) { TilesPreview(SampleState.copy(drawers = SampleState.drawers.map { it.copy(open = false) })) }

@Preview(device = FOUR_PHONES)
@Composable
fun TilesAll() = FourThemes { TilesPreview(Everything) }

@Preview(device = PHONE)
@Composable
fun TilesLargeLeft() = PhonePreview(
    ThemeMode.DARK,
    settings = Settings(largeTiles = true, showDrawerIcons = true, drawerHorizontal = DrawerHorizontal.LEFT),
) { TilesPreview(Everything) }

@Preview(device = FOUR_PHONES)
@Composable
fun TilesEmptyAll() = FourThemes { TilesPreview(TilesUiState(loaded = true, apps = AllTiles)) }

@Preview(device = PHONE)
@Composable
fun AppDrawerDark() = PhonePreview(ThemeMode.DARK) { TilesPreview(SampleState, open = true) }

@Preview(device = FOUR_PHONES)
@Composable
fun AppDrawerAll() = FourThemes { TilesPreview(SampleState, open = true) }

@Preview(device = FOUR_PHONES)
@Composable
fun TileMenuAll() = FourThemes { mode ->
    val drawer = SampleState.drawers.last()
    TilesPreview(
        SampleState,
        ui = {
            menu = if (mode == ThemeMode.LIGHT) {
                TilesMenu.ForDrawer(Rect(0f, 445f, 384f, 501f), drawer)
            } else {
                TilesMenu.ForTile(Rect(158.8f, 503f, 225.2f, 600.6f), drawer.tiles[2], listOf(drawer.tiles[2].ref(TilePlace.DRAWER)), drawer)
            }
        },
    )
}

@Preview(device = FOUR_PHONES)
@Composable
fun DragAll() = FourThemes { mode ->
    val drawer = SampleState.drawers.first()
    val tile = drawer.tiles[1]
    TilesPreview(
        if (mode == ThemeMode.LIGHT) Everything else SampleState,
        ui = {
            val place = Rect(84f, 180f, 150f, 278f)
            val refs = if (mode == ThemeMode.SUN) drawer.tiles.take(3).map { it.ref(TilePlace.DRAWER) } else listOf(tile.ref(TilePlace.DRAWER))
            drag.fingerDown(place.center)
            drag.hold(Held.Tiles(tile, refs), place)
            drag.fingerMoved(Offset(230f, 620f), 1f)
        },
    )
}

@Preview(device = FOUR_PHONES)
@Composable
fun SelectionAll() = FourThemes {
    TilesPreview(SampleState, ui = { selection = SampleState.drawers.first().tiles.take(2).map { it.ref(TilePlace.DRAWER) }.toSet() })
}

/** Dark: rename. Light: delete. Sun: edit. Focus: lock service missing. */
@Preview(device = FOUR_PHONES)
@Composable
fun TileSheetsAll() = FourThemes { mode ->
    val drawer = SampleState.drawers.first()
    TilesPreview(
        SampleState,
        ui = {
            sheet = when (mode) {
                ThemeMode.DARK -> TilesSheet.Rename(drawer)
                ThemeMode.LIGHT -> TilesSheet.Delete(drawer)
                ThemeMode.SUN -> TilesSheet.Edit(drawer)
                ThemeMode.FOCUS -> TilesSheet.LockService
            }
        },
    )
}

private val Results = SearchUiState(
    query = "wave",
    apps = SampleApps.named("Wavelength").map { Tile(it) },
    shortcuts = listOf("Mira Lang", "Weekend plans", "Oskar Dahl", "Book club").mapIndexed { index, name -> AppShortcut("$index", "com.example.wavelength", 0, "Wavelength", name) },
    web = "wave",
    engine = SearchEngine.DUCKDUCKGO,
)

private val Suggested = SearchUiState(
    apps = SampleApps.named("Messages", "Maps", "Camera", "Daily News", "Moonlight Radio").map { Tile(it) },
    people = listOf("Mira Lang", "Oskar Dahl", "Tess Moreau").mapIndexed { index, name -> Contact(index.toLong(), "$index", name) },
)

@Preview(device = PHONE)
@Composable
fun SearchDark() = PhonePreview(ThemeMode.DARK) {
    PagePreview(HomePage.TILES, { query = "wave"; searching = true }) { SearchScreen(Results, NoSearchActions) }
}

/** Dark: nothing typed. Light: contacts not allowed. Sun: no engine chosen yet. Focus: results. */
@Preview(device = FOUR_PHONES)
@Composable
fun SearchAll() = FourThemes { mode ->
    val state = when (mode) {
        ThemeMode.DARK -> Suggested
        ThemeMode.LIGHT -> Suggested.copy(people = emptyList(), contactsAllowed = false)
        ThemeMode.SUN -> Results.copy(web = null, engine = null)
        ThemeMode.FOCUS -> Results
    }
    PagePreview(HomePage.TILES, { query = state.query; searching = true }) { SearchScreen(state, NoSearchActions) }
}

@Preview(device = FOUR_PHONES)
@Composable
fun EngineSheetAll() = FourThemes {
    PagePreview(HomePage.TILES) {}
    FractionsSheet(true, {}) { EngineContent(null) {} }
}

/** Dark: categories. Light: name. Sun and Focus: apps. */
@Preview(device = FOUR_PHONES)
@Composable
fun AddDrawerAll() = FourThemes { mode ->
    PagePreview(HomePage.TILES) {}
    val step = when (mode) {
        ThemeMode.DARK -> AddDrawerStep.CATEGORIES
        ThemeMode.LIGHT -> AddDrawerStep.NAME
        else -> AddDrawerStep.APPS
    }
    FractionsSheet(true, {}) { AddDrawerContent(AllTiles, { _, _ -> }, { _, _ -> }, step) }
}

private val Dashboard = DashboardUiState(
    tile = Tile(SampleApps.camera, muted = true),
    details = AppDetails("4.2.1", "Example Store", isSystem = false, storageBytes = 184_000_000, dataBytes = 12_400_000),
    days = listOf(41, 12, 0, 65, 23, 58, 34).map { it * MINUTE },
    goalMinutes = 45,
)

@Preview(device = PHONE)
@Composable
fun DashboardDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { DashboardScreen("Camera", Dashboard, NoDashboardActions) }

/** In Light usage access is not granted. In Focus the screen is still loading. */
@Preview(device = FOUR_PHONES)
@Composable
fun DashboardAll() = FourThemes(blur = 1f) { mode ->
    val state = when (mode) {
        ThemeMode.LIGHT -> Dashboard.copy(usageAllowed = false, details = AppDetails("4.2.1", isSystem = true), days = emptyList())
        ThemeMode.FOCUS -> DashboardUiState()
        else -> Dashboard
    }
    DashboardScreen("Camera", state, NoDashboardActions)
}

/** In Light nothing is hidden. */
@Preview(device = FOUR_PHONES)
@Composable
fun HiddenAppsAll() = FourThemes(blur = 1f) { mode ->
    val hidden: List<AppInfo> = if (mode == ThemeMode.LIGHT) emptyList() else SampleApps.named("Calculator", "Clock", "Puzzle Quest", "Study Timer")
    HiddenAppsContent(hidden, {}, {})
}
