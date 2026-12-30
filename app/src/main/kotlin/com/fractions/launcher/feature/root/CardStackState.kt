package com.fractions.launcher.feature.root

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.fractions.launcher.core.theme.Motion
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Where the cards of the stack are. All positions are pixels from the top left corner of the page.
 *
 * The stack hangs on the rest line above the input bar: the last card ends there, and the others stand on top of it. That is why
 * a card that opens or closes keeps its lower edge. [offset] says how far the user pulled the whole stack down. [CardGrid] says which
 * widgets stand side by side.
 */
@Stable
class CardStackState(private val scope: CoroutineScope, private val decay: DecayAnimationSpec<Float>) {
    /** How far a card is from its place while it still slides there. */
    private class Slide {
        val shift = Animatable(Offset.Zero, Offset.VectorConverter)
    }

    private val slides = HashMap<CardKey, Slide>()
    private var keys: List<CardKey> = emptyList()
    private var items: List<GridItem> = emptyList()
    private var places: Map<CardKey, GridPlace> = emptyMap()
    private var total = 0f
    private var width = 0f
    private var left = 0f
    private var gap = 0f
    private var caption = 0f
    private var rowGap = 0f
    private var topInset = 0f
    internal var restLine = 0f
        private set

    internal var offset by mutableFloatStateOf(0f)
        private set

    /** At this offset only the first card is left above the bar. */
    internal var maxOffset by mutableFloatStateOf(0f)
        private set

    /** The order while a card is dragged, and after the drop until the database has it. */
    internal var newOrder by mutableStateOf<List<CardKey>?>(null)
    internal var dragged by mutableStateOf<CardKey?>(null)
        private set
    private var draggedAt by mutableStateOf(Offset.Zero)
    private var finger = Offset.Zero
    private var grab = Offset.Zero

    /** The card whose text field has the keyboard. Long presses inside it belong to the text. */
    internal var focused by mutableStateOf<CardKey?>(null)

    // Layout

    internal fun onMeasured(
        keys: List<CardKey>, items: List<GridItem>, width: Float, left: Float, restLine: Float, topInset: Float,
        gap: Float, caption: Float, rowGap: Float,
    ) {
        val reshaped = reshapedIn(keys, items)
        val before = if (reshaped.isEmpty()) emptyMap() else (keys - reshaped).associateWith { boundsOf(it).topLeft }
        this.keys = keys
        this.items = items
        this.width = width
        this.left = left
        this.restLine = restLine
        this.topInset = topInset
        this.gap = gap
        this.caption = caption
        this.rowGap = rowGap
        val layout = CardGrid.arrange(items, width, gap, caption, rowGap)
        places = keys.indices.associate { keys[it] to layout.places[it] }
        total = layout.height
        slides.keys.retainAll(places.keys)
        maxOffset = max(total - (layout.places.firstOrNull()?.height ?: 0f), total - (restLine - topInset)).coerceAtLeast(0f)
        before.forEach { (key, corner) ->
            val place = placeOf(key)
            val way = corner - Offset(left + place.x, stackTop() + place.y)
            if (way != Offset.Zero) slideFrom(key, way)
        }
    }

    /** A widget that folds, opens or gets another size changes its shape at once, so the other cards slide to their new places. */
    private fun reshapedIn(newKeys: List<CardKey>, newItems: List<GridItem>): Set<CardKey> {
        if (dragged != null || newKeys != keys) return emptySet()
        return newKeys.filterIndexed { index, _ -> newItems[index].span != items[index].span }.toSet()
    }

    private fun slide(key: CardKey) = slides.getOrPut(key) { Slide() }

    /** The page position of the stack's upper edge. */
    private fun stackTop(height: Float = total) = restLine + offset - height

    private fun placeOf(key: CardKey): GridPlace = places[key] ?: GridPlace(0f, total, 0f, 0f)

    internal fun heightOf(key: CardKey): Float = placeOf(key).height

    internal fun boundsOf(key: CardKey): Rect {
        val place = placeOf(key)
        val corner = if (key == dragged) draggedAt else Offset(left + place.x, stackTop() + place.y) + slide(key).shift.value
        return Rect(corner, Size(place.width, place.height))
    }

    /** A card that slides behind the bar fades with the share of its height that is still above the rest line. */
    internal fun alphaOf(key: CardKey, bounds: Rect): Float {
        if (key == dragged || bounds.height == 0f) return 1f
        return (1f - (bounds.bottom - restLine) / bounds.height).coerceIn(0f, 1f)
    }

    internal fun cardAt(point: Offset): CardKey? = keys.firstOrNull { boundsOf(it).contains(point) }

    // Scrolling

