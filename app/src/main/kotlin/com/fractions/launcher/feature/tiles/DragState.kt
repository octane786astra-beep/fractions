package com.fractions.launcher.feature.tiles

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import kotlin.math.roundToInt

/** What the finger holds after a long press. */
@Immutable
sealed interface Held {
    /** [tile] is under the finger. [refs] holds it and everything else that was selected. */
    data class Tiles(val tile: Tile, val refs: List<TileRef>) : Held {
        val place: TilePlace get() = refs.first().place
    }

    data class Header(val drawer: Drawer) : Held
}

enum class DropZone { CANCEL, REMOVE, UNINSTALL }

@Immutable
sealed interface DropTarget {
    data class Zone(val zone: DropZone) : DropTarget
    data class InDrawer(val drawerId: Long, val index: Int) : DropTarget
    data class InDock(val index: Int) : DropTarget
    /** A new position in the list of drawers, without "New". */
    data class InList(val index: Int) : DropTarget
}

/** Shows where the held item would land: a line between two items, or an outline around a whole drawer. */
@Immutable
data class DropMark(val rect: Rect, val isLine: Boolean)

/**
 * Drag and drop on the Tiles page. The page's root follows the finger, not the pressed item, so the drag survives when the item scrolls
 * away or the app drawer closes. All positions are pixels in the root of the screen.
 */
@Stable
class DragState {
    var held by mutableStateOf<Held?>(null)
        private set

    /** True once the finger has moved after the long press. Until then only the menu is open. */
    var isDragging by mutableStateOf(false)
        private set
    var finger by mutableStateOf(Offset.Zero)
        private set
    var target by mutableStateOf<DropTarget?>(null)
        private set
    var mark by mutableStateOf<DropMark?>(null)
        private set

    /** Dropped tiles stay invisible in their old place until the new layout has arrived. */
    var dropped by mutableStateOf<Set<TileRef>>(emptySet())

    internal var onStart: (Held) -> Unit = {}
    internal var onDrop: (Held, DropTarget) -> Unit = { _, _ -> }

    private var fingerDown = false
    private var start = Offset.Zero
    private var anchor = Rect.Zero

    // Measured by the page while it is laid out.
    internal var pageWidth = 0f
    internal var zoneHeight = 0f
    internal var cellWidth = 1f
    internal var cellHeight = 1f
    internal var columns = 5
    internal var markWidth = 0f
    internal var markInset = 0f
    internal var drawers: List<Drawer> = emptyList()
    internal val headers = HashMap<Long, LayoutCoordinates>()
    internal val grids = HashMap<Long, LayoutCoordinates>()
    internal var dock: Rect? = null
    internal var dockCount = 0
    internal var dockSlot = 1f

    /** Centre of the dragged item. It keeps its distance to the finger. */
    val center: Offset get() = anchor.center + (finger - start)

    fun isHidden(ref: TileRef): Boolean = ref in dropped || (isDragging && (held as? Held.Tiles)?.refs?.contains(ref) == true)

    /** Several apps cannot be uninstalled at once, and apps from the app drawer are in no drawer to remove them from. */
    val zones: List<DropZone>
        get() = when (val item = held) {
            null -> emptyList()
            is Held.Header -> listOf(DropZone.CANCEL, DropZone.REMOVE)
            is Held.Tiles -> buildList {
                add(DropZone.CANCEL)
                if (item.place != TilePlace.APPS) add(DropZone.REMOVE)
                if (item.refs.size == 1) add(DropZone.UNINSTALL)
            }
        }

    /** Called by a long press. Without a finger, as with a screen reader, there is only the menu and nothing to drag. */
    internal fun hold(item: Held, bounds: Rect) {
        if (!fingerDown) return
        held = item
        anchor = bounds
        start = finger
    }

    internal fun fingerDown(at: Offset) {
        fingerDown = true
        finger = at
    }

    internal fun fingerMoved(to: Offset, slop: Float) {
        val item = held ?: return
        finger = to
        if (!isDragging && (to - start).getDistance() > slop) {
            isDragging = true
            onStart(item)
        }
        if (isDragging) updateTarget()
    }

