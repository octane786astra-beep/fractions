package com.fractions.launcher.feature.tiles

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.system.AppDetails
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.TileStyle
import com.fractions.launcher.core.ui.ConfirmContent
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.PermissionCard
import com.fractions.launcher.core.ui.SegmentedControl
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.LocalAuthenticate
import com.fractions.launcher.core.ui.nav.LocalNavigate
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.statusBarHeight
import com.fractions.launcher.core.ui.usageText
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private object DashboardSize {
    val Side = 12.dp
    val Gap = 15.dp
    val NameMin = 20.sp
    val NameMax = 52.sp
    val NameStep = 1.sp
    val Numbers = 70.dp
    val Toggle = 100.dp
    val ToggleIcon = 24.dp
    val Close = 50.dp
    val Fade = 48.dp
    val Chart = 96.dp
    const val BAR_RADIUS = 0.25f
    val StyleTile = 62.dp
    val GoalHeight = 8.dp
    /** A day with a little use still shows a trace. */
    const val BAR_MIN = 0.03f
}

/** What the App dashboard can ask for. The empty defaults serve previews. */
@Stable
interface DashboardActions {
    fun setStyle(style: TileStyle) {}
    fun setLocked(locked: Boolean) {}
    fun setMuted(muted: Boolean) {}
    fun changeIcon() {}
    fun setGoal() {}
    fun allowUsage() {}
    fun openInfo() {}
    fun uninstall() {}
    fun close() {}
}

object NoDashboardActions : DashboardActions

@Composable
internal fun DashboardPage(key: AppKey, label: String, onClose: () -> Unit) {
    val model: DashboardViewModel = hiltViewModel()
    val loaded by model.state.collectAsStateWithLifecycle()
    val state = loaded?.takeIf { it.first == key }?.second ?: DashboardUiState()
    val navigate = LocalNavigate.current
    val request = LocalRequestPermission.current
    val authenticate = LocalAuthenticate.current
    val changeLock = stringResource(R.string.tiles_change_lock)
    var choosingIcon by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) model.setIcon(key, uri) }
    val pickPicture = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    DisposableEffect(key) {
        model.open(key)
        onDispose { model.close(key) }
    }
    LaunchedEffect(state.isGone) { if (state.isGone) onClose() }

    val actions = object : DashboardActions {
        override fun setStyle(style: TileStyle) = model.setStyle(key, style)

        // Asked for both ways: a lock on a phone without a screen lock could never be opened again.
        override fun setLocked(locked: Boolean) = authenticate(changeLock) { model.setLocked(key, locked) }
        override fun setMuted(muted: Boolean) = model.setMuted(key, muted)
        override fun changeIcon() {
            if (state.tile?.customIcon == null) pickPicture() else choosingIcon = true
        }

        override fun setGoal() = navigate(Destination.UsageGoal(key.packageName, label, key))
        override fun allowUsage() = request(AppPermission.USAGE_ACCESS)
        override fun openInfo() = model.openInfo(key)
        override fun uninstall() = model.uninstall(key)
        override fun close() = onClose()
    }
    DashboardScreen(label, state, actions)
    FractionsSheet(choosingIcon, { choosingIcon = false }) {
        ConfirmContent(
            title = stringResource(R.string.tiles_dashboard_icon_title),
            text = stringResource(R.string.tiles_dashboard_icon_text),
            confirm = stringResource(R.string.tiles_dashboard_icon_choose),
            cancel = stringResource(R.string.tiles_dashboard_icon_remove),
            onConfirm = {
                choosingIcon = false
                pickPicture()
            },
            onCancel = {
                choosingIcon = false
                model.removeIcon(key)
            },
        )
    }
}

/** Everything about one app: how much it is used, and how its tile looks and behaves. */
@Composable
fun DashboardScreen(label: String, state: DashboardUiState, actions: DashboardActions, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    Column(modifier.fillMaxSize().padding(horizontal = DashboardSize.Side)) {
        Column(
            Modifier.weight(1f).fadingBottom(scroll).verticalScroll(scroll).padding(top = statusBarHeight() + Space.x20, bottom = Space.x16),
            Arrangement.spacedBy(DashboardSize.Gap),
        ) {
            AppName(label, state.details)
            Numbers(state.details)
            if (state.usageAllowed) {
                UsageCard(state, actions::setGoal)
            } else {
                PermissionCard(
                    stringResource(R.string.tiles_dashboard_usage_title), stringResource(R.string.tiles_dashboard_usage_missing),
                    stringResource(R.string.grant_access), actions::allowUsage, icon = FractionsIcons.Hourglass,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x12)) {
                FractionsButton(stringResource(R.string.tiles_dashboard_info), actions::openInfo, Modifier.weight(1f), filled = false, icon = FractionsIcons.Info)
                FractionsButton(
                    stringResource(R.string.tiles_uninstall), actions::uninstall, Modifier.weight(1f),
                    filled = false, enabled = state.details?.isSystem == false, icon = FractionsIcons.Uninstall,
                )
            }
            state.tile?.let { tile ->
                StyleChooser(tile, actions::setStyle)
                Toggles(tile, actions)
            }
        }
        FractionsButton(
            stringResource(R.string.close), actions::close,
            Modifier.padding(bottom = navigationBarHeight() + Space.x12).fillMaxWidth(), height = DashboardSize.Close,
        )
    }
}

