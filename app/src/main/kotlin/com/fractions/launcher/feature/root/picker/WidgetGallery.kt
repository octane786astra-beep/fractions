package com.fractions.launcher.feature.root.picker

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fractions.launcher.R
import com.fractions.launcher.core.system.HostableWidget
import com.fractions.launcher.core.system.HostedWidgetApp
import com.fractions.launcher.core.system.WidgetHost
import com.fractions.launcher.core.system.WidgetPreview
import com.fractions.launcher.core.theme.FractionsColors
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.feature.root.CardGrid
import com.fractions.launcher.feature.root.CardSpan
import com.fractions.launcher.feature.root.CardType
import com.fractions.launcher.feature.root.RootLimits
import com.fractions.launcher.feature.root.WidgetLine
import com.fractions.launcher.feature.root.firstSpan
import com.fractions.launcher.feature.root.hosted.WidgetAppIcon
import com.fractions.launcher.feature.root.pageCell
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private object GallerySize {
    /** Share of the screen's height. */
    const val HEIGHT = 0.74f
    /** Width of a page as a share of the screen's width. */
    const val PAGE = 0.8f
    const val SHRINK = 0.15f
    const val FADE = 0.5f
    val handle = DpSize(64.dp, 4.dp)
    val titleTop = 31.dp
    val countTop = 16.5.dp
    val pagerTop = 36.dp
    val dot = 8.dp
    val dotGap = 4.dp
    val bottom = 33.dp
    val iconPage = 180.dp
    const val MAX_DOTS = 20
}

/** The sheet with the widgets of one app, one per page. A tap on the page in the middle adds it, one at the side brings that page here. */
@Composable
fun WidgetGallerySheet(
    source: WidgetSource?,
    loadPreview: suspend (HostableWidget) -> WidgetPreview?,
    onAddOwn: (CardType) -> Unit,
    onAddHosted: (HostableWidget) -> Unit,
    onDismiss: () -> Unit,
    startPage: Int = 0,
) {
    val colors = FractionsTheme.colors
    // While the sheet slides out, it still shows the app that was open.
    var last by remember { mutableStateOf(source) }
    if (source != null) last = source
    PickerSheet(
        visible = source != null,
        onDismiss = onDismiss,
        area = Modifier.fillMaxHeight(GallerySize.HEIGHT),
        shape = Shapes.picker,
        handle = colors.secondary,
        handleSize = GallerySize.handle,
        handleTop = Space.x16,
    ) {
        when (val shown = last) {
            null -> Unit
            WidgetSource.Own -> {
                val pager = rememberPagerState(startPage) { CardType.Own.size }
                Gallery(stringResource(R.string.root_picker_own), pager, { stringResource(CardType.Own[it].title) }, { onAddOwn(CardType.Own[it]) }) {
                    OwnPreview(CardType.Own[it])
                }
            }
            is WidgetSource.App -> key(shown) {
                val widgets = shown.app.widgets
                val app = HostedWidgetApp(shown.app.label, shown.app.key, shown.app.icon)
                val cell = pageCell(LocalConfiguration.current.screenWidthDp.toFloat())
                fun spanOf(page: Int) = widgets[page].shape?.firstSpan(cell, RootLimits.GAP_DP, WidgetLine.space.value)
                Gallery(
                    shown.app.label, rememberPagerState { widgets.size }, { widgets[it].label }, { onAddHosted(widgets[it]) },
                    sizeOf = { page -> spanOf(page)?.let { stringResource(R.string.root_span, it.columns, it.rows) } },
                    onCard = false,
                ) { page ->
                    val span = spanOf(page) ?: CardSpan(CardGrid.COLUMNS, 2)
                    val size = DpSize(CardGrid.length(span.columns, cell, RootLimits.GAP_DP).dp, CardGrid.length(span.rows, cell, WidgetLine.space.value).dp)
                    HostedPreview(widgets[page], app, size, loadPreview)
                }
            }
        }
    }
}

