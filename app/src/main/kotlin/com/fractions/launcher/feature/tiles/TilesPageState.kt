package com.fractions.launcher.feature.tiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile

/** What a long press opened the menu for. [anchor] is its place on the screen. */
@Immutable
sealed interface TilesMenu {
    val anchor: Rect

    /** [refs] holds the pressed tile first, then everything else that was selected. */
    data class ForTile(override val anchor: Rect, val tile: Tile, val refs: List<TileRef>, val drawer: Drawer? = null) : TilesMenu
    data class ForDrawer(override val anchor: Rect, val drawer: Drawer) : TilesMenu
    data class ForPage(override val anchor: Rect) : TilesMenu
}

@Immutable
sealed interface TilesSheet {
    data class Rename(val drawer: Drawer) : TilesSheet
    data class Edit(val drawer: Drawer) : TilesSheet
    data class Delete(val drawer: Drawer) : TilesSheet
    data object LockService : TilesSheet
}

/** What is open, selected or held on the Tiles page. Nothing of it needs to survive a restart. */
@Stable
class TilesPageState {
    var menu by mutableStateOf<TilesMenu?>(null)
    var sheet by mutableStateOf<TilesSheet?>(null)
    var selection by mutableStateOf<Set<TileRef>>(emptySet())
    val drag = DragState()

    fun toggle(ref: TileRef) {
        // Tiles of different places have no actions in common.
        val same = selection.filterTo(mutableSetOf()) { it.place == ref.place }
        selection = if (ref in same) same - ref else same + ref
    }

    fun clear() {
        menu = null
        sheet = null
        selection = emptySet()
        drag.cancel()
    }
}

/** Remembers where an item is, without drawing it again when it moves. */
@Stable
internal class Bounds {
    internal var coordinates: LayoutCoordinates? = null

    /** Worked out when it is asked for, because the item may move in every frame. */
    val value: Rect get() = coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
}

@Composable
internal fun rememberBounds(): Bounds = remember { Bounds() }

internal fun Modifier.trackBounds(bounds: Bounds): Modifier = onPlaced { bounds.coordinates = it }
