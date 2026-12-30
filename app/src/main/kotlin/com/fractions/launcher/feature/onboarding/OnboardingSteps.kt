package com.fractions.launcher.feature.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.tiles.title
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.BuiltInWallpaper
import com.fractions.launcher.core.system.rememberThumbnail
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSwitch
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.TimeWheels
import com.fractions.launcher.core.ui.WheelLabels
import com.fractions.launcher.core.ui.icons.FractionsIcons
import kotlinx.coroutines.flow.drop

private object StepSize {
    val AppIcon = 28.dp
    val LargeAppIcon = 40.dp
    val AppCell = 72.dp
    val Radio = 22.dp
    val Bar = 64.dp
    val ShortestBar = 6.dp
    val WallpaperRadius = 20.dp
    val PhoneRadius = 24.dp
    val Border = 2.dp
    val HintWidth = 140.dp
}

/** Width to height of a phone screen, for the wallpaper cards and the small phone. */
private const val SCREEN_RATIO = 0.48f
private const val WALLPAPER_ROUNDS = 100
private const val APPS_SHOWN = 12
private const val APPS_PER_ROW = 4
private const val SHOWN_DRAWERS = 6

@Composable
internal fun Guess(state: OnboardingUiState, actions: OnboardingActions) = StepFrame(
    OnboardingStep.GUESS, stringResource(R.string.onboarding_guess), stringResource(R.string.onboarding_guess_text),
    buttons = { FractionsButton(stringResource(R.string.continue_label), actions::next, Modifier.fillMaxWidth()) },
) {
    Spacer(Modifier.weight(1f))
    TimeWheels(state.settings.guessedMinutes, actions::setGuess, wheelLabels(), MAX_GUESS_HOURS, minuteSteps)
    Spacer(Modifier.weight(1f))
}

@Composable
internal fun Reveal(state: OnboardingUiState, actions: OnboardingActions) {
    val guess = state.settings.guessedMinutes
    val time = state.screenTime
    val actual = (time as? ScreenTime.Average)?.minutes
    val title = when (time) {
        ScreenTime.NoAccess, ScreenTime.Loading -> R.string.onboarding_check
        ScreenTime.NoData -> R.string.onboarding_no_data
        is ScreenTime.Average -> when (guessResult(guess, time.minutes)) {
            GuessResult.CLOSE -> R.string.onboarding_nailed
            GuessResult.LOWER -> R.string.onboarding_lower
            GuessResult.HIGHER -> R.string.onboarding_higher
        }
    }
    val text = when (time) {
        ScreenTime.NoAccess -> stringResource(R.string.onboarding_check_text)
        ScreenTime.Loading -> stringResource(R.string.onboarding_check_loading)
        ScreenTime.NoData -> stringResource(R.string.onboarding_no_data_text)
        is ScreenTime.Average -> stringResource(R.string.onboarding_actual_text, timeText(time.minutes))
    }
    StepFrame(
        OnboardingStep.REVEAL, stringResource(title), text,
        buttons = {
            if (time == ScreenTime.NoAccess) {
                FractionsButton(stringResource(R.string.onboarding_grant), { actions.request(AppPermission.USAGE_ACCESS) }, Modifier.fillMaxWidth())
                FractionsButton(stringResource(R.string.onboarding_skip), actions::next, Modifier.fillMaxWidth(), filled = false)
            } else {
                FractionsButton(stringResource(R.string.continue_label), actions::next, Modifier.fillMaxWidth())
            }
        },
    ) {
        val highest = maxOf(guess, actual ?: 0, 1)
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = OnboardingSize.Side),
            Arrangement.spacedBy(Space.x48, Alignment.CenterHorizontally), Alignment.Bottom,
        ) {
            Bar(stringResource(R.string.onboarding_your_guess), timeText(guess), guess.toFloat() / highest, isStrong = false)
            Bar(
                stringResource(R.string.onboarding_actual), actual?.let { timeText(it) } ?: stringResource(R.string.onboarding_unknown),
                (actual ?: 0).toFloat() / highest, isStrong = true,
            )
        }
        val days = actual?.let(::daysPerYear) ?: 0
        if (days > 0) {
            Text(
                pluralStringResource(R.plurals.onboarding_days, days, days),
                Modifier.fillMaxWidth().padding(start = OnboardingSize.Side, end = OnboardingSize.Side, top = Space.x24),
                style = FractionsType.bodySmall, color = FractionsTheme.colors.body, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Bar(name: String, value: String, share: Float, isStrong: Boolean) {
    val colors = FractionsTheme.colors
    Column(Modifier.fillMaxHeight(), Arrangement.spacedBy(Space.x8), Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.weight(1f), Alignment.BottomCenter) {
            // The value stands on top of its bar, so the tallest bar leaves room for it.
            val room = maxHeight - Space.x32
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, Modifier.padding(bottom = Space.x8), style = FractionsType.itemTitle, color = colors.title, maxLines = 1)
                Box(
                    Modifier.size(StepSize.Bar, (room * share).coerceAtLeast(StepSize.ShortestBar))
                        .background(if (isStrong) colors.button else colors.sheetField, Shapes.medium),
                )
            }
        }
        Text(name, style = FractionsType.bodySmall, color = colors.description)
    }
}

