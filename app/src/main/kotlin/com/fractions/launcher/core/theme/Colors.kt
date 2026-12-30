package com.fractions.launcher.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Order is the order of the quick actions menu. */
enum class ThemeMode { DARK, LIGHT, SUN, FOCUS }

enum class TileStyle { CLASSIC, DARK_HIGHLIGHT, BRIGHT_HIGHLIGHT, MARKER }

/** Surfaces that sit on the wallpaper: [glass] is drawn over the blurred wallpaper, [solid] replaces it when blur is off. */
@Immutable
data class Glass(val glass: Color, val solid: Color)

@Immutable
data class TileColors(
    val fill: Color,
    /** When set, the tile is a gradient from [fill] to this colour, top left to bottom right. */
    val fillEnd: Color? = null,
    val outline: Color? = null,
    val content: Color,
    val time: Color,
    val goalFill: Color,
    val goalTrack: Color,
    val dot: Color,
    /** Fill used when the blur is switched off. */
    val solid: Color = fill,
)

@Immutable
data class FractionsColors(
    val mode: ThemeMode,
    /** Solid page colour, or null when the wallpaper shows. */
    val page: Color?,
    val title: Color,
    val body: Color,
    val secondary: Color,
    val description: Color,
    val icon: Color,
    val accent: Color,
    val onAccent: Color,
    val surface: Glass,
    val surface2: Glass,
    val card: Glass,
    val cardContentFill: Color,
    /** The drawing behind the icon of a locked tile, and the same on a Marker tile. */
    val fingerprint: Color,
    val fingerprintMarker: Color,
    val panel: Color,
    val panelActive: Color,
    val highlightSoft: Color,
    val highlightStrong: Color,
    val press: Color,
    val bar: Glass,
    val barText: Color,
    val barHint: Color,
    val dock: Glass,
    val dockContent: Color,
    val drawerName: Color,
    val drawerTime: Color,
    val letter: Color,
    val drawerScrim: Color,
    val searchPanel: Glass,
    val searchLabel: Color,
    val searchRow: Color,
    val searchTopMatch: Color,
    val quickScrim: Color,
    val quickCircle: Color,
    val quickIcon: Color,
    val quickLabel: Color,
    val quickSelectedLabel: Color,
    val pill: Color,
    val onPill: Color,
    val menuScrim: Color,
    val sheet: Color,
    val sheetHandle: Color,
    val sheetField: Color,
    val sheetScrim: Color,
    val button: Color,
    val onButton: Color,
    val buttonOutline: Color,
    val chip: Glass,
    val chipSelected: Color,
    val chipText: Color,
    val switchOn: Color,
    val switchOff: Color,
    val switchThumb: Color,
    val dropZone: Color,
    val onDropZone: Color,
    val selection: Color,
    val bubble: Color,
    val bubbleText: Color,
    val threadHeader: Glass,
    val settingsScrim: Color,
    val avatar: Color,
    val divider: Color,
    val destructive: Color,
    val tiles: Map<TileStyle, TileColors>,
) {
    /** Dark status bar icons are needed only on the white Sun page. */
    val darkSystemIcons: Boolean get() = mode == ThemeMode.SUN
    val usesWallpaper: Boolean get() = page == null
}

private val White = Color.White
private val Black = Color.Black
private val Accent = Color(0xFFFFFC33)
private val G1 = Color(0xFF2B2B2B)
private val G10 = Color(0xFFF2F2F2)
private val G20 = Color(0xFFD9D9D9)
private val G25 = Color(0xFFC7C7C7)
private val G30 = Color(0xFFB3B3B3)
private val G40 = Color(0xFF797979)
private val G50 = Color(0xFF636363)
private val G55 = Color(0xFF585858)
private val G60 = Color(0xFF4D4D4D)
private val G65 = Color(0xFF404040)
private val G70 = Color(0xFF323232)
private val G75 = Color(0xFF2A2A2A)
private val G80 = Color(0xFF242424)
private val G85 = Color(0xFF212121)
private val G90 = Color(0xFF181818)
private val G95 = Color(0xFF151515)
private val G100 = Color(0xFF0B0B0B)
private fun white(p: Int) = White.copy(alpha = p / 100f)
private fun black(p: Int) = Black.copy(alpha = p / 100f)
private fun flat(c: Color) = Glass(c, c)

private fun marker(time: Color, dot: Color = Black) = TileColors(
    fill = Accent, content = Black, time = time, goalFill = black(90), goalTrack = black(30), dot = dot,
)

