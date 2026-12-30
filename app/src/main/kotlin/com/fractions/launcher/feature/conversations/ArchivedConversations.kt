package com.fractions.launcher.feature.conversations

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.statusBarHeight

/** [state] is null while loading. */
@Composable
fun ArchivedContent(state: ConversationsState?, actions: ConversationsActions, selectionActions: SelectionActions, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(top = statusBarHeight())) {
        ScreenHeader(stringResource(R.string.conversations_archived), onClose)
        if (state == null) return@Column
        val archived = state.archived
        if (archived.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                EmptyMessage(stringResource(R.string.conversations_empty_archive), text = stringResource(R.string.conversations_empty_archive_text), icon = FractionsIcons.Archive)
            }
        } else {
            ConversationList(
                items = archived,
                selection = state.selection,
                actions = actions,
                separatePinned = false,
                modifier = Modifier.weight(1f),
                bottom = navigationBarHeight() + Space.x16,
            )
        }
        val selected = state.selected
        if (selected.isNotEmpty()) SelectionPills(selected, selectionActions, Modifier.padding(top = Space.x8, bottom = navigationBarHeight() + Space.x16))
    }
}
