package com.fractions.launcher.feature.root.hosted

import android.content.res.Configuration
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fractions.launcher.R
import com.fractions.launcher.core.system.HostedWidgetApp
import com.fractions.launcher.core.system.WidgetHost
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.feature.root.CardSpan
import kotlinx.coroutines.delay

/**
 * Another app's widget as large as the room it gets. Its app draws everything, also the background. While it is not [inView], it is
 * hidden, so that a clock or an animation in it does not redraw a page that nobody sees. Only one of two copies may [tellSize].
 */
@Composable
fun HostedWidget(host: WidgetHost, widgetId: Int, span: CardSpan, inView: Boolean, tellSize: Boolean = true) {
    val version by remember(host, widgetId) { host.versionOf(widgetId) }.collectAsState()
    val look = LocalConfiguration.current.let { Triple(it.uiMode and Configuration.UI_MODE_NIGHT_MASK, it.densityDpi, it.fontScale) }
    val grayscale = LocalSettings.current.grayscaleWidgets
    val app by hostedApp(host, widgetId)
    if (app is HostedApp.Gone) {
        Box(Modifier.fillMaxSize().frosted(FractionsTheme.colors.card, Shapes.card), Alignment.Center) {
            Text(
                stringResource(R.string.root_hosted_gone), Modifier.padding(Space.x12),
                style = FractionsType.bodySmall, color = FractionsTheme.colors.title, textAlign = TextAlign.Center,
            )
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Rounded down, because a widget that is told of more room than it has gets cut off.
        val width = maxWidth.value.toInt()
        val height = maxHeight.value.toInt()
        LaunchedEffect(widgetId, width, height, span, tellSize) {
            if (!tellSize) return@LaunchedEffect
            // While the card is being resized, only the last size counts.
            delay(SIZE_DELAY_MS)
            host.setSize(widgetId, width, height, span.columns, span.rows)
        }
        // Another provider, dark mode or text size may need another layout, so the view is made again.
        key(version, look) {
            AndroidView(
                factory = { context -> host.createView(context, widgetId) ?: View(context) },
                modifier = Modifier.fillMaxSize(),
                onRelease = host::release,
                update = { view ->
                    WidgetHost.setGrayscale(view, grayscale)
                    view.visibility = if (inView) View.VISIBLE else View.INVISIBLE
                },
            )
        }
    }
}

private sealed interface HostedApp {
    data object Loading : HostedApp
    data object Gone : HostedApp
    data class Found(val app: HostedWidgetApp) : HostedApp
}

@Composable
private fun hostedApp(host: WidgetHost, widgetId: Int) = host.version.collectAsState().let { version ->
    produceState<HostedApp>(HostedApp.Loading, host, widgetId, version.value) {
        value = host.appOf(widgetId)?.let { HostedApp.Found(it) } ?: HostedApp.Gone
    }
}

/** The icon of the app behind a widget that is on the page. */
@Composable
fun HostedWidgetIcon(host: WidgetHost, widgetId: Int, size: Dp) {
    val app by hostedApp(host, widgetId)
    WidgetAppIcon((app as? HostedApp.Found)?.app ?: HostedWidgetApp("", null, null), size)
}

@Composable
fun WidgetAppIcon(app: HostedWidgetApp, size: Dp) {
    val key = app.key
    val icon = app.icon
    when {
        key != null -> AppIcon(key, app.label, FractionsTheme.colors.icon, size)
        icon != null -> Image(icon, null, Modifier.size(size))
        else -> Icon(FractionsIcons.Layers, null, Modifier.size(size), FractionsTheme.colors.icon)
    }
}

private const val SIZE_DELAY_MS = 120L