val DarkColors = FractionsColors(
    mode = ThemeMode.DARK,
    page = null,
    title = White, body = G10, secondary = G30, description = Color(0xFFBFBFBF), icon = G10,
    accent = Accent, onAccent = Black,
    surface = Glass(Color(0x22FFFFFF), G1), surface2 = Glass(Color(0x21DDDDDD), G70), card = Glass(Color(0x4D595959), G1),
    fingerprint = Color(0xFF323232), fingerprintMarker = Color(0xFF758000),
    cardContentFill = G85, panel = Color(0x804D4D4D), panelActive = Color(0x80797979),
    highlightSoft = Color(0x4D797979), highlightStrong = Color(0x4DFFFFFF), press = Color(0x4DFFFFFF),
    bar = Glass(Color(0x40797979), G70), barText = White, barHint = white(50),
    dock = Glass(white(10), G70), dockContent = White,
    drawerName = White, drawerTime = white(40), letter = White, drawerScrim = Color.Transparent,
    searchPanel = Glass(Color(0x4D595959), G70), searchLabel = G25, searchRow = G30, searchTopMatch = white(20),
    quickScrim = Color(0xDD000000), quickCircle = White, quickIcon = Black, quickLabel = White, quickSelectedLabel = Accent,
    pill = White, onPill = G100, menuScrim = G100.copy(alpha = 0.7f),
    sheet = G80, sheetHandle = G40, sheetField = G60, sheetScrim = black(70),
    button = White, onButton = Black, buttonOutline = White,
    chip = Glass(Color(0x4D797979), G70), chipSelected = Color(0x8DFFFFFF), chipText = White,
    switchOn = Color(0xFFBBBBBB), switchOff = Color(0xFF555555), switchThumb = White,
    dropZone = Black, onDropZone = White, selection = G20,
    bubble = Color(0xBB1A1A1A), bubbleText = G10, threadHeader = Glass(Color(0x21DDDDDD), G70),
    settingsScrim = Color.Transparent, avatar = Color(0xFF606060), divider = white(12), destructive = Color(0xFFFF6B5E),
    tiles = mapOf(
        TileStyle.CLASSIC to TileColors(Color(0x4D595959), content = White, time = white(50), goalFill = G20, goalTrack = white(20), dot = Accent, solid = G1),
        TileStyle.BRIGHT_HIGHLIGHT to TileColors(white(30), content = White, time = white(50), goalFill = G20, goalTrack = white(30), dot = Accent, solid = G50),
        TileStyle.DARK_HIGHLIGHT to TileColors(Color(0x4D808080), content = White, time = white(50), goalFill = G20, goalTrack = white(20), dot = Accent, solid = G65),
        TileStyle.MARKER to marker(black(70)),
    ),
)

val LightColors = DarkColors.copy(
    mode = ThemeMode.LIGHT,
    body = White, secondary = White, description = White, icon = White,
    surface = Glass(Color(0x33EEEEEE), G30), surface2 = Glass(Color(0x21222222), G40), card = Glass(white(30), G30),
    fingerprint = Color(0xFF797979),
    cardContentFill = Color(0x33222222), panel = Color(0x80B3B3B3), panelActive = Color(0x33D9D9D9),
    highlightSoft = Color(0x66FFFFFF), highlightStrong = Color(0x99FFFFFF),
    bar = Glass(Color(0x40B3B3B3), G30),
    dock = Glass(white(30), G30),
    drawerTime = white(80), drawerScrim = black(20),
    searchPanel = Glass(white(30), G30), searchLabel = G20, searchRow = G20,
    quickScrim = Color(0xF2D9D9D9), quickLabel = Black, quickSelectedLabel = Black,
    menuScrim = G20.copy(alpha = 0.7f),
    sheet = G60, sheetHandle = G20, sheetField = G50,
    chip = Glass(Color(0x4DB3B3B3), G30),
    bubble = Color(0x90CCCCCC), bubbleText = G90, threadHeader = Glass(Color(0x21222222), G40),
    settingsScrim = black(20),
    tiles = mapOf(
        TileStyle.CLASSIC to TileColors(white(30), content = White, time = white(60), goalFill = G20, goalTrack = black(30), dot = Accent, solid = G30),
        TileStyle.BRIGHT_HIGHLIGHT to TileColors(white(30), content = White, time = white(60), goalFill = G20, goalTrack = black(30), dot = Accent, solid = G30),
        TileStyle.DARK_HIGHLIGHT to TileColors(Color(0x4D808080), content = White, time = white(60), goalFill = G20, goalTrack = black(40), dot = Accent, solid = G40),
        TileStyle.MARKER to marker(black(70)),
    ),
)

