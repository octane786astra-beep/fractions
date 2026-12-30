package com.fractions.launcher.feature.root.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.fractions.launcher.feature.root.CardType
import com.fractions.launcher.feature.root.hosted.WidgetSetupActivity
import com.fractions.launcher.feature.root.weather.WeatherViewModel

@Composable
fun AddWidgetContent(
    visible: Boolean,
    onDismiss: () -> Unit,
    model: AddWidgetViewModel = hiltViewModel(),
    weather: WeatherViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    var opened by remember { mutableStateOf<WidgetSource?>(null) }
    LaunchedEffect(visible) { if (visible) model.keepUpToDate() else opened = null }
    WidgetListSheet(visible, model.apps, { opened = it }, onDismiss, covered = opened != null)
    WidgetGallerySheet(
        source = opened.takeIf { visible },
        loadPreview = model::preview,
        onAddOwn = { type ->
            model.add(type)
            if (type == CardType.WEATHER) weather.openPickerIfNeeded()
            onDismiss()
        },
        onAddHosted = { widget ->
            // A second tap while the sheet slides out would start a second setup.
            if (opened == null) return@WidgetGallerySheet
            opened = null
            context.startActivity(WidgetSetupActivity.intent(context, widget))
            onDismiss()
        },
        onDismiss = { opened = null },
    )
}
