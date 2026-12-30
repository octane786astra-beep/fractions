package com.fractions.launcher.feature.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.rememberHomeRequest
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.LocalNavigate
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import com.fractions.launcher.core.ui.nav.SettingsSection
import java.time.LocalDate

@Composable
fun SettingsScreen(section: SettingsSection?, onClose: () -> Unit) {
    val model: SettingsViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val actions = settingsActions(model, state) { dialog = it }
    BackHandler(onBack = onClose)
    state?.let { SettingsContent(it, actions, section = section, dialog = dialog) }
}

@Composable
fun WallpaperScreen(onClose: () -> Unit) {
    val model: SettingsViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val actions = settingsActions(model, state) { dialog = it }
    BackHandler(onBack = onClose)
    state?.let { WallpaperContent(it, actions, onClose, dialog = dialog) }
}

/** Adds what only the interface can do: other screens, system pickers and permission questions. */
@Composable
private fun settingsActions(model: SettingsViewModel, state: SettingsUiState?, onDialog: (SettingsDialog?) -> Unit): SettingsActions {
    val navigate = LocalNavigate.current
    val request = LocalRequestPermission.current
    val askForHome = rememberHomeRequest(model::homeRoleIntent, model::openHomeSettings)
    val lightImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) model.useImage(uri, ThemeMode.LIGHT) }
    val darkImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) model.useImage(uri, ThemeMode.DARK) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri -> if (uri != null) model.writeBackup(uri) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onDialog(SettingsDialog.Restore(uri)) }
    val granted = state?.granted.orEmpty()
    return object : SettingsActions by model {
        override fun navigate(destination: Destination) = navigate.invoke(destination)
        override fun show(dialog: SettingsDialog?) = onDialog(dialog)
        override fun permission(permission: AppPermission) = if (permission in granted) model.openPermissionPage(permission) else request(permission)

        override fun changeHomeApp() = askForHome()

        override fun pickWallpaper(mode: ThemeMode) {
            val picker = if (mode == ThemeMode.LIGHT) lightImage else darkImage
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        override fun saveBackup() {
            onDialog(null)
            backup.launch("fractions-tiles-${LocalDate.now()}.json")
        }

        override fun pickBackup() {
            onDialog(null)
            // Not only JSON, because many file apps give a download the wrong type.
            restore.launch(arrayOf("*/*"))
        }
    }
}

private const val BACKUP_TYPE = "application/json"
