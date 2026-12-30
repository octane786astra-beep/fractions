package com.fractions.launcher.feature.tiles

import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.settings.DrawerVertical
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TilesLogicTest {
    private fun tile(name: String) = Tile(AppInfo(AppKey(name.lowercase(), "Main"), name))
    private fun drawer(id: Long, locked: Boolean = false, empty: Boolean = false) =
        Drawer(id, "D$id", open = false, locked = locked, sorted = false, isNew = false, tiles = if (empty) emptyList() else listOf(tile("App$id")))

    // Position of the drawers

    @Test fun `a small block is centred on the whole screen`() =
        assertEquals(400, blockTop(DrawerVertical.CENTER, screen = 1000, block = 200, topInset = 50, bottomInset = 150))

    @Test fun `a tall block moves up only as far as the bar needs`() =
        assertEquals(100, blockTop(DrawerVertical.CENTER, screen = 1000, block = 750, topInset = 50, bottomInset = 150))

    @Test fun `a block that does not fit starts at the top`() =
        assertEquals(50, blockTop(DrawerVertical.CENTER, screen = 1000, block = 900, topInset = 50, bottomInset = 150))

    @Test fun `top and bottom alignment respect the insets`() {
        assertEquals(50, blockTop(DrawerVertical.TOP, 1000, 200, 50, 150))
        assertEquals(650, blockTop(DrawerVertical.BOTTOM, 1000, 200, 50, 150))
    }

    // Drop places

    @Test fun `the midpoint of a tile decides between before and after`() {
        assertEquals(GridSlot(1, 0, 1), gridSlot(149f, 50f, 100f, 100f, columns = 5, count = 8))
        assertEquals(GridSlot(2, 0, 2), gridSlot(151f, 50f, 100f, 100f, columns = 5, count = 8))
    }

    @Test fun `an incomplete row ends after its last tile`() =
        assertEquals(GridSlot(8, 1, 3), gridSlot(480f, 150f, 100f, 100f, columns = 5, count = 8))

    @Test fun `an empty grid has one place`() =
        assertEquals(GridSlot(0, 0, 0), gridSlot(300f, 20f, 100f, 100f, columns = 5, count = 0))

    @Test fun `moving counts the place before the move`() {
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").moveTo(listOf("a"), 2))
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moveTo(listOf("c"), 0))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").moveTo(listOf("b"), 1))
        assertEquals(listOf("a", "x", "b"), listOf("a", "b").moveTo(listOf("x"), 1))
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").moveTo(listOf("a", "c"), 3))
    }

    // Names

    @Test fun `names split only when they are too wide`() {
        val fits = { text: String -> text.length <= 10 }
        assertEquals(listOf("Camera"), nameParts("Camera", fits))
        assertEquals(listOf("Daily News"), nameParts("Daily News", fits))
        assertEquals(listOf("Moonlight", "Radio"), nameParts("Moonlight Radio", fits))
        assertEquals(listOf("My Own", "Notebook App"), nameParts("My Own Notebook App", fits))
        assertEquals(listOf("Extraordinary", "App"), nameParts("Extraordinary App", fits))
        assertEquals(listOf("Extraordinary"), nameParts("Extraordinary", fits))
    }

    @Test fun `letters ignore accents and collect symbols first`() {
        val sections = letterSections(listOf("Ångström", "Apple", "Éclair", "2048").map(::tile))
        assertEquals(listOf("#", "A", "E"), sections.map { it.letter })
        assertEquals(listOf("Ångström", "Apple"), sections[1].tiles.map { it.label })
    }

    // Search

    @Test fun `better matches come first and use breaks a tie`() {
        val tiles = listOf("Bitmap", "City Map", "Map", "Maple", "Mapper").map(::tile)
        val found = rankApps("map", tiles, mapOf("mapper" to 5L), limit = 5)
        assertEquals(listOf("Map", "Mapper", "Maple", "City Map", "Bitmap"), found.map { it.label })
        assertEquals(emptyList<Tile>(), rankApps(" ", tiles, emptyMap(), 5))
    }

    @Test fun `suggestions start with the most used apps`() {
        val tiles = listOf("A", "B", "C", "D").map(::tile)
        val found = suggestedApps(tiles, dock = listOf(tile("D")), usage = mapOf("b" to 1L, "c" to 9L), limit = 4)
        assertEquals(listOf("C", "B", "D", "A"), found.map { it.label })
    }

    @Test fun `an app beats the web and nothing typed runs nothing`() {
        assertNull(topMatch(SearchUiState(query = " ", apps = listOf(tile("A")))))
        assertEquals(TopMatch.App(tile("A")), topMatch(SearchUiState(query = "a", apps = listOf(tile("A")), web = "a")))
        assertEquals(TopMatch.Web("abc"), topMatch(SearchUiState(query = "abc ", web = "abc")))
    }

    // Pull and release

    @Test fun `remembered drawers open again but locked and empty ones do not`() {
        val drawers = listOf(drawer(1), drawer(2), drawer(3, locked = true), drawer(4, empty = true))
        assertEquals(listOf(2L), drawersToReopen(drawers, listOf(2, 3, 4)))
        assertEquals(listOf(1L, 2L), drawersToReopen(drawers, emptyList()))
        assertEquals(listOf(1L, 2L), drawersToReopen(drawers, listOf(99)))
    }

    // App drawer

    private val layout = AppDrawerLayout(
        listOf(LetterSection("A", List(3) { tile("A$it") }), LetterSection("B", List(6) { tile("B$it") })),
        columns = 5, top = 200f, bottom = 100f, letterHeight = 60f, rowHeight = 100f,
    )

    @Test fun `the list has one item per letter and row`() {
        assertEquals(5, layout.items.size)
        // 200 + 60 + 100 + 60 + 200 + 100
        assertEquals(220f, layout.maxScroll(500f), 0f)
        assertEquals(0f, layout.maxScroll(1000f), 0f)
    }

    @Test fun `scroll position and item are each other's inverse`() {
        assertEquals(0 to 0, layout.itemAt(0f))
        assertEquals(1 to 30, layout.itemAt(90f))
        assertEquals(90f, layout.scrolled(1, 30), 0f)
    }

    @Test fun `the thumb reaches the first and the last letter`() {
        assertEquals(0, layout.sectionAt(0f))
        assertEquals(1, layout.sectionAt(1f))
    }
}