val FocusColors = DarkColors.copy(
    mode = ThemeMode.FOCUS,
    page = Black,
    surface = flat(G95), surface2 = flat(G75), card = flat(G80),
    fingerprint = Color(0xFF333333),
    cardContentFill = G90, panel = G70, panelActive = G65, highlightSoft = G80, highlightStrong = G50,
    bar = flat(G70), barHint = G60,
    dock = flat(G80),
    drawerTime = G40, drawerScrim = Black,
    searchPanel = flat(G80), searchTopMatch = G70,
    quickScrim = Color(0xE2000000),
    chip = flat(G80), chipSelected = G30,
    bubble = G95, threadHeader = flat(G75),
    settingsScrim = G70,
    tiles = mapOf(
        TileStyle.CLASSIC to TileColors(G90, content = White, time = G60, goalFill = White, goalTrack = white(30), dot = Accent),
        TileStyle.BRIGHT_HIGHLIGHT to TileColors(Color(0xFFCCCCCC), fillEnd = Color(0xFF444444), content = Black, time = G70, goalFill = Black, goalTrack = black(30), dot = Accent),
        TileStyle.DARK_HIGHLIGHT to TileColors(Color(0xFF555555), fillEnd = Color(0xFF191919), content = White, time = G50, goalFill = White, goalTrack = white(30), dot = Accent),
        TileStyle.MARKER to marker(black(70)),
    ),
)

val SunColors = FractionsColors(
    mode = ThemeMode.SUN,
    page = White,
    title = G60, body = G70, secondary = G40, description = G40, icon = G50,
    accent = Accent, onAccent = Black,
    surface = flat(G10), surface2 = flat(Color(0xFFE0E0E0)), card = flat(G10),
    fingerprint = Color(0xFFD9D9D9), fingerprintMarker = Color(0xFFD8DBA9),
    cardContentFill = Color(0xFFAAAAAA), panel = G20, panelActive = G30,
    highlightSoft = G20, highlightStrong = White, press = Color(0x4D4D4D4D),
    bar = flat(G30), barText = G50, barHint = G50,
    dock = flat(G20), dockContent = G50,
    drawerName = G60, drawerTime = G50, letter = G60, drawerScrim = Color(0xFFFEFEFE),
    searchPanel = flat(G10), searchLabel = G40, searchRow = G40, searchTopMatch = G20,
    quickScrim = Color(0xEEFFFFFF), quickCircle = G20, quickIcon = Black, quickLabel = G50, quickSelectedLabel = G50,
    pill = G50, onPill = White, menuScrim = White.copy(alpha = 0.7f),
    sheet = G20, sheetHandle = G50, sheetField = G10, sheetScrim = White.copy(alpha = 0.7f),
    button = G60, onButton = White, buttonOutline = G60,
    chip = flat(G20), chipSelected = G25, chipText = G50,
    switchOn = G50, switchOff = G30, switchThumb = White,
    dropZone = White, onDropZone = G60, selection = G40,
    bubble = Color(0xFFF5F5F5), bubbleText = G100, threadHeader = flat(Color(0xFFE0E0E0)),
    settingsScrim = Color(0xFFFEFEFE), avatar = G30, divider = black(12), destructive = Color(0xFFC0392B),
    tiles = mapOf(
        TileStyle.CLASSIC to TileColors(G10, content = G50, time = G30, goalFill = G60, goalTrack = black(30), dot = G50),
        TileStyle.BRIGHT_HIGHLIGHT to TileColors(White, outline = Black, content = Black, time = G60, goalFill = black(90), goalTrack = black(30), dot = G50),
        TileStyle.DARK_HIGHLIGHT to TileColors(G20, content = G60, time = G40, goalFill = G70, goalTrack = black(30), dot = G50),
        TileStyle.MARKER to marker(Black),
    ),
)

fun colorsFor(mode: ThemeMode): FractionsColors = when (mode) {
    ThemeMode.DARK -> DarkColors
    ThemeMode.LIGHT -> LightColors
    ThemeMode.FOCUS -> FocusColors
    ThemeMode.SUN -> SunColors
}
