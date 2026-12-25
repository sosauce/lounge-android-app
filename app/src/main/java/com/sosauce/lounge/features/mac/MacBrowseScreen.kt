@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.sosauce.lounge.features.mac

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.ui.barsContentTransform
import com.sosauce.lounge.core.ui.components.ConfirmDialog
import com.sosauce.lounge.core.ui.components.ConnectedAction
import com.sosauce.lounge.core.ui.components.CuteHero
import com.sosauce.lounge.core.ui.components.CuteNavigationButton
import com.sosauce.lounge.core.ui.components.EmptyFolderState
import com.sosauce.lounge.core.ui.components.ErrorState
import com.sosauce.lounge.core.ui.components.ItemGrid
import com.sosauce.lounge.core.ui.components.LoadingState
import com.sosauce.lounge.core.ui.components.NameDialog
import com.sosauce.lounge.core.ui.components.SelectionBar
import com.sosauce.lounge.core.utils.rememberDownloadGate
import com.sosauce.lounge.core.utils.rememberNotificationGate
import com.sosauce.lounge.features.browse.BrowseHeader
import com.sosauce.lounge.features.browse.BrowseState
import com.sosauce.lounge.features.browse.SearchPlaceholder
import com.sosauce.lounge.features.browse.components.AddMenu
import com.sosauce.lounge.features.browse.components.BrowseToolbar
import com.sosauce.lounge.features.browse.components.SearchBar
import com.sosauce.lounge.features.browse.nameSelection
import com.sosauce.nekobites.helpers.ObserveAsEvents
import com.sosauce.sweetselect.rememberSweetSelectState

private enum class BottomBar { Back, Selection, Search, Toolbar }

