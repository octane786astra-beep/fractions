package com.fractions.launcher.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.ConfirmContent
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.LocalOverlays
import com.fractions.launcher.core.ui.OverlayHost
import com.fractions.launcher.core.ui.OverlayState
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.statusBarHeight

internal object OnboardingSize {
    val Side = 32.dp
    val Top = 48.dp
    val Bottom = 40.dp
    val Segment = 3.dp
    val Logo = 88.dp
}

private const val WAVE_MILLIS = 9_000
private const val WAVES = 4
private const val WAVE_ALPHA = 0.16f

enum class OnboardingQuestion { OVERWRITE_DRAWERS, SKIP_HOME }

/** The first run. It is dark in every theme, and its sheets with it, which is why it has overlays of its own. */
@Composable
fun OnboardingContent(state: OnboardingUiState, actions: OnboardingActions, modifier: Modifier = Modifier, ask: OnboardingQuestion? = null) =
    FractionsTheme(ThemeMode.DARK) {
        val overlays = remember { OverlayState() }
        var question by remember { mutableStateOf(ask) }
        CompositionLocalProvider(LocalOverlays provides overlays) {
            Box(modifier.fillMaxSize().background(FractionsTheme.colors.sheet)) {
                AnimatedContent(
                    targetState = state.step,
                    transitionSpec = { fadeIn(Motion.screen()) togetherWith fadeOut(Motion.screen()) },
                    label = "step",
                ) { step -> Step(step, state, actions) { question = it } }
                if (state.isRepeated) {
                    FractionsIconButton(
                        FractionsIcons.Close, stringResource(R.string.close), actions::close,
                        Modifier.align(Alignment.TopEnd).padding(top = statusBarHeight() + Space.x8, end = Space.x8),
                    )
                }
                Questions(question, actions) { question = null }
                OverlayHost(overlays)
            }
        }
    }

@Composable
private fun Step(step: OnboardingStep, state: OnboardingUiState, actions: OnboardingActions, ask: (OnboardingQuestion) -> Unit) = when (step) {
    OnboardingStep.WELCOME -> Welcome(actions)
    OnboardingStep.GUESS -> Guess(state, actions)
    OnboardingStep.REVEAL -> Reveal(state, actions)
    OnboardingStep.APPS -> DistractingApps(state, actions)
    OnboardingStep.GOALS -> Goals(state, actions)
    OnboardingStep.BREAK -> AlmostThere(actions)
    OnboardingStep.WALLPAPER -> Wallpapers(state, actions)
    OnboardingStep.ICONS -> Icons(state, actions)
    OnboardingStep.CATEGORIES -> Categories(state, actions) {
        val replaces = state.settings.layoutCreated && state.categories.isNotEmpty()
        if (replaces) ask(OnboardingQuestion.OVERWRITE_DRAWERS) else actions.next()
    }
    OnboardingStep.HOME -> HomeApp(state, actions, onSkip = { ask(OnboardingQuestion.SKIP_HOME) })
}

@Composable
private fun Questions(question: OnboardingQuestion?, actions: OnboardingActions, onClose: () -> Unit) {
    // The last question stays while the sheet slides out.
    var last by remember { mutableStateOf(question) }
    if (question != null) last = question
    FractionsSheet(question != null, onClose) {
        when (last) {
            OnboardingQuestion.OVERWRITE_DRAWERS -> ConfirmContent(
                stringResource(R.string.onboarding_existing), stringResource(R.string.onboarding_existing_text),
                stringResource(R.string.onboarding_overwrite), stringResource(R.string.skip),
                onConfirm = {
                    onClose()
                    actions.overwriteDrawers()
                },
                onCancel = {
                    onClose()
                    actions.keepDrawers()
                },
            )
            OnboardingQuestion.SKIP_HOME -> ConfirmContent(
                stringResource(R.string.onboarding_sure), stringResource(R.string.onboarding_sure_text),
                stringResource(R.string.onboarding_try), stringResource(R.string.onboarding_later),
                onConfirm = {
                    onClose()
                    actions.askForHome()
                },
                onCancel = {
                    onClose()
                    actions.finish()
                },
            )
            null -> Unit
        }
    }
}