    internal val scrollable = ScrollableState { delta ->
        val before = offset
        val limit = if (keys.isEmpty()) 0f else maxOffset + placeOf(keys.first()).height * OVER_PULL
        offset = (offset + delta).coerceIn(0f, limit)
        offset - before
    }

    internal val fling = object : FlingBehavior {
        override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
            if (offset <= maxOffset) {
                var last = 0f
                AnimationState(0f, initialVelocity).animateDecay(decay) {
                    val step = (offset + value - last).coerceIn(0f, maxOffset) - offset
                    val reachedEnd = abs(value - last - step) > 0.5f
                    last = value
                    scrollBy(step)
                    if (reachedEnd) cancelAnimation()
                }
            } else {
                springTo(maxOffset)
            }
            return 0f
        }
    }

    private suspend fun ScrollScope.springTo(target: Float) {
        AnimationState(offset).animateTo(target, Motion.settle()) { scrollBy(value - offset) }
    }

    /** Moves the stack without a finger. A touch interrupts it. */
    internal fun settleTo(target: Float) {
        scope.launch { scrollable.scroll { springTo(target) } }
    }

    /** After a card closed, a pulled-down stack returns to rest if all of it then fits on the page. */
    internal fun onCollapse(key: CardKey, headerHeight: Float) {
        val closed = total - heightOf(key) + headerHeight
        if (offset > 0f && closed <= restLine - topInset) settleTo(0f)
    }

    /** A card that was removed or made smaller can leave the stack too low. */
    internal fun settleAfterChange() {
        if (scrollable.isScrollInProgress || dragged != null) return
        if (offset > maxOffset) settleTo(maxOffset)
    }

    internal fun showAll() = settleTo(0f)

    /** Puts the lower edge of a card on the rest line. */
    internal fun bringToRest(key: CardKey) {
        val place = places[key] ?: return
        settleTo(total - place.bottom)
    }

    // Reordering

    internal fun startDrag(key: CardKey, at: Offset) {
        draggedAt = boundsOf(key).topLeft
        grab = at - draggedAt
        finger = at
        newOrder = keys
        dragged = key
    }

    internal fun dragTo(at: Offset) {
        finger = at
        draggedAt = at - grab
        makeRoom()
    }

    /** Called every frame, so that the page also moves under a finger that rests near an edge. [step] is the way since the last frame. */
    internal fun scrollAtEdge(edge: Float, step: Float) {
        val move = when {
            finger.y < topInset + edge -> step
            finger.y > restLine - edge -> -step
            else -> return
        }
        offset = (offset + move).coerceIn(0f, max(offset, maxOffset))
        makeRoom()
    }

    private fun makeRoom() {
        val key = dragged ?: return
        // While the page has not yet drawn the last change, its places are those of the old order.
        if (keys != newOrder) return
        val place = placeOf(key)
        val from = keys.indexOf(key)
        val to = CardGrid.bestIndex(
            items, from, draggedAt.x - left + place.width / 2, draggedAt.y - stackTop() + place.height / 2, width, gap, caption, rowGap,
        )
        if (to == from) return
        val before = keys.associateWith { boundsOf(it).topLeft }
        val order = keys.toMutableList().apply { add(to, removeAt(from)) }
        val sorted = items.toMutableList().apply { add(to, removeAt(from)) }
        val next = CardGrid.arrange(sorted, width, gap, caption, rowGap)
        newOrder = order
        order.forEachIndexed { index, other ->
            if (other == key) return@forEachIndexed
            val target = Offset(left + next.places[index].x, stackTop(next.height) + next.places[index].y)
            val way = before.getValue(other) - target
            if (way != Offset.Zero) slideFrom(other, way)
        }
        keys = order
        items = sorted
        places = order.indices.associate { order[it] to next.places[it] }
        total = next.height
    }

    /** Lets the card go and returns the new order. */
    internal fun drop(): List<CardKey> {
        val key = dragged ?: return keys
        val order = newOrder ?: keys
        val from = draggedAt
        dragged = null
        slideFrom(key, from - Offset(left + placeOf(key).x, stackTop() + placeOf(key).y))
        return order
    }

    private fun slideFrom(key: CardKey, way: Offset) {
        // Undispatched: the shift has to be set before the next frame is drawn.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            slide(key).shift.snapTo(way)
            slide(key).shift.animateTo(Offset.Zero, Motion.settle())
        }
    }

    private companion object {
        /** Share of the first card's height that it can be pulled below its last position. */
        const val OVER_PULL = 0.85f
    }
}

@Composable
fun rememberCardStackState(): CardStackState {
    val scope = rememberCoroutineScope()
    val decay = rememberSplineBasedDecay<Float>()
    return remember(scope, decay) { CardStackState(scope, decay) }
}