@Composable
fun MacBrowseScreen(
    viewModel: MacBrowseViewModel,
    onNavigate: (Screen) -> Unit,
    onNavigateUp: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val browse = state.browse
    val context = LocalContext.current
    val resources = LocalResources.current
    val selection = rememberSweetSelectState<String>()
    var isSearching by rememberSaveable { mutableStateOf(false) }
    val query = viewModel.query.text.toString().trim()
    val visibleItems = browse.items.filter { it.name.contains(query, ignoreCase = true) }
    val selectedItems = visibleItems.filter { it.id in selection.selectedItems }
    val isSelecting = selectedItems.isNotEmpty()
    var isCreatingFolder by remember { mutableStateOf(false) }
    var itemToRename by remember { mutableStateOf<Item?>(null) }
    var itemsToDelete by remember { mutableStateOf(emptyList<Item>()) }
    val requestDownload = rememberDownloadGate()
    val askForNotifications = rememberNotificationGate()
    val filePicker = rememberLauncherForActivityResult(OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            askForNotifications()
            viewModel.upload(uris)
        }
    }
    val stopSearching = {
        viewModel.query.clearText()
        isSearching = false
    }

    ObserveAsEvents(viewModel.messages) {
        Toast.makeText(context, it.resolve(resources), Toast.LENGTH_SHORT).show()
    }
    BackHandler(isSearching) { stopSearching() }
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
    if (itemsToDelete.isNotEmpty()) {
        val items = itemsToDelete
        ConfirmDialog(
            icon = R.drawable.delete_forever_filled,
            title = stringResource(R.string.delete_forever),
            text = pluralStringResource(R.plurals.mac_delete_confirmation, items.size, items.size),
            onDismiss = { itemsToDelete = emptyList() },
            onConfirm = {
                selection.clearSelected()
                viewModel.delete(items)
            }
        )
    }

    Scaffold(
        bottomBar = {
            AnimatedContent(
                targetState = when {
                    !state.isSetUp -> BottomBar.Back
                    isSelecting -> BottomBar.Selection
                    isSearching -> BottomBar.Search
                    else -> BottomBar.Toolbar
                },
                transitionSpec = { barsContentTransform },
                contentAlignment = Alignment.BottomCenter
            ) { bar ->
                when (bar) {
                    BottomBar.Back -> Column {
                        FilesTab(viewModel.path, onNavigate)
                        CuteNavigationButton(onNavigateUp = onNavigateUp)
                    }

                    BottomBar.Selection -> SelectionBar(
                        selectedCount = selectedItems.size,
                        isEverythingSelected = selectedItems.size == visibleItems.size,
                        onClear = selection::clearSelected,
                        onToggleAll = { selection.toggleAll(visibleItems.map { it.id }) },
                        actions = buildList {
                            if (selectedItems.none { it.isFolder }) {
                                add(ConnectedAction(R.drawable.download, R.string.download) {
                                    requestDownload { viewModel.download(selectedItems) }
                                    selection.clearSelected()
                                })
                            }
                            selectedItems.singleOrNull()?.let { item ->
                                add(ConnectedAction(R.drawable.edit_filled, R.string.rename) {
                                    itemToRename = item
                                })
                            }
                            add(ConnectedAction(
                                icon = R.drawable.delete_forever_filled,
                                label = R.string.delete_forever,
                                isDestructive = true
                            ) { itemsToDelete = selectedItems })
                        }
                    )

                    BottomBar.Search -> SearchBar(viewModel.query, onNavigateUp = stopSearching)
                    BottomBar.Toolbar -> Column {
                        FilesTab(viewModel.path, onNavigate)
                        BrowseToolbar(
                            isGrid = browse.isGrid,
                            sorting = browse.sorting,
                            activeTransfers = browse.activeTransfers,
                            onNavigateUp = onNavigateUp,
                            onSort = viewModel::sortBy,
                            onToggleLayout = viewModel::toggleLayout,
                            onSearch = { isSearching = true },
                            onNavigate = onNavigate
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (state.isSetUp && !isSearching) {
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
            isRefreshing = browse.isRefreshing,
            onRefresh = viewModel::refresh,
            state = refreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = refreshState,
                    isRefreshing = browse.isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = paddingValues.calculateTopPadding())
                )
            },
            modifier = Modifier.fillMaxSize()
        ) {
            ItemGrid(
                items = visibleItems,
                isGrid = browse.isGrid,
                isSelected = { selection.isSelected(it.id) },
                onClick = { item ->
                    when {
                        isSelecting -> selection.toggle(item.id)
                        item.isFolder -> onNavigate(Screen.MacFolder(item.id))
                        else -> onNavigate(Screen.Preview(item, isOnMac = true))
                    }
                },
                onLongClick = { selection.toggle(it.id) },
                contentPadding = paddingValues,
                header = {
                    BrowseHeader(
                        title = viewModel.path.substringAfterLast('\\').ifEmpty { stringResource(R.string.my_mac) },
                        itemCount = visibleItems.size
                    )
                },
                placeholder = if (state.isSetUp) {
                    placeholderFor(browse, visibleItems, viewModel::refresh)
                } else {
                    { MacSetupHero(onSetUp = { onNavigate(Screen.MacSettings) }) }
                },
                hasThumbnails = false
            )
        }
    }
}

@Composable
private fun FilesTab(path: String, onNavigate: (Screen) -> Unit) {
    if (path.isEmpty()) {
        MacTabs(isTerminal = false, onSwitch = { onNavigate(Screen.MacTerminal) })
    }
}

private fun placeholderFor(
    state: BrowseState,
    visibleItems: List<Item>,
    onRetry: () -> Unit
): (@Composable () -> Unit)? {
    val error = state.error
    return when {
        visibleItems.isNotEmpty() -> null
        state.items.isNotEmpty() -> {
            { SearchPlaceholder(hasQuery = true) }
        }

        state.isLoading -> {
            { LoadingState() }
        }

        error != null -> {
            { ErrorState(error, onRetry) }
        }

        else -> {
            { EmptyFolderState() }
        }
    }
}

@Composable
fun MacSetupHero(onSetUp: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        CuteHero(
            icon = R.drawable.laptop_mac,
            title = stringResource(R.string.mac_not_set_up),
            description = stringResource(R.string.mac_setup_description)
        )
        Button(onClick = onSetUp, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.mac_set_up))
        }
    }
}
