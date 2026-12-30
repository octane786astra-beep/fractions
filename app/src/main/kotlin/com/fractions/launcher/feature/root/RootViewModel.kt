package com.fractions.launcher.feature.root

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.system.SystemActions
import com.fractions.launcher.core.system.WidgetHost
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class RootViewModel @Inject constructor(
    private val cards: RootCards,
    private val system: SystemActions,
    settings: SettingsRepository,
    val host: WidgetHost,
) : ViewModel() {
    /** Null until the cards have been read, so that the hint of an empty page does not flash up. */
    val onPage: StateFlow<List<RootCard>?> =
        combine(cards.cards, settings.settings.map { it.showPinnedInRoot }.distinctUntilChanged()) { all, showPinned ->
            if (showPinned) all else all.filterNot { it.pinned }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val pinned: StateFlow<List<RootCard>> = cards.pinned.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val added = cards.added

    init {
        viewModelScope.launch { cards.completeShapes() }
    }

    /** [activity] opens the setup screens of widgets. [screenWidth] in dp decides how large a cell is. */
    fun actions(activity: Activity?, screenWidth: Float) = RootActions(
        toggle = cards::toggle,
        reorder = cards::reorder,
        resize = cards::resize,
        reshape = cards::reshape,
        shapesOf = { key -> host.shapeOf(key.widgetId)?.limits(pageCell(screenWidth), RootLimits.GAP_DP, WidgetLine.space.value) },
        canSetUp = { key -> key.type == CardType.HOSTED && host.canSetUp(key.widgetId) },
        setUp = { key -> if (activity != null) host.setUpAgain(activity, key.widgetId) },
        oneSize = { system.toast(R.string.root_one_size) },
        rename = cards::rename,
        togglePin = ::togglePin,
        delete = cards::remove,
    )

    fun unpin(card: RootCard) = cards.unpin(card.key)

    private fun togglePin(card: RootCard) {
        if (card.pinned) {
            cards.unpin(card.key)
            return
        }
        viewModelScope.launch {
            when (cards.pin(card.key)) {
                PinResult.DONE -> Unit
                PinResult.TOO_MANY -> system.toast(R.string.root_pin_too_many, RootLimits.MAX_PINNED)
                PinResult.TOO_HIGH -> system.toast(R.string.root_pin_too_high)
            }
        }
    }
}
