package com.fractions.launcher.feature.usage

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.system.LimitAction
import com.fractions.launcher.core.system.LimitAlert
import com.fractions.launcher.core.system.LimitSheetContent
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.fullMotion
import com.fractions.launcher.core.ui.plainClickable
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

private object LimitSize {
    val Bottom = 60.dp
    val AboveButtons = 26.dp
}

class UsageLimitSheet @Inject constructor() : LimitSheetContent {
    @Composable
    override fun Content(alert: LimitAlert, visible: Boolean, onAction: (LimitAction) -> Unit, onHidden: () -> Unit) =
        LimitSheet(alert, visible, onAction, onHidden)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class UsageModule {
    @Binds abstract fun limitSheet(impl: UsageLimitSheet): LimitSheetContent
}

/** Covers the app below, which takes no touches while this is open. Not a FractionsSheet: that one needs an activity and can be dragged away. */
@Composable
fun LimitSheet(alert: LimitAlert, visible: Boolean, onAction: (LimitAction) -> Unit, onHidden: () -> Unit) {
    val colors = FractionsTheme.colors
    val preview = LocalInspectionMode.current
    val progress = remember { Animatable(if (preview) 1f else 0f) }
    val hidden by rememberUpdatedState(onHidden)
    var height by remember { mutableIntStateOf(0) }
    LaunchedEffect(visible) {
        if (visible) {
            progress.animateTo(1f, Motion.sheet())
        } else {
            progress.animateTo(0f, Motion.menuSlide())
            hidden()
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().fullMotion().graphicsLayer { alpha = progress.value }.background(colors.sheetScrim)
                // Before the limit a tap outside means "Continue". At the limit the choice has to be made.
                .plainClickable { if (alert.minutesLeft != null) onAction(LimitAction.CONTINUE) },
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { height = it.height }
                .fullMotion().graphicsLayer {
                    translationY = (1 - progress.value) * height
                    alpha = if (height == 0 && !preview) 0f else 1f
                }
                .plainClickable {}
                .clip(Shapes.sheet).background(colors.sheet)
                .padding(start = Dimens.sheetSide, end = Dimens.sheetSide, top = Space.x12, bottom = LimitSize.Bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(Dimens.sheetHandleWidth, Dimens.sheetHandleHeight).background(colors.sheetHandle, Shapes.pill))
            Spacer(Modifier.height(Space.x28))
            LimitChoices(alert, onAction)
        }
    }
}

@Composable
private fun ColumnScope.LimitChoices(alert: LimitAlert, onAction: (LimitAction) -> Unit) {
    val colors = FractionsTheme.colors
    val left = alert.minutesLeft
    Text(
        stringResource(if (left == null) R.string.usage_breath else R.string.usage_almost), Modifier.semantics { heading() },
        style = FractionsType.sheetTitle, color = colors.title, textAlign = TextAlign.Center,
    )
    Text(
        if (left == null) stringResource(R.string.usage_reached_text, alert.label) else stringResource(R.string.usage_warning_text, left, alert.label),
        Modifier.padding(top = Space.x16),
        style = FractionsType.bodySmall, color = colors.description, textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(LimitSize.AboveButtons))
    FractionsButton(stringResource(R.string.usage_return_home), { onAction(LimitAction.GO_HOME) }, Modifier.fillMaxWidth())
    Spacer(Modifier.height(Space.x16))
    if (left == null) {
        FractionsButton(stringResource(R.string.usage_snooze), { onAction(LimitAction.SNOOZE) }, Modifier.fillMaxWidth(), filled = false)
    } else {
        FractionsButton(stringResource(R.string.continue_label), { onAction(LimitAction.CONTINUE) }, Modifier.fillMaxWidth(), filled = false)
        Text(
            stringResource(R.string.usage_stop_reminders),
            Modifier.padding(top = Space.x12).clip(Shapes.pill)
                .clickable(role = Role.Button) { onAction(LimitAction.STOP_REMINDERS) }
                .heightIn(min = Space.x48).padding(horizontal = Space.x16).wrapContentSize(),
            style = FractionsType.bodyMedium, color = colors.title,
        )
    }
}