@Composable
internal fun DistractingApps(state: OnboardingUiState, actions: OnboardingActions) {
    val chosen = state.distractingApps.map { it.packageName }
    StepFrame(
        OnboardingStep.APPS, stringResource(R.string.onboarding_apps), stringResource(R.string.onboarding_apps_text),
        buttons = {
            if (chosen.isEmpty()) {
                FractionsButton(stringResource(R.string.onboarding_skip), actions::next, Modifier.fillMaxWidth(), filled = false)
            } else {
                FractionsButton(stringResource(R.string.continue_label), actions::next, Modifier.fillMaxWidth())
            }
        },
    ) {
        val suggested = state.suggested
        val others = remember(state.apps, suggested) { state.apps.orEmpty() - suggested.toSet() }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = OnboardingSize.Side),
            verticalArrangement = Arrangement.spacedBy(Space.x8),
        ) {
            if (suggested.isNotEmpty()) item(key = "suggested") { GroupTitle(stringResource(R.string.onboarding_apps_suggested)) }
            items(suggested, key = { it.packageName }) { app -> AppChoice(app, app.packageName in chosen) { actions.toggleApp(app.packageName) } }
            if (others.isNotEmpty()) item(key = "yours") { GroupTitle(stringResource(R.string.onboarding_apps_yours)) }
            items(others, key = { it.packageName }) { app -> AppChoice(app, app.packageName in chosen) { actions.toggleApp(app.packageName) } }
        }
    }
}

@Composable
private fun GroupTitle(text: String) = Text(
    text, Modifier.padding(top = Space.x12, bottom = Space.x4).semantics { heading() },
    style = FractionsType.labelStrong, color = FractionsTheme.colors.title,
)

@Composable
private fun AppChoice(app: AppInfo, chosen: Boolean, onToggle: () -> Unit) =
    Choice(app.label, chosen, onToggle) { AppIcon(app.key, app.label, FractionsTheme.colors.title, StepSize.AppIcon) }

@Composable
private fun Choice(label: String, chosen: Boolean, onToggle: () -> Unit, icon: @Composable (() -> Unit)? = null) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(Shapes.inner).background(colors.surface2.solid)
            .toggleable(value = chosen, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = Space.x48).padding(horizontal = Space.x16, vertical = Space.x12),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        icon?.invoke()
        Text(label, Modifier.weight(1f), style = FractionsType.body, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier.size(StepSize.Radio).border(Dimens.switchStroke, colors.title, CircleShape)
                .then(if (chosen) Modifier.background(colors.button, CircleShape) else Modifier),
            Alignment.Center,
        ) { if (chosen) Icon(FractionsIcons.Check, null, Modifier.size(Space.x14), colors.onButton) }
    }
}

@Composable
internal fun Goals(state: OnboardingUiState, actions: OnboardingActions) = StepFrame(
    OnboardingStep.GOALS, stringResource(R.string.onboarding_goals), stringResource(R.string.onboarding_goals_text),
    buttons = {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
            FractionsButton(stringResource(R.string.back), actions::back, Modifier.weight(1f), filled = false)
            FractionsButton(stringResource(R.string.next), actions::next, Modifier.weight(1f))
        }
    },
) {
    var openApp by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = OnboardingSize.Side),
        Arrangement.spacedBy(Space.x8),
    ) {
        state.distractingApps.forEach { app ->
            val isOpen = openApp == app.packageName
            GoalCard(app, state.goals[app.packageName] ?: 0, isOpen, { openApp = if (isOpen) null else app.packageName }) { actions.setGoal(app.packageName, it) }
        }
        val missing = setOf(AppPermission.USAGE_ACCESS, AppPermission.OVERLAY) - state.granted
        if (missing.isNotEmpty()) {
            Text(
                stringResource(R.string.onboarding_goals_permissions), Modifier.padding(top = Space.x16),
                style = FractionsType.bodySmall, color = FractionsTheme.colors.description,
            )
            PermissionSwitch(R.string.onboarding_usage_title, R.string.onboarding_usage_text, AppPermission.USAGE_ACCESS, state.granted, actions)
            PermissionSwitch(R.string.onboarding_overlay_title, R.string.onboarding_overlay_text, AppPermission.OVERLAY, state.granted, actions)
        }
    }
}

