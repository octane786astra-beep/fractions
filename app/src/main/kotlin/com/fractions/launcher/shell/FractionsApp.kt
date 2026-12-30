package com.fractions.launcher.shell

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.authenticate
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.LocalAppIcons
import com.fractions.launcher.core.ui.LocalOverlays
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.OverlayHost
import com.fractions.launcher.core.ui.backdrop.Backdrop
import com.fractions.launcher.core.ui.backdrop.BackdropArea
import com.fractions.launcher.core.ui.backdrop.BackdropBackground
import com.fractions.launcher.core.ui.backdrop.LocalBackdrop
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.LocalAuthenticate
import com.fractions.launcher.core.ui.nav.LocalNavigate
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import com.fractions.launcher.core.ui.nav.SettingsSection
import com.fractions.launcher.core.ui.nav.ShellState
import com.fractions.launcher.feature.conversations.ArchivedConversationsScreen
import com.fractions.launcher.feature.conversations.ConversationChips
import com.fractions.launcher.feature.conversations.ConversationsPage
import com.fractions.launcher.feature.conversations.ConversationsSetupScreen
import com.fractions.launcher.feature.conversations.ManageTagsScreen
import com.fractions.launcher.feature.conversations.NewTagSheet
import com.fractions.launcher.feature.conversations.ThreadScreen
import com.fractions.launcher.feature.onboarding.OnboardingScreen
import com.fractions.launcher.feature.root.AddWidgetSheet
import com.fractions.launcher.feature.root.PinnedCards
import com.fractions.launcher.feature.root.RootPage
import com.fractions.launcher.feature.settings.SettingsScreen
import com.fractions.launcher.feature.settings.WallpaperScreen
import com.fractions.launcher.feature.tiles.AddDrawerSheet
import com.fractions.launcher.feature.tiles.AppDashboardScreen
import com.fractions.launcher.feature.tiles.AppSearch
import com.fractions.launcher.feature.tiles.HiddenAppsScreen
import com.fractions.launcher.feature.tiles.TilesPage
import com.fractions.launcher.feature.usage.UsageGoalSheet
import com.fractions.launcher.feature.usage.UsageGoalsScreen
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Dark and Light follow Android when the user asked for that. Sun and Focus are always the user's own choice. */
fun Settings.activeTheme(systemDark: Boolean): ThemeMode = when {
    !followSystemTheme || theme == ThemeMode.SUN || theme == ThemeMode.FOCUS -> theme
    systemDark -> ThemeMode.DARK
    else -> ThemeMode.LIGHT
}

@Composable
fun FractionsApp(model: ShellViewModel) {
    val loaded by model.settings.collectAsStateWithLifecycle()
    val settings = loaded
    if (settings == null) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    val backdrops by model.wallpapers.backdrops.collectAsStateWithLifecycle()
    val mode = settings.activeTheme(isSystemInDarkTheme())
    FractionsTheme(mode) {
        SystemBars(FractionsTheme.colors.darkSystemIcons)
        CompositionLocalProvider(
            LocalSettings provides settings,
            LocalAppIcons provides model.icons,
            LocalOverlays provides model.overlays,
            LocalBackdrop provides (backdrops[mode] ?: Backdrop()),
            LocalNavigate provides model::navigate,
            LocalRequestPermission provides permissionRequester(model),
            LocalAuthenticate provides authenticator(),
        ) {
            BackdropArea(Modifier.onSizeChanged { model.wallpapers.onScreenSize(it.width, it.height) }) {
                if (settings.onboardingDone) {
                    Home(model, settings, mode)
                } else {
                    BackdropBackground({ 0f })
                    OnboardingScreen(onDone = {})
                }
                OverlayHost()
            }
        }
    }
}

@Composable
private fun Home(model: ShellViewModel, settings: Settings, mode: ThemeMode) {
    val shell = model.shell
    val pager = rememberPagerState(HomePage.TILES.ordinal) { HomePage.entries.size }
    val quick = remember { QuickActionsState() }

    // Lowest priority of all back handlers: a launcher has nowhere to go back to.
    var toTiles by remember { mutableStateOf(0) }
    BackHandler { toTiles++ }
    LaunchedEffect(toTiles) { if (toTiles > 0) pager.animateScrollToPage(HomePage.TILES.ordinal, animationSpec = Motion.settle()) }
    // Launched, because a touch cancels the animation, and that must not end the collection.
    LaunchedEffect(shell) { shell.home.collect { launch { pager.animateScrollToPage(HomePage.TILES.ordinal, animationSpec = Motion.settle()) } } }
    LaunchedEffect(pager) {
        shell.distanceTo = { page -> abs(pager.currentPage + pager.currentPageOffsetFraction - page.ordinal).coerceAtMost(1f) }
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { shell.page = HomePage.entries[it] }
    }
    BackHandler(shell.searching) { shell.closeSearch() }

    quick.actions = quickActions(
        page = shell.page,
        active = mode,
        followSystem = settings.followSystemTheme,
        onTheme = model::setTheme,
        onDefaultTheme = model::useDefaultTheme,
        onAdd = {
            model.navigate(
                when (shell.page) {
                    HomePage.TILES -> Destination.AddDrawer
                    HomePage.ROOT -> Destination.AddWidget
                    HomePage.CONVERSATIONS -> Destination.NewTag
                },
            )
        },
        onSettings = {
            model.navigate(
                Destination.Settings(
                    when (shell.page) {
                        HomePage.TILES -> SettingsSection.TILES
                        HomePage.ROOT -> SettingsSection.ROOT
                        HomePage.CONVERSATIONS -> SettingsSection.CONVERSATIONS
                    },
                ),
            )
        },
    )

    HomeScaffold(shell, quick) {
        val appSearch = shell.searching && shell.page != HomePage.CONVERSATIONS
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            // All pages stay, or a swipe would have to build one anew, with all its widgets.
            beyondViewportPageCount = HomePage.entries.size - 1,
            userScrollEnabled = shell.swipeEnabled && !appSearch,
            flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Motion.settle()),
            key = { HomePage.entries[it] },
        ) { page ->
            Box(Modifier.fillMaxSize()) {
                if (!appSearch) {
                    when (HomePage.entries[page]) {
                        HomePage.ROOT -> RootPage(shell)
                        HomePage.TILES -> TilesPage(shell) { PinnedCards(shell) }
                        HomePage.CONVERSATIONS -> ConversationsPage(shell)
                    }
                }
            }
        }
        if (appSearch) AppSearch(shell) else ConversationChips(shell)
    }
    Screens(model)
    Sheets(model)
}