@Composable
private fun Gallery(
    title: String,
    pager: PagerState,
    nameOf: @Composable (Int) -> String,
    onAdd: (Int) -> Unit,
    sizeOf: @Composable (Int) -> String? = { null },
    /** Our own widgets lie on a card. Those of other apps show their own shape. */
    onCard: Boolean = true,
    preview: @Composable (Int) -> Unit,
) {
    val colors = FractionsTheme.colors
    val fill = previewFill(colors)
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            title, Modifier.padding(top = GallerySize.titleTop).padding(horizontal = Space.x24).semantics { heading() },
            style = FractionsType.display, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            pluralStringResource(R.plurals.root_picker_count, pager.pageCount, pager.pageCount), Modifier.padding(top = GallerySize.countTop),
            style = FractionsType.smallStrong, color = colors.title,
        )
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(top = GallerySize.pagerTop)) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = maxWidth * ((1f - GallerySize.PAGE) / 2)),
                beyondViewportPageCount = 1,
            ) { page ->
                val add = stringResource(R.string.root_picker_add, nameOf(page))
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val distance = abs(pager.currentPage + pager.currentPageOffsetFraction - page).coerceIn(0f, 1f)
                        scaleX = 1f - GallerySize.SHRINK * distance
                        scaleY = scaleX
                        alpha = 1f - GallerySize.FADE * distance
                    },
                    Alignment.Center,
                ) {
                    Box(if (onCard) Modifier.fillMaxWidth().clip(Shapes.card).background(fill) else Modifier) {
                        Box(if (onCard) Modifier.fillMaxWidth().padding(Space.x8).clearAndSetSemantics {} else Modifier.clearAndSetSemantics {}) { preview(page) }
                        // Lies over the preview, so that none of its buttons can be used.
                        Box(
                            Modifier.matchParentSize().clickable(role = Role.Button) {
                                if (page == pager.currentPage) onAdd(page) else scope.launch { pager.animateScrollToPage(page) }
                            }
                                .semantics { contentDescription = add },
                        )
                    }
                }
            }
        }
        Text(
            nameOf(pager.currentPage), Modifier.padding(horizontal = Space.x24),
            style = FractionsType.bodySmall, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        sizeOf(pager.currentPage)?.let { Text(it, Modifier.padding(top = Space.x4), style = FractionsType.smallStrong, color = colors.description, maxLines = 1) }
        FractionsButton(stringResource(R.string.root_picker_add_button), { onAdd(pager.currentPage) }, Modifier.padding(top = Space.x16))
        Box(
            Modifier.padding(top = Space.x16, bottom = GallerySize.bottom + navigationBarHeight()).height(GallerySize.dot),
            Alignment.Center,
        ) { Dots(pager.currentPage, pager.pageCount) }
    }
}

@Composable
private fun Dots(current: Int, count: Int) {
    val colors = FractionsTheme.colors
    if (count > GallerySize.MAX_DOTS) {
        Text(stringResource(R.string.root_picker_page, current + 1, count), style = FractionsType.captionStrong, color = colors.title)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(GallerySize.dotGap)) {
        repeat(count) { index ->
            Box(Modifier.size(GallerySize.dot).background(if (index == current) colors.title else colors.title.copy(alpha = 0.45f), CircleShape))
        }
    }
}

/** The solid colour of a card on the sheet. The page's own card colour is made for the wallpaper and would hardly show here. */
private fun previewFill(colors: FractionsColors): Color = when (colors.mode) {
    ThemeMode.DARK, ThemeMode.LIGHT -> colors.title.copy(alpha = 0.24f)
    ThemeMode.FOCUS -> colors.cardContentFill
    ThemeMode.SUN -> colors.card.solid
}

private class LoadedPreview(val preview: WidgetPreview?)

/** The widget as its app shows it, in the shape it will have on the page. The app's icon when it has no preview. */
@Composable
private fun HostedPreview(widget: HostableWidget, app: HostedWidgetApp, size: DpSize, load: suspend (HostableWidget) -> WidgetPreview?) {
    val loaded by produceState<LoadedPreview?>(null, widget) { value = LoadedPreview(load(widget)) }
    val grayscale = LocalSettings.current.grayscaleWidgets
    Box(Modifier.shrinkToFit(size), Alignment.Center, propagateMinConstraints = true) {
        when (val preview = loaded?.preview) {
            is WidgetPreview.Picture -> {
                val filter = remember(grayscale) {
                    if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
                }
                Image(preview.image, null, contentScale = ContentScale.Fit, colorFilter = filter)
            }
            is WidgetPreview.Views -> AndroidView(preview.create, update = { WidgetHost.setGrayscale(it, grayscale) })
            null -> Column(
                Modifier.background(previewFill(FractionsTheme.colors), Shapes.card),
                Arrangement.Center,
                Alignment.CenterHorizontally,
            ) {
                if (loaded != null) WidgetAppIcon(app, Space.x48)
            }
        }
    }
}

/** Gives the content exactly [size] and then draws it smaller if there is less room, so that a widget chooses the layout it will really have. */
private fun Modifier.shrinkToFit(size: DpSize) = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints.fixed(size.width.roundToPx(), size.height.roundToPx()))
    val scale = minOf(1f, constraints.maxWidth / placeable.width.toFloat(), constraints.maxHeight / placeable.height.toFloat())
    layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}