@Composable
private fun GoalCard(app: AppInfo, minutes: Int, isOpen: Boolean, onClick: () -> Unit, onChange: (Int) -> Unit) {
    val colors = FractionsTheme.colors
    Column(Modifier.fillMaxWidth().clip(Shapes.inner).background(colors.surface2.solid)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(Space.x16),
            Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
        ) {
            AppIcon(app.key, app.label, colors.title, StepSize.AppIcon)
            Text(app.label, Modifier.weight(1f), style = FractionsType.body, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (minutes == 0) stringResource(R.string.onboarding_goals_none) else timeText(minutes),
                style = FractionsType.bodyMedium, color = if (minutes == 0) colors.description else colors.title,
            )
            Icon(if (isOpen) FractionsIcons.ChevronUp else FractionsIcons.ChevronDown, null, Modifier.size(Dimens.iconSmall), colors.icon)
        }
        if (isOpen) TimeWheels(minutes, onChange, wheelLabels(), MAX_GOAL_HOURS, minuteSteps, Modifier.padding(bottom = Space.x16))
    }
}

@Composable
private fun PermissionSwitch(title: Int, text: Int, permission: AppPermission, granted: Set<AppPermission>, actions: OnboardingActions) =
    SwitchRow(stringResource(title), stringResource(text), permission in granted) { actions.request(permission) }

@Composable
private fun SwitchRow(title: String, text: String?, checked: Boolean, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(Shapes.medium).toggleable(value = checked, role = Role.Switch, onValueChange = { onClick() })
            .heightIn(min = Space.x48).padding(vertical = Space.x8),
        Arrangement.spacedBy(Space.x16), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x4)) {
            Text(title, style = FractionsType.settingsEntry, color = colors.title)
            if (text != null) Text(text, style = FractionsType.bodySmall, color = colors.description)
        }
        FractionsSwitch(checked, Modifier.clearAndSetSemantics {})
    }
}

/** The one in the middle is used. A picture of the user's own stays until another card is chosen. */
@Composable
internal fun Wallpapers(state: OnboardingUiState, actions: OnboardingActions) = StepFrame(
    OnboardingStep.WALLPAPER, stringResource(R.string.onboarding_wallpaper), stringResource(R.string.onboarding_wallpaper_text),
    buttons = { FractionsButton(stringResource(R.string.continue_label), actions::next, Modifier.fillMaxWidth()) },
) {
    val wallpapers = BuiltInWallpaper.entries
    val current = state.settings.wallpaper
    val latest by rememberUpdatedState(actions)
    val choose = { wallpaper: BuiltInWallpaper -> latest.change { it.copy(wallpaper = wallpaper.id) } }
    val pager = rememberPagerState(wallpapers.size * (WALLPAPER_ROUNDS / 2) + BuiltInWallpaper.of(current).ordinal) { wallpapers.size * WALLPAPER_ROUNDS }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.drop(1).collect { choose(wallpapers[it % wallpapers.size]) } }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val cardWidth = ((maxHeight - Space.x32) * SCREEN_RATIO).coerceAtMost(maxWidth * 0.7f)
        HorizontalPager(
            pager, Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = (maxWidth - cardWidth) / 2),
            pageSize = PageSize.Fixed(cardWidth), pageSpacing = Space.x20,
        ) { page ->
            val wallpaper = wallpapers[page % wallpapers.size]
            val name = stringResource(wallpaper.title)
            Column(Modifier.fillMaxHeight(), Arrangement.spacedBy(Space.x12, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Text(name, style = FractionsType.smallStrong, color = FractionsTheme.colors.title)
                val shape = RoundedCornerShape(StepSize.WallpaperRadius)
                Box(
                    Modifier.fillMaxWidth().aspectRatio(SCREEN_RATIO).clip(shape).background(FractionsTheme.colors.sheetField)
                        .clickable(role = Role.Button) { choose(wallpaper) }.semantics { contentDescription = name },
                ) {
                    WallpaperImage(wallpaper, state.settings)
                    if (wallpaper.id == current) Box(Modifier.fillMaxSize().border(StepSize.Border, FractionsTheme.colors.title, shape))
                }
            }
        }
    }
}