/** Background, page content, the shared bar and the quick actions, in drawing order. */
@Composable
fun HomeScaffold(shell: ShellState, quick: QuickActionsState, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        BackdropBackground({ shell.blur })
        content()
        InputBar(shell, quick, Modifier.align(Alignment.BottomCenter))
        QuickActionsMenu(quick)
    }
}

@Composable
private fun Screens(model: ShellViewModel) {
    val states = rememberSaveableStateHolder()
    // A closed screen starts afresh next time. Only one that is covered keeps its state.
    val open = model.screens.map { it.toString() }.toSet()
    val known = remember { mutableSetOf<String>() }
    LaunchedEffect(open) {
        (known - open).forEach(states::removeState)
        known.clear()
        known += open
    }
    AnimatedContent(
        targetState = model.screens.lastOrNull(),
        transitionSpec = { fadeIn(Motion.screen()) togetherWith fadeOut(Motion.screen()) },
        label = "screens",
    ) { destination ->
        if (destination == null) return@AnimatedContent
        // Registered when the screen opens. The newest handler wins, so this one comes before those of the covered pages.
        BackHandler(destination == model.screens.lastOrNull()) { model.back() }
        states.SaveableStateProvider(destination.toString()) {
            // Takes every touch. Otherwise the empty parts of a screen would pass it on to the pages below.
            Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
                BackdropBackground({ 1f })
                when (destination) {
                    is Destination.Settings -> SettingsScreen(destination.section, model::back)
                    Destination.Wallpapers -> WallpaperScreen(model::back)
                    is Destination.Thread -> ThreadScreen(destination.threadId, model::back)
                    Destination.ConversationsSetup -> ConversationsSetupScreen(model::back)
                    Destination.ArchivedConversations -> ArchivedConversationsScreen(model::back)
                    Destination.ManageTags -> ManageTagsScreen(model::back)
                    Destination.HiddenApps -> HiddenAppsScreen(model::back)
                    is Destination.AppDashboard -> AppDashboardScreen(destination.key, destination.label, model::back)
                    Destination.UsageGoals -> UsageGoalsScreen(model::back)
                    Destination.Onboarding -> OnboardingScreen(onDone = model::back)
                    is Destination.UsageGoal, Destination.AddDrawer, Destination.AddWidget, Destination.NewTag -> Unit
                }
            }
        }
    }
}

@Composable
private fun Sheets(model: ShellViewModel) {
    val close = { model.sheet = null }
    AddDrawerSheet(model.sheet == Destination.AddDrawer, close)
    AddWidgetSheet(model.sheet == Destination.AddWidget, close)
    NewTagSheet(model.sheet == Destination.NewTag, close)
    UsageGoalSheet(model.sheet as? Destination.UsageGoal, close)
}

@Composable
private fun SystemBars(darkIcons: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? FragmentActivity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}

@Composable
private fun authenticator(): (String, () -> Unit) -> Unit {
    val view = LocalView.current
    return remember(view) { { title, onSuccess -> (view.context as? FragmentActivity)?.authenticate(title, onSuccess) } }
}

@Composable
private fun permissionRequester(model: ShellViewModel): (AppPermission) -> Unit {
    val view = LocalView.current
    var asked by remember { mutableStateOf<AppPermission?>(null) }
    var askedAt by remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        model.permissions.refresh()
        val permission = asked ?: return@rememberLauncherForActivityResult
        asked = null
        // Android shows no dialog after two refusals. Its settings page is then the only way left.
        val activity = view.context as? FragmentActivity ?: return@rememberLauncherForActivityResult
        val blocked = result.isNotEmpty() && result.none { it.value } && permission.runtime.none(activity::shouldShowRequestPermissionRationale)
        // An answer this fast comes from Android itself, not from the user.
        val unseen = SystemClock.elapsedRealtime() - askedAt < UNSEEN_MILLIS
        if (blocked && (unseen || model.wasAskedBefore(permission))) model.permissions.openSettings(permission)
        model.rememberAsked(permission)
    }
    return remember(view, launcher) {
        { permission ->
            if (permission.runtime.isEmpty()) {
                model.permissions.openSettings(permission)
            } else {
                asked = permission
                askedAt = SystemClock.elapsedRealtime()
                launcher.launch(permission.runtime.toTypedArray())
            }
        }
    }
}

private const val UNSEEN_MILLIS = 500L