/** The content fades out above the button while there is more below. */
private fun Modifier.fadingBottom(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val length = DashboardSize.Fade.toPx()
        val rest = ((scroll.maxValue - scroll.value) / length).coerceIn(0f, 1f)
        val top = size.height - length
        drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - rest)), startY = top, endY = size.height),
            Offset(0f, top), Size(size.width, length), blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().frosted(FractionsTheme.colors.card, Shapes.card).padding(Space.x16), Arrangement.spacedBy(Space.x12), content = content)
}

@Composable
private fun AppName(label: String, details: AppDetails?) {
    val colors = FractionsTheme.colors
    Column(Modifier.padding(horizontal = Space.x4)) {
        Text(
            label, Modifier.fillMaxWidth().semantics { heading() }, color = colors.title,
            autoSize = TextAutoSize.StepBased(DashboardSize.NameMin, DashboardSize.NameMax, DashboardSize.NameStep),
            maxLines = 1, overflow = TextOverflow.Ellipsis, style = FractionsType.pageTitle,
        )
        val source = when {
            details == null -> null
            details.isSystem -> stringResource(R.string.tiles_dashboard_system_app)
            details.installer != null -> stringResource(R.string.tiles_dashboard_installed_from, details.installer)
            else -> null
        }
        val version = details?.version?.let { stringResource(R.string.tiles_dashboard_version, it) }
        // Always there, so that nothing moves when the details arrive.
        Text(listOfNotNull(source, version).joinToString("\n"), minLines = 2, style = FractionsType.small, color = colors.description)
    }
}

@Composable
private fun Numbers(details: AppDetails?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = DashboardSize.Numbers).frosted(FractionsTheme.colors.card, Shapes.card).padding(horizontal = Space.x16, vertical = Space.x10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Amount(stringResource(R.string.tiles_dashboard_storage), details?.storageBytes, Modifier.weight(1f))
        Amount(pluralStringResource(R.plurals.tiles_dashboard_data, AppDetails.DATA_DAYS, AppDetails.DATA_DAYS), details?.dataBytes, Modifier.weight(1f))
    }
}

@Composable
private fun Amount(label: String, bytes: Long?, modifier: Modifier) {
    val colors = FractionsTheme.colors
    val context = LocalContext.current
    val unknown = stringResource(R.string.tiles_dashboard_unknown)
    val value = remember(bytes, context, unknown) { if (bytes == null) unknown else Formatter.formatShortFileSize(context, bytes) }
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(value, style = FractionsType.sheetTitle, color = colors.title, maxLines = 1)
        Text(label, style = FractionsType.small, color = colors.description, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun UsageCard(state: DashboardUiState, onGoal: () -> Unit) {
    val colors = FractionsTheme.colors
    var span by rememberSaveable { mutableIntStateOf(0) }
    Card {
        Text(stringResource(R.string.tiles_dashboard_usage_title), style = FractionsType.cardTitle, color = colors.title)
        SegmentedControl(listOf(stringResource(R.string.tiles_dashboard_today), stringResource(R.string.tiles_dashboard_last_week)), span, { span = it }, track = colors.panel)
        Box(Modifier.fillMaxWidth().height(DashboardSize.Chart), Alignment.Center) {
            when {
                state.days.isEmpty() -> Unit
                span == 0 -> Today(state.days.last() ?: 0L, state.goalMinutes)
                else -> Week(state.days)
            }
        }
        FractionsButton(
            stringResource(if (state.goalMinutes == null) R.string.tiles_dashboard_set_goal else R.string.tiles_dashboard_change_goal),
            onGoal, Modifier.fillMaxWidth(), filled = false, icon = FractionsIcons.Hourglass,
        )
    }
}

@Composable
private fun Today(millis: Long, goalMinutes: Int?) {
    val colors = FractionsTheme.colors
    val look = colors.tiles.getValue(TileStyle.CLASSIC)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.x8), Alignment.CenterHorizontally) {
        Text(usageText(millis) ?: stringResource(R.string.tiles_dashboard_not_used), style = FractionsType.largeTitle, color = colors.title, textAlign = TextAlign.Center)
        if (goalMinutes != null) {
            val used = goalProgress(millis, goalMinutes)
            Box(Modifier.fillMaxWidth().height(DashboardSize.GoalHeight).drawBehind { goalBar(Offset.Zero, size, used, look) })
            Text(stringResource(R.string.tiles_goal_description, goalMinutes), style = FractionsType.small, color = colors.description)
        }
    }
}