@Composable
private fun Welcome(actions: OnboardingActions) {
    val colors = FractionsTheme.colors
    Waves()
    Column(Modifier.fillMaxSize().padding(horizontal = OnboardingSize.Side), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Icon(painterResource(R.drawable.ic_logo), null, Modifier.size(OnboardingSize.Logo), colors.title)
        Spacer(Modifier.height(Space.x32))
        Text(stringResource(R.string.onboarding_welcome), style = FractionsType.cardTitle, color = colors.title)
        Text(
            stringResource(R.string.app_name), Modifier.padding(top = Space.x4).semantics { heading() },
            style = FractionsType.display, color = colors.title, textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.onboarding_welcome_text), Modifier.padding(top = Space.x16),
            style = FractionsType.bodySmall, color = colors.body, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        Buttons { FractionsButton(stringResource(R.string.onboarding_start), actions::next, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun AlmostThere(actions: OnboardingActions) {
    Waves()
    Column(Modifier.fillMaxSize().padding(horizontal = OnboardingSize.Side), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Heading(stringResource(R.string.onboarding_break), stringResource(R.string.onboarding_break_text))
        Spacer(Modifier.weight(1f))
        Buttons { FractionsButton(stringResource(R.string.continue_label), actions::next, Modifier.fillMaxWidth()) }
    }
}

/** Rings that grow slowly from the middle and fade out, like breathing. */
@Composable
private fun Waves() {
    val color = FractionsTheme.colors.title
    val time by rememberInfiniteTransition(label = "waves").animateFloat(0f, 1f, infiniteRepeatable(tween(WAVE_MILLIS, easing = LinearEasing)), label = "wave")
    Canvas(Modifier.fillMaxSize()) {
        repeat(WAVES) { index ->
            val grown = (time + index.toFloat() / WAVES) % 1f
            drawCircle(color, radius = size.height / 2 * grown, alpha = WAVE_ALPHA * (1 - grown), style = Stroke(Space.x32.toPx()))
        }
    }
}

/** The common look of the counted steps: progress, title, content, buttons. */
@Composable
internal fun StepFrame(
    step: OnboardingStep,
    title: String,
    text: String?,
    buttons: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(top = statusBarHeight() + OnboardingSize.Top), horizontalAlignment = Alignment.CenterHorizontally) {
        if (step in countedSteps) {
            Progress(countedSteps.indexOf(step))
            Spacer(Modifier.height(Space.x32))
        }
        Column(Modifier.padding(horizontal = OnboardingSize.Side), horizontalAlignment = Alignment.CenterHorizontally) { Heading(title, text) }
        Column(Modifier.weight(1f).fillMaxWidth().padding(vertical = Space.x24), content = content)
        Column(Modifier.padding(horizontal = OnboardingSize.Side)) { Buttons(buttons) }
    }
}

@Composable
private fun Heading(title: String, text: String?) {
    val colors = FractionsTheme.colors
    Text(title, Modifier.semantics { heading() }, style = FractionsType.largeTitle, color = colors.title, textAlign = TextAlign.Center)
    if (text != null) {
        Text(text, Modifier.padding(top = Space.x16), style = FractionsType.bodySmall, color = colors.body, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Buttons(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(bottom = OnboardingSize.Bottom + navigationBarHeight()), Arrangement.spacedBy(Space.x12), content = content)

@Composable
private fun Progress(current: Int) {
    val colors = FractionsTheme.colors
    val description = stringResource(R.string.onboarding_progress, current + 1, countedSteps.size)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OnboardingSize.Side).clearAndSetSemantics { contentDescription = description },
        Arrangement.spacedBy(Space.x6),
    ) {
        repeat(countedSteps.size) { index ->
            Box(Modifier.weight(1f).height(OnboardingSize.Segment).background(if (index <= current) colors.secondary else colors.sheetField, Shapes.pill))
        }
    }
}