@Composable
private fun WallpaperImage(wallpaper: BuiltInWallpaper, settings: Settings) {
    val image = rememberThumbnail(if (settings.theme == ThemeMode.LIGHT) wallpaper.light else wallpaper.dark)
    if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

@Composable
internal fun Icons(state: OnboardingUiState, actions: OnboardingActions) = StepFrame(
    OnboardingStep.ICONS, stringResource(R.string.onboarding_icons), stringResource(R.string.onboarding_icons_text),
    buttons = { FractionsButton(stringResource(R.string.continue_label), actions::next, Modifier.fillMaxWidth()) },
) {
    val usesPlainIcons = state.settings.iconPack == Settings.ICONS_PLAIN
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = OnboardingSize.Side),
        Arrangement.spacedBy(Space.x24, Alignment.CenterVertically),
    ) {
        // Shows the choice at once, without waiting for the settings around this screen.
        CompositionLocalProvider(LocalSettings provides state.settings) {
            state.apps.orEmpty().take(APPS_SHOWN).chunked(APPS_PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { app -> SampleApp(app) }
                    repeat(APPS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        SwitchRow(stringResource(R.string.onboarding_icons_apply), null, usesPlainIcons) {
            actions.change { it.copy(iconPack = if (it.iconPack == Settings.ICONS_PLAIN) Settings.ICONS_SYSTEM else Settings.ICONS_PLAIN) }
        }
    }
}

@Composable
private fun RowScope.SampleApp(app: AppInfo) {
    val color = FractionsTheme.colors.title
    Column(Modifier.weight(1f).height(StepSize.AppCell).padding(horizontal = Space.x4), Arrangement.spacedBy(Space.x10), Alignment.CenterHorizontally) {
        AppIcon(app.key, app.label, color, StepSize.LargeAppIcon)
        Text(app.label, style = FractionsType.small, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun Categories(state: OnboardingUiState, actions: OnboardingActions, onContinue: () -> Unit) = StepFrame(
    OnboardingStep.CATEGORIES, stringResource(R.string.onboarding_categories), stringResource(R.string.onboarding_categories_text),
    buttons = { FractionsButton(stringResource(R.string.continue_label), onContinue, Modifier.fillMaxWidth()) },
) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = OnboardingSize.Side),
        Arrangement.spacedBy(Space.x8),
    ) {
        AppCategory.entries.forEach { category ->
            Choice(stringResource(category.title), category in state.categories, { actions.toggleCategory(category) })
        }
    }
}

@Composable
internal fun HomeApp(state: OnboardingUiState, actions: OnboardingActions, onSkip: () -> Unit) = StepFrame(
    OnboardingStep.HOME, stringResource(R.string.onboarding_home),
    stringResource(if (state.isDefaultHome) R.string.onboarding_home_ready else R.string.onboarding_home_text),
    buttons = {
        if (state.isDefaultHome) {
            FractionsButton(stringResource(R.string.done), actions::finish, Modifier.fillMaxWidth())
        } else {
            FractionsButton(stringResource(R.string.onboarding_make_default), actions::askForHome, Modifier.fillMaxWidth())
            FractionsButton(stringResource(R.string.onboarding_skip), onSkip, Modifier.fillMaxWidth(), filled = false)
        }
    },
) {
    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { SmallPhone(state) }
}

/** What the home screen will look like, with the chosen wallpaper and drawers. */
@Composable
private fun SmallPhone(state: OnboardingUiState) {
    val colors = FractionsTheme.colors
    val shape = RoundedCornerShape(StepSize.PhoneRadius)
    val drawers = state.categories.sorted().ifEmpty { AppCategory.entries }
    Box(Modifier.fillMaxHeight().aspectRatio(SCREEN_RATIO).clip(shape).background(colors.panel).border(StepSize.Border, colors.sheetField, shape)) {
        PhoneWallpaper(state.settings)
        Column(
            Modifier.align(Alignment.Center).clearAndSetSemantics {},
            Arrangement.spacedBy(Space.x12), Alignment.CenterHorizontally,
        ) {
            drawers.take(SHOWN_DRAWERS).forEach { Text(stringResource(it.title), style = FractionsType.cardTitle, color = colors.title, maxLines = 1) }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = Space.x20).width(StepSize.HintWidth).height(Space.x24)
                .background(colors.bar.solid, Shapes.pill).clearAndSetSemantics {},
            Alignment.Center,
        ) { Text(stringResource(R.string.hint_search), style = FractionsType.caption, color = colors.barHint) }
    }
}

@Composable
private fun BoxScope.PhoneWallpaper(settings: Settings) = Box(Modifier.matchParentSize()) {
    // A picture of the user's own is not shown here, because only the home screen itself has it loaded.
    if (settings.wallpaper != Settings.CUSTOM_WALLPAPER) WallpaperImage(BuiltInWallpaper.of(settings.wallpaper), settings)
}

@Composable
private fun wheelLabels() = WheelLabels(
    hours = stringResource(R.string.onboarding_hours),
    minutes = stringResource(R.string.onboarding_minutes),
    hourUnit = stringResource(R.string.onboarding_unit_hours),
    minuteUnit = stringResource(R.string.onboarding_unit_minutes),
)

@Composable
private fun timeText(minutes: Int): String =
    if (minutes < 60) stringResource(R.string.onboarding_time_minutes, minutes) else stringResource(R.string.onboarding_time_hours, minutes / 60, minutes % 60)
