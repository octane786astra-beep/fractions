package com.fractions.launcher.feature.tiles

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.ui.nav.ShellState
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The list of all apps that slides up over the drawers. */
@Stable
class AppDrawerState(open: Boolean = false) {
    /** True as soon as it is on its way to being open. */
    var isOpen by mutableStateOf(open)
        private set

    /** Share of the screen height between the list and its open place: 1 is closed, 0 is open. */
    var position by mutableFloatStateOf(if (open) 0f else 1f)
        private set

    /** How far the drawers have moved out of the way: 0 is in place, 1 is gone. */
    var lift by mutableFloatStateOf(if (open) 1f else 0f)
        private set

    /** Derived, so that readers hear only about the change and not about every step of the way. */
    val isVisible by derivedStateOf { position < 1f }

    internal var height = 1f
    internal var liftDistance = 1f
    private var animation: Job? = null

    /** [ShellState.homePresses] when the list last moved. */
    private var seenHome = 0

    internal fun dragBy(pixels: Float, shell: ShellState) {
        animation?.cancel()
        position = (position + pixels / height).coerceIn(0f, 1f)
        lift = ((1 - position) * height / liftDistance).coerceIn(0f, 1f)
        // The wallpaper is sharp again soon after the list starts to leave.
        shell.blur = min(shell.blur, (1 - position * BLUR_LOSS).coerceIn(0f, 1f))
    }

    internal fun moveTo(open: Boolean, scope: CoroutineScope, shell: ShellState) {
        animation?.cancel()
        isOpen = open
        seenHome = shell.homePresses
        animation = scope.launch {
            coroutineScope {
                launch {
                    if (!open) animate(shell.blur, 0f, animationSpec = Motion.blurOut()) { value, _ -> shell.blur = value }
                }
                launch {
                    animate(lift, if (open) 1f else 0f, animationSpec = if (open) Motion.drawerOpen() else Motion.titlesReturn()) { value, _ -> lift = value }
                }
                animate(position, if (open) 0f else 1f, animationSpec = if (open) Motion.drawerOpen() else Motion.drawerClose()) { value, _ -> position = value }
            }
            if (open) animate(shell.blur, 1f, animationSpec = Motion.blurIn()) { value, _ -> shell.blur = value }
        }
    }

    /** Lets go of the list. A quick flick decides by its direction, a slow release by the distance. */
    internal fun release(velocity: Float, flick: Float, scope: CoroutineScope, shell: ShellState) {
        val open = when {
            velocity < -flick -> true
            velocity > flick -> false
            isOpen -> position < RELEASE_SHARE
            else -> position < 1 - RELEASE_SHARE
        }
        moveTo(open, scope, shell)
    }

    /** Puts everything in its resting place at once, after the page was away. Home closes the list even then. */
    internal fun snap(shell: ShellState) {
        animation?.cancel()
        if (seenHome != shell.homePresses) isOpen = false
        seenHome = shell.homePresses
        position = if (isOpen) 0f else 1f
        lift = if (isOpen) 1f else 0f
        shell.blur = if (isOpen) 1f else 0f
    }

    private companion object {
        const val RELEASE_SHARE = 0.15f
        const val BLUR_LOSS = 8f
    }
}

/** Pulling the drawers down past their end. The page follows at half the finger's distance. */
@Stable
class PullState {
    /** Distance of the finger in pixels. */
    var distance by mutableFloatStateOf(0f)
        private set
    val offset: Float get() = distance / 2

    /** True while the finger is down. */
    internal var isHeld by mutableStateOf(false)
        private set

    /** Set when "pull and hold" has already run, so that the release does nothing more. */
    internal var isUsed = false
    private var animation: Job? = null

    /** Returns the part of [pixels] that was used. */
    internal fun dragBy(pixels: Float): Float {
        animation?.cancel()
        isHeld = true
        val before = distance
        if (before == 0f) isUsed = false
        distance = max(0f, distance + pixels)
        return distance - before
    }

    /** Returns true when the pull was long enough to count. */
    internal fun release(threshold: Float, scope: CoroutineScope): Boolean {
        val counts = distance > threshold && !isUsed
        isUsed = false
        isHeld = false
        animation?.cancel()
        animation = scope.launch { animate(distance, 0f, animationSpec = Motion.settle()) { value, _ -> distance = value } }
        return counts
    }
}

/** On the drawers: up past the end opens the app drawer, down past the start pulls. */
internal class DrawersScroll(
    private val appDrawer: AppDrawerState,
    private val pull: PullState,
    private val shell: ShellState,
    private val scope: CoroutineScope,
    private val flick: Float,
    private val threshold: Float,
    private val onPullAndRelease: () -> Unit,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        // What has already moved goes back first.
        return when {
            appDrawer.isVisible && available.y > 0 -> {
                appDrawer.dragBy(available.y, shell)
                Offset(0f, available.y)
            }
            pull.distance > 0 && available.y < 0 -> Offset(0f, pull.dragBy(available.y))
            else -> Offset.Zero
        }
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        if (available.y < 0) appDrawer.dragBy(available.y, shell) else pull.dragBy(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity = when {
        appDrawer.isVisible -> {
            appDrawer.release(available.y, flick, scope, shell)
            available
        }
        pull.distance > 0 -> {
            if (pull.release(threshold, scope)) onPullAndRelease()
            available
        }
        else -> Velocity.Zero
    }
}

/** On the app drawer: down past the start moves the whole list down. */
internal class AppDrawerScroll(
    private val appDrawer: AppDrawerState,
    private val shell: ShellState,
    private val scope: CoroutineScope,
    private val flick: Float,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || appDrawer.position == 0f || available.y >= 0) return Offset.Zero
        appDrawer.dragBy(available.y, shell)
        return Offset(0f, available.y)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0) return Offset.Zero
        appDrawer.dragBy(available.y, shell)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (appDrawer.position == 0f) return Velocity.Zero
        appDrawer.release(available.y, flick, scope, shell)
        return available
    }
}
