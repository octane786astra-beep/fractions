package com.fractions.launcher.feature.conversations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.BuildConfig
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.conversations.ChatApps
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.DISABLED_ALPHA
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSwitch
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.statusBarHeight
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private object SetupSize {
    val Row = 56.dp
    val AppIcon = 30.dp
}

@Immutable
data class ChatAppChoice(val app: ChatApp, val installed: Boolean, val chosen: Boolean)

@Immutable
data class SetupState(
    val hasAccess: Boolean = false,
    val replaceNotifications: Boolean = false,
    /** Whether Android lets Fractions show notifications of its own. */
    val canNotify: Boolean = true,
    /** Null in release builds, which always read the chosen apps. */
    val readRealApps: Boolean? = null,
    /** Installed apps first. */
    val apps: List<ChatAppChoice> = emptyList(),
)

@Immutable
data class SetupActions(
    val requestAccess: () -> Unit = {},
    val setReplaceNotifications: (Boolean) -> Unit = {},
    val setReadRealApps: (Boolean) -> Unit = {},
    val setApp: (packageName: String, on: Boolean) -> Unit = { _, _ -> },
    val finish: () -> Unit = {},
    val close: () -> Unit = {},
)

@HiltViewModel
class ConversationsSetupViewModel @Inject constructor(
    private val settings: SettingsRepository,
    permissions: Permissions,
    catalog: AppCatalog,
    @param:AppScope private val appScope: CoroutineScope,
) : ViewModel() {
    /** Null until the first load. */
    val state: StateFlow<SetupState?> = combine(settings.settings, permissions.granted, catalog.apps) { current, granted, apps ->
        val chosen = ChatApps.chosen(current.conversationApps)
        val choices = ChatApps.supported.map { supported ->
            val app = apps?.firstOrNull { it.packageName == supported.packageName }
            ChatAppChoice(
                app = ChatApp(app?.key ?: AppKey(supported.packageName, ""), app?.label ?: supported.name),
                installed = app != null,
                chosen = supported.packageName in chosen,
            )
        }
        SetupState(
            hasAccess = AppPermission.NOTIFICATION_ACCESS in granted,
            replaceNotifications = current.replaceNotifications,
            canNotify = AppPermission.POST_NOTIFICATIONS in granted,
            readRealApps = current.readRealApps.takeIf { BuildConfig.TEST_BUILD },
            apps = choices.sortedByDescending { it.installed },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setApp(packageName: String, on: Boolean) = change { it.copy(conversationApps = ChatApps.withApp(it.conversationApps, packageName, on)) }
    fun setReplaceNotifications(on: Boolean) = change { it.copy(replaceNotifications = on) }
    fun setReadRealApps(on: Boolean) = change { it.copy(readRealApps = on) }
    fun finish() = change { it.copy(conversationsSetupDone = true) }

    private fun change(edit: (Settings) -> Settings) {
        appScope.launch { settings.update(edit) }
    }
}

/** Notification access and the choice of apps. Everything can be left as it is. */
@Composable
fun SetupContent(state: SetupState?, actions: SetupActions, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    Column(modifier.fillMaxSize().padding(top = statusBarHeight())) {
        ScreenHeader(stringResource(R.string.conversations_setup_title), actions.close)
        if (state == null) return@Column
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16),
            Arrangement.spacedBy(Space.x12),
        ) {
            Text(stringResource(R.string.conversations_setup_text), Modifier.padding(horizontal = Space.x8), style = FractionsType.bodySmall, color = colors.description)
            SwitchCard(
                stringResource(R.string.conversations_access), stringResource(R.string.conversations_access_text),
                // Android grants and withdraws this only on its own settings page.
                state.hasAccess, { actions.requestAccess() },
            )
            SwitchCard(
                stringResource(R.string.conversations_replace),
                stringResource(if (state.replaceNotifications && !state.canNotify) R.string.conversations_replace_silent else R.string.conversations_replace_text),
                state.replaceNotifications, actions.setReplaceNotifications,
            )
            if (state.readRealApps != null) {
                SwitchCard(
                    stringResource(R.string.conversations_real_apps), stringResource(R.string.conversations_real_apps_text),
                    state.readRealApps, actions.setReadRealApps,
                )
            }
            Column(Modifier.fillMaxWidth().frosted(colors.surface, Shapes.panel).padding(vertical = Space.x12)) {
                Text(stringResource(R.string.conversations_apps), Modifier.padding(horizontal = Space.x16).semantics { heading() }, style = FractionsType.itemTitle, color = colors.title)
                Text(
                    stringResource(R.string.conversations_apps_text), Modifier.padding(horizontal = Space.x16, vertical = Space.x4),
                    style = FractionsType.bodySmall, color = colors.description,
                )
                state.apps.forEach { choice -> AppRow(choice) { actions.setApp(choice.app.key.packageName, it) } }
            }
        }
        FractionsButton(
            stringResource(R.string.done), actions.finish,
            Modifier.fillMaxWidth().padding(start = Space.x16, end = Space.x16, top = Space.x12, bottom = navigationBarHeight() + Space.x16),
        )
    }
}

@Composable
private fun SwitchCard(title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().frosted(colors.surface, Shapes.panel).clip(Shapes.panel)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Space.x16), Arrangement.spacedBy(Space.x4)) {
            Text(title, style = FractionsType.itemTitle, color = colors.title)
            Text(text, style = FractionsType.bodySmall, color = colors.description)
        }
        // The row already says that it is a switch.
        FractionsSwitch(checked, Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun AppRow(choice: ChatAppChoice, onChange: (Boolean) -> Unit) {
    val colors = FractionsTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = SetupSize.Row).toggleable(choice.chosen, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Space.x16).alpha(if (choice.installed) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (choice.installed) AppIcon(choice.app.key, choice.app.label, colors.icon, SetupSize.AppIcon, Modifier.padding(end = Space.x12))
        Column(Modifier.weight(1f)) {
            Text(choice.app.label, style = FractionsType.settingsEntry, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!choice.installed) Text(stringResource(R.string.conversations_not_installed), style = FractionsType.small, color = colors.description)
        }
        FractionsSwitch(choice.chosen, Modifier.clearAndSetSemantics {})
    }
}
