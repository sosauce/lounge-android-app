@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.trash

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.ui.barsContentTransform
import com.sosauce.lounge.core.ui.components.ConfirmDialog
import com.sosauce.lounge.core.ui.components.ConnectedAction
import com.sosauce.lounge.core.ui.components.CuteNavigationButtonSurface
import com.sosauce.lounge.core.ui.components.ErrorState
import com.sosauce.lounge.core.ui.components.ItemGrid
import com.sosauce.lounge.core.ui.components.LoadingState
import com.sosauce.lounge.core.ui.components.SelectionBar
import com.sosauce.lounge.core.ui.components.TonalButton
import com.sosauce.nekobites.components.NoXFound
import com.sosauce.nekobites.helpers.ObserveAsEvents
import com.sosauce.sweetselect.rememberSweetSelectState

@Composable
fun TrashScreen(viewModel: TrashViewModel, onNavigateUp: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val selection = rememberSweetSelectState<String>()
    val selectedItems = state.items.filter { it.id in selection.selectedItems }
    val isSelecting = selectedItems.isNotEmpty()
    var itemsToDelete by remember { mutableStateOf<List<Item>?>(null) }
    var isEmptying by remember { mutableStateOf(false) }

    ObserveAsEvents(viewModel.messages) {
        Toast.makeText(context, it.resolve(resources), Toast.LENGTH_SHORT).show()
    }
    BackHandler(isSelecting) { selection.clearSelected() }

    itemsToDelete?.let { items ->
        ConfirmDialog(
            icon = R.drawable.delete_forever_filled,
            title = stringResource(R.string.delete_forever),
            text = pluralStringResource(R.plurals.delete_forever_confirmation, items.size, items.size),
            onDismiss = { itemsToDelete = null },
            onConfirm = {
                selection.clearSelected()
                viewModel.deleteForever(items)
            }
        )
    }
    if (isEmptying) {
        ConfirmDialog(
            icon = R.drawable.delete_forever_filled,
            title = stringResource(R.string.empty_trash),
            text = stringResource(R.string.empty_trash_confirmation),
            onDismiss = { isEmptying = false },
            onConfirm = viewModel::empty
        )
    }

    Scaffold(
        bottomBar = {
            AnimatedContent(
                targetState = isSelecting,
                transitionSpec = { barsContentTransform },
                contentAlignment = Alignment.BottomCenter
            ) { selecting ->
                if (selecting) {
                    SelectionBar(
                        selectedCount = selectedItems.size,
                        isEverythingSelected = selectedItems.size == state.items.size,
                        onClear = selection::clearSelected,
                        onToggleAll = { selection.toggleAll(state.items.map { it.id }) },
                        actions = listOf(
                            ConnectedAction(R.drawable.restore, R.string.restore) {
                                viewModel.restore(selectedItems)
                                selection.clearSelected()
                            },
                            ConnectedAction(
                                icon = R.drawable.delete_forever_filled,
                                label = R.string.delete_forever,
                                isDestructive = true
                            ) { itemsToDelete = selectedItems }
                        )
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 15.dp)
                    ) {
                        CuteNavigationButtonSurface(onNavigateUp = onNavigateUp)
                        if (state.items.isNotEmpty()) {
                            TonalButton(
                                icon = R.drawable.delete_forever_filled,
                                iconDescription = null,
                                text = stringResource(R.string.empty_trash),
                                onClick = { isEmptying = true }
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        ItemGrid(
            items = state.items,
            isGrid = state.isGrid,
            isSelected = { selection.isSelected(it.id) },
            onClick = { selection.toggle(it.id) },
            onLongClick = { selection.toggle(it.id) },
            contentPadding = paddingValues,
            header = {
                Text(
                    text = stringResource(R.string.trash),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                )
            },
            placeholder = placeholderFor(state, viewModel::retry)
        )
    }
}

private fun placeholderFor(state: TrashState, onRetry: () -> Unit): (@Composable () -> Unit)? {
    val error = state.error
    return when {
        state.items.isNotEmpty() -> null
        state.isLoading -> {
            { LoadingState() }
        }

        error != null -> {
            { ErrorState(error, onRetry) }
        }

        else -> {
            {
                NoXFound(
                    headlineText = R.string.trash_is_empty,
                    bodyText = R.string.trash_is_empty_description,
                    icon = R.drawable.delete_filled
                )
            }
        }
    }
}