/** One bar per day, today at the right in full strength. */
@Composable
private fun Week(days: List<Long?>) {
    val colors = FractionsTheme.colors
    val most = days.maxOf { it ?: 0L }.coerceAtLeast(1L)
    val today = LocalDate.now()
    val none = stringResource(R.string.tiles_dashboard_not_used)
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(Space.x8)) {
        days.forEachIndexed { index, millis ->
            val date = today.minusDays((days.lastIndex - index).toLong()).dayOfWeek
            val time = millis?.let { usageText(it) }
            val description = "${date.getDisplayName(TextStyle.FULL, Locale.getDefault())}, ${time ?: none}"
            val color = if (index == days.lastIndex) colors.title else colors.title.copy(alpha = 0.4f)
            Column(
                Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics { contentDescription = description },
                Arrangement.spacedBy(Space.x4), Alignment.CenterHorizontally,
            ) {
                Text(time.orEmpty(), style = FractionsType.caption, color = colors.description, maxLines = 1, softWrap = false)
                Box(
                    Modifier.weight(1f).fillMaxWidth().drawBehind {
                        val share = (millis ?: 0L) / most.toFloat()
                        if (share <= 0f) return@drawBehind
                        val bar = Size(size.width, size.height * share.coerceAtLeast(DashboardSize.BAR_MIN))
                        drawRoundRect(color, Offset(0f, size.height - bar.height), bar, CornerRadius(minOf(bar.width, bar.height) * DashboardSize.BAR_RADIUS))
                    },
                )
                Text(date.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = FractionsType.caption, color = colors.description, maxLines = 1)
            }
        }
    }
}

private val TileStyle.title: Int
    get() = when (this) {
        TileStyle.CLASSIC -> R.string.tiles_dashboard_style_classic
        TileStyle.DARK_HIGHLIGHT -> R.string.tiles_dashboard_style_dark
        TileStyle.BRIGHT_HIGHLIGHT -> R.string.tiles_dashboard_style_bright
        TileStyle.MARKER -> R.string.tiles_dashboard_style_marker
    }

@Composable
private fun StyleChooser(tile: Tile, onStyle: (TileStyle) -> Unit) {
    val colors = FractionsTheme.colors
    val metrics = remember { TileMetrics(5, DashboardSize.StyleTile) }
    val sample = tile.copy(locked = false, isNew = false)
    Card {
        Text(stringResource(R.string.tiles_dashboard_style_title), style = FractionsType.cardTitle, color = colors.title)
        Row(Modifier.fillMaxWidth()) {
            TileStyle.entries.forEach { style ->
                val selected = style == tile.style
                Column(
                    Modifier.weight(1f).clip(Shapes.tile).selectable(selected, role = Role.RadioButton) { onStyle(style) }.padding(vertical = Space.x4),
                    Arrangement.spacedBy(Space.x6), Alignment.CenterHorizontally,
                ) {
                    TileView(sample, metrics, selected = selected, style = style)
                    Text(
                        stringResource(style.title), style = FractionsType.caption, color = if (selected) colors.title else colors.description,
                        textAlign = TextAlign.Center, minLines = 2, maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun Toggles(tile: Tile, actions: DashboardActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.x12)) {
        Toggle(stringResource(R.string.tiles_lock), if (tile.locked) FractionsIcons.Lock else FractionsIcons.Unlock, tile.locked, actions::setLocked, Modifier.weight(1f))
        Toggle(stringResource(R.string.tiles_dashboard_mute), if (tile.muted) FractionsIcons.Mute else FractionsIcons.Unmute, tile.muted, actions::setMuted, Modifier.weight(1f))
        Toggle(stringResource(R.string.tiles_dashboard_icon), FractionsIcons.Image, tile.customIcon != null, { actions.changeIcon() }, Modifier.weight(1f))
    }
}

@Composable
private fun Toggle(label: String, icon: ImageVector, active: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier) {
    val colors = FractionsTheme.colors
    val content = if (active) colors.onButton else colors.title
    Column(
        modifier.height(DashboardSize.Toggle).clip(Shapes.card)
            .then(if (active) Modifier.background(colors.button) else Modifier.frosted(colors.card, Shapes.card))
            .toggleable(active, role = Role.Switch, onValueChange = onChange),
        Arrangement.spacedBy(Space.x8, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(DashboardSize.ToggleIcon), content)
        Text(label, style = FractionsType.bodyMedium, color = content, maxLines = 1)
    }
}
