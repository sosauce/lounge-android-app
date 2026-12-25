@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.sosauce.lounge.features.browse

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.ui.barsContentTransform
import com.sosauce.lounge.core.ui.components.ConnectedAction
import com.sosauce.lounge.core.ui.components.EmptyFolderState
import com.sosauce.lounge.core.ui.components.ErrorState
import com.sosauce.lounge.core.ui.components.ItemGrid
import com.sosauce.lounge.core.ui.components.LoadingState
import com.sosauce.lounge.core.ui.components.NameDialog
import com.sosauce.lounge.core.ui.components.SelectionBar
import com.sosauce.lounge.core.utils.rememberDownloadGate
import com.sosauce.lounge.core.utils.rememberNotificationGate
import com.sosauce.lounge.features.browse.components.AddMenu
import com.sosauce.lounge.features.browse.components.BrowseToolbar
import com.sosauce.lounge.features.browse.components.SearchBar
import com.sosauce.nekobites.components.NoXFound
import com.sosauce.nekobites.helpers.ObserveAsEvents
import com.sosauce.sweetselect.rememberSweetSelectState

@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    onNavigate: (Screen) -> Unit,
    onNavigateUp: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val selection = rememberSweetSelectState<String>()
    val selectedItems = state.items.filter { it.id in selection.selectedItems }
    val isSelecting = selectedItems.isNotEmpty()
    var isCreatingFolder by remember { mutableStateOf(false) }
    var itemToRename by remember { mutableStateOf<Item?>(null) }
    val requestDownload = rememberDownloadGate()
    val askForNotifications = rememberNotificationGate()
    val filePicker = rememberLauncherForActivityResult(OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            askForNotifications()
            viewModel.upload(uris)
        }
    }

    ObserveAsEvents(viewModel.messages) {
        Toast.makeText(context, it.resolve(resources), Toast.LENGTH_SHORT).show()
    }
    BackHandler(isSelecting) { selection.clearSelected() }

    if (isCreatingFolder) {
        NameDialog(
            icon = R.drawable.create_new_folder_filled,
            title = stringResource(R.string.new_folder),
            confirmLabel = stringResource(R.string.create),
            onDismiss = { isCreatingFolder = false },
            onConfirm = viewModel::createFolder
        )
    }
    itemToRename?.let { item ->
        NameDialog(
            icon = R.drawable.edit_filled,
            title = stringResource(R.string.rename),
            confirmLabel = stringResource(R.string.rename),
            initialName = item.name,
            initialSelection = item.nameSelection(),
            onDismiss = { itemToRename = null },
            onConfirm = {
                selection.clearSelected()
                viewModel.rename(item, it)
            }
        )
    }

    Scaffold(
        bottomBar = {
            AnimatedContent(
                targetState = isSelecting,
                transitionSpec = { barsContentTransform },
                contentAlignment = Alignment.BottomCenter
            ) { selecting ->
                when {
                    selecting -> SelectionBar(
                        selectedCount = selectedItems.size,
                        isEverythingSelected = selectedItems.size == state.items.size,
                        onClear = selection::clearSelected,
                        onToggleAll = { selection.toggleAll(state.items.map { it.id }) },
                        actions = buildList {
                            if (selectedItems.none { it.isFolder }) {
                                add(ConnectedAction(R.drawable.download, R.string.download) {
                                    requestDownload { viewModel.download(selectedItems) }
                                    selection.clearSelected()
                                })
                            }
                            add(ConnectedAction(R.drawable.move_filled, R.string.move) {
                                onNavigate(Screen.FolderPicker(itemsToMove = selectedItems.map { it.id }))
                                selection.clearSelected()
                            })
                            selectedItems.singleOrNull()?.let { item ->
                                add(ConnectedAction(R.drawable.edit_filled, R.string.rename) {
                                    itemToRename = item
                                })
                            }
                            add(ConnectedAction(
                                icon = R.drawable.delete_filled,
                                label = R.string.move_to_trash,
                                isDestructive = true
                            ) {
                                viewModel.moveToTrash(selectedItems)
                                selection.clearSelected()
                            })
                        }
                    )

                    viewModel.isSearch -> SearchBar(viewModel.query, onNavigateUp)

                    else -> BrowseToolbar(
                        isGrid = state.isGrid,
                        sorting = state.sorting,
                        activeTransfers = state.activeTransfers,
                        onNavigateUp = onNavigateUp.takeIf { viewModel.folder != null },
                        onSort = viewModel::sortBy,
                        onToggleLayout = viewModel::toggleLayout,
                        onSearch = { onNavigate(Screen.Search) },
                        onNavigate = onNavigate,
                        onOpenMac = { onNavigate(Screen.MacFolder()) }.takeIf { viewModel.folder == null }
                    )
                }
            }
        },
        floatingActionButton = {
            if (!viewModel.isSearch) {
                AddMenu(
                    isVisible = !isSelecting,
                    onUpload = { filePicker.launch(arrayOf("*/*")) },
                    onCreateFolder = { isCreatingFolder = true }
                )
            }
        }
    ) { paddingValues ->
        val refreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            state = refreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = refreshState,
                    isRefreshing = state.isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = paddingValues.calculateTopPadding())
                )
            },
            modifier = Modifier.fillMaxSize()
        ) {
            ItemGrid(
                items = state.items,
                isGrid = state.isGrid,
                isSelected = { selection.isSelected(it.id) },
                onClick = { item ->
                    when {
                        isSelecting -> selection.toggle(item.id)
                        item.isFolder -> onNavigate(Screen.Folder(item))
                        else -> onNavigate(Screen.Preview(item))
                    }
                },
                onLongClick = { selection.toggle(it.id) },
                contentPadding = paddingValues,
                header = {
                    BrowseHeader(
                        title = when {
                            viewModel.isSearch -> stringResource(R.string.search)
                            else -> viewModel.folder?.name ?: stringResource(R.string.app_name)
                        },
                        itemCount = state.items.size
                    )
                },
                placeholder = placeholderFor(state, viewModel)
            )
        }
    }
}

@Composable
fun BrowseHeader(title: String, itemCount: Int) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmallEmphasized,
            maxLines = 1,
            modifier = Modifier.basicMarquee()
        )
        if (itemCount > 0) {
            Text(
                text = pluralStringResource(R.plurals.item_count, itemCount, itemCount),
                style = MaterialTheme.typography.bodyLargeEmphasized,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

private fun placeholderFor(state: BrowseState, viewModel: BrowseViewModel): (@Composable () -> Unit)? {
    val error = state.error
    return when {
        state.items.isNotEmpty() -> null
        state.isLoading -> {
            { LoadingState() }
        }

        error != null -> {
            { ErrorState(error, viewModel::refresh) }
        }

        viewModel.isSearch -> {
            { SearchPlaceholder(viewModel.query.text.isNotBlank()) }
        }

        else -> {
            { EmptyFolderState() }
        }
    }
}

@Composable
fun SearchPlaceholder(hasQuery: Boolean) {
    if (hasQuery) {
        NoXFound(
            headlineText = R.string.empty_search,
            bodyText = R.string.empty_search_description,
            icon = R.drawable.search
        )
    }
}

fun Item.nameSelection(): TextRange {
    val extensionStart = name.lastIndexOf('.')
    return TextRange(0, if (isFolder || extensionStart <= 0) name.length else extensionStart)
}
