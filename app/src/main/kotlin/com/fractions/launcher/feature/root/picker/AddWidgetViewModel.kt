package com.fractions.launcher.feature.root.picker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.system.HostableWidget
import com.fractions.launcher.core.system.SystemActions
import com.fractions.launcher.core.system.WidgetApp
import com.fractions.launcher.core.system.WidgetHost
import com.fractions.launcher.core.system.WidgetPreview
import com.fractions.launcher.feature.root.CardType
import com.fractions.launcher.feature.root.RootCards
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class AddWidgetViewModel @Inject constructor(
    private val host: WidgetHost,
    private val cards: RootCards,
    private val settings: SettingsRepository,
    private val system: SystemActions,
) : ViewModel() {
    /** Installed apps that offer widgets, in alphabetical order. Null until they have been read. */
    var apps by mutableStateOf<List<WidgetApp>?>(null)
        private set

    /** Runs while the sheet is open, so that an app installed in the meantime appears. */
    suspend fun keepUpToDate() = host.version.collectLatest { apps = host.installed() }

    suspend fun preview(widget: HostableWidget): WidgetPreview? = host.preview(widget)

    fun add(type: CardType) {
        viewModelScope.launch {
            // Root hides pinned cards unless the user wants them there, so adding one would show nothing.
            val hidden = !settings.current().showPinnedInRoot && cards.pinned.first().any { it.type == type }
            if (hidden) system.toast(R.string.root_already_pinned) else cards.add(type)
        }
    }
}
