package com.fractions.launcher.core.ui.backdrop

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSimple
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.Glass

/** The area that the wallpaper covers. Frosted surfaces measure their position inside it. */
class BackdropHost {
    internal var coordinates: LayoutCoordinates? = null
}

val LocalBackdropHost = staticCompositionLocalOf { BackdropHost() }

/** Wrap the whole screen in this, so that [frosted] surfaces line up with the wallpaper. */
@Composable
fun BackdropArea(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val host = remember { BackdropHost() }
    CompositionLocalProvider(LocalBackdropHost provides host) {
        Box(modifier.fillMaxSize().onPlaced { host.coordinates = it }) { content() }
    }
}

/** The page background: the wallpaper, sharp and blurred on top of each other, or the plain colour of Focus and Sun. */
@Composable
fun BackdropBackground(blurAlpha: () -> Float, modifier: Modifier = Modifier) {
    val backdrop = LocalBackdrop.current
    val colors = FractionsTheme.colors
    Box(
        modifier.fillMaxSize().drawBehind {
            val sharp = backdrop.sharp
            if (colors.page != null || sharp == null) drawRect(colors.page ?: Color.Black)
            if (colors.page != null) return@drawBehind
            val target = IntSize(size.width.toInt(), size.height.toInt())
            val alpha = blurAlpha()
            // One full picture costs less than two, of which one is hidden.
            if (sharp != null && (alpha < 1f || backdrop.blurred == null)) drawImage(sharp, dstSize = target)
            if (alpha > 0f) backdrop.blurred?.let { drawImage(it, dstSize = target, alpha = alpha.coerceAtMost(1f), filterQuality = FilterQuality.Medium) }
        },
    )
}

/**
 * A translucent surface: the part of the blurred wallpaper behind it, then the colour of [glass].
 * With blur off, or in themes without wallpaper, it is the solid colour.
 */
@Composable
fun Modifier.frosted(glass: Glass, shape: Shape): Modifier {
    val blurred = LocalBackdrop.current.blurred
    val wallpaper = FractionsTheme.colors.usesWallpaper
    return this then if (wallpaper && blurred != null) {
        FrostedElement(LocalBackdropHost.current, blurred, glass.glass, shape)
    } else {
        FrostedElement(LocalBackdropHost.current, null, if (wallpaper) glass.solid else glass.glass, shape)
    }
}

private data class FrostedElement(val host: BackdropHost, val image: ImageBitmap?, val color: Color, val shape: Shape) : ModifierNodeElement<FrostedNode>() {
    override fun create() = FrostedNode(host, image, color, shape)
    override fun update(node: FrostedNode) {
        node.host = host
        node.image = image
        node.color = color
        node.shape = shape
        node.reset()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "frosted"
    }
}

private class FrostedNode(var host: BackdropHost, var image: ImageBitmap?, var color: Color, var shape: Shape) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var position = Offset.Zero
    private var root = IntSize.Zero
    private var outline: Outline? = null
    private val path = Path()
    private var outlineSize = Size.Unspecified

    private val matrix = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var shader: BitmapShader? = null
    private var shaded: ImageBitmap? = null

    fun reset() {
        outlineSize = Size.Unspecified
        invalidateDraw()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val rootCoordinates = host.coordinates?.takeIf { it.isAttached } ?: return
        val newPosition = rootCoordinates.localPositionOf(coordinates, Offset.Zero)
        if (newPosition != position || rootCoordinates.size != root) {
            position = newPosition
            root = rootCoordinates.size
            // Pages and rows beside the screen move along with a swipe. They are drawn again as soon as they come into view.
            val area = coordinates.size
            val visible = position.x < root.width && position.x + area.width > 0 && position.y < root.height && position.y + area.height > 0
            if (image != null && visible) invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        if (outlineSize != size) {
            outlineSize = size
            outline = shape.createOutline(size, layoutDirection, this).also {
                path.reset()
                path.addOutline(it)
            }
        }
        val source = image
        if (source != null && root != IntSize.Zero) drawWallpaper(source)
        outline?.let { drawOutline(it, color) }
        drawContent()
    }

    /**
     * The wallpaper is the paint of the shape, not a picture behind a clip. Every surface is drawn again in every frame of a scroll,
     * and clipping to round corners is what costs the graphics chip the most.
     */
    private fun ContentDrawScope.drawWallpaper(source: ImageBitmap) {
        if (shaded !== source) {
            shaded = source
            shader = BitmapShader(source.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        matrix.setScale(root.width / source.width.toFloat(), root.height / source.height.toFloat())
        matrix.postTranslate(-position.x, -position.y)
        shader?.setLocalMatrix(matrix)
        paint.shader = shader
        val canvas = drawContext.canvas.nativeCanvas
        val round = (outline as? Outline.Rounded)?.roundRect
        if (round != null && round.isSimple) {
            canvas.drawRoundRect(round.left, round.top, round.right, round.bottom, round.topLeftCornerRadius.x, round.topLeftCornerRadius.y, paint)
        } else {
            canvas.drawPath(path.asAndroidPath(), paint)
        }
    }
}