    internal fun fingerUp() {
        val item = held
        val goal = target
        val wasDragging = isDragging
        cancel()
        if (item == null || !wasDragging || goal == null) return
        val staysInPlace = goal is DropTarget.Zone && goal.zone != DropZone.REMOVE
        if (item is Held.Tiles && !staysInPlace) dropped = item.refs.toSet()
        onDrop(item, goal)
    }

    internal fun gestureEnded() {
        fingerDown = false
        cancel()
    }

    fun cancel() {
        held = null
        isDragging = false
        target = null
        mark = null
    }

    /** Also called while the list scrolls under a resting finger. */
    internal fun updateTarget() {
        val item = held ?: return
        target = when {
            finger.y < zoneHeight -> zones.getOrNull((finger.x / (pageWidth / zones.size)).toInt())?.let(DropTarget::Zone)
            item is Held.Header -> listTarget(item.drawer)
            else -> dockTarget() ?: drawerTarget()
        }
        if (target == null || target is DropTarget.Zone) mark = null
    }

    private fun dockTarget(): DropTarget? {
        val area = dock?.takeIf { it.contains(finger) } ?: return null
        val first = area.center.x - dockSlot * dockCount / 2
        val index = ((finger.x - first) / dockSlot).roundToInt().coerceIn(0, dockCount)
        mark = lineAt(first + index * dockSlot, area.top + markInset, area.bottom - markInset)
        return DropTarget.InDock(index)
    }

    /** Worked out only during a drag, not whenever the list moves. */
    private fun areaOf(item: LayoutCoordinates?): Rect? = item?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }

    private fun drawerTarget(): DropTarget? {
        for (drawer in drawers) {
            val grid = areaOf(grids[drawer.id])?.takeIf { drawer.open }
            if (grid != null && grid.contains(finger)) {
                // The alphabet decides the place in a sorted drawer.
                if (drawer.sorted) return whole(drawer)
                val slot = gridSlot(finger.x - grid.left, finger.y - grid.top, cellWidth, cellHeight, columns, drawer.tiles.size)
                val top = grid.top + slot.row * cellHeight
                mark = lineAt(grid.left + slot.column * cellWidth, top + markInset, top + cellHeight - markInset)
                return DropTarget.InDrawer(drawer.id, slot.index)
            }
            if (areaOf(headers[drawer.id])?.contains(finger) == true) return whole(drawer)
        }
        return null
    }

    private fun whole(drawer: Drawer): DropTarget? {
        val header = areaOf(headers[drawer.id]) ?: return null
        mark = DropMark(Rect(header.left + markInset, header.top, header.right - markInset, header.bottom), isLine = false)
        return DropTarget.InDrawer(drawer.id, drawer.tiles.size)
    }

    private fun listTarget(moving: Drawer): DropTarget? {
        val movable = drawers.filter { !it.isNew && areaOf(headers[it.id]) != null }
        if (moving.isNew || movable.isEmpty()) return null
        val blocks = movable.map { drawer ->
            val header = areaOf(headers[drawer.id]) ?: Rect.Zero
            val grid = areaOf(grids[drawer.id])?.takeIf { drawer.open }
            if (grid == null) header else header.copy(bottom = grid.bottom)
        }
        val index = blocks.count { it.center.y < finger.y }
        val y = if (index < blocks.size) blocks[index].top else blocks.last().bottom
        mark = DropMark(Rect(markInset, y - markWidth / 2, pageWidth - markInset, y + markWidth / 2), isLine = true)
        return DropTarget.InList(index)
    }

    private fun lineAt(x: Float, top: Float, bottom: Float) = DropMark(Rect(x - markWidth / 2, top, x + markWidth / 2, bottom), isLine = true)
}

/**
 * Watches every touch before the page's own gestures do. As soon as something is held, it takes the touch away from lists and pagers.
 */
internal fun Modifier.followFinger(drag: DragState): Modifier = pointerInput(drag) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        drag.fingerDown(down.position)
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                val holding = drag.held != null
                // When Android takes the touch away, the finger seems to lift in a change that is already consumed. That is not a drop.
                val cancelled = change.isConsumed
                if (holding) change.consume()
                if (!change.pressed) {
                    if (holding && !cancelled) drag.fingerUp()
                    break
                }
                if (holding) drag.fingerMoved(change.position, viewConfiguration.touchSlop)
            }
        } finally {
            drag.gestureEnded()
        }
    }
}
