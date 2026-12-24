package com.sosauce.lounge.features.browse

import android.net.Uri
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.lounge.R
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.datastore.BrowsePreferences
import com.sosauce.lounge.core.datastore.Sorting
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.transfers.TransferManager
import com.sosauce.lounge.features.transfers.TransferStatus
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseState(
    val items: List<Item> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: UiText? = null,
    val isGrid: Boolean = true,
    val sorting: Sorting = Sorting(),
    val activeTransfers: Int = 0
)

class BrowseViewModel(
    screen: Screen,
    private val api: LoungeApi,
    private val transfers: TransferManager,
    private val preferences: BrowsePreferences
) : ViewModel() {
    val folder: Item? = (screen as? Screen.Folder)?.folder
    val isSearch: Boolean = screen is Screen.Search
    val query = TextFieldState()

    private val _state = MutableStateFlow(BrowseState())
    val state = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val refreshes = MutableSharedFlow<Unit>()

    init {
        viewModelScope.launch {
            combine(
                preferences.sorting,
                queries(),
                merge(api.changes, refreshes).onStart { emit(Unit) }
            ) { sorting, query, _ -> sorting to query }
                .collectLatest { (sorting, query) -> load(sorting, query) }
        }
        viewModelScope.launch {
            preferences.isGrid.collect { isGrid -> _state.update { it.copy(isGrid = isGrid) } }
        }
        viewModelScope.launch {
            transfers.transfers.collect { all ->
                val active = all.count {
                    it.status == TransferStatus.Running || it.status == TransferStatus.Waiting
                }
                _state.update { it.copy(activeTransfers = active) }
            }
        }
    }

    fun refresh() {
        _state.update { it.copy(isRefreshing = true) }
        viewModelScope.launch { refreshes.emit(Unit) }
    }

    fun toggleLayout() {
        viewModelScope.launch { preferences.setGrid(!_state.value.isGrid) }
    }

    fun sortBy(sorting: Sorting) {
        viewModelScope.launch { preferences.setSorting(sorting) }
    }

    fun createFolder(name: String) = perform { api.createFolder(name, folder?.id) }

    fun rename(item: Item, name: String) = perform { api.rename(item.id, name) }

    fun moveToTrash(items: List<Item>) = perform {
        items.forEach { api.moveToTrash(it.id) }
        _messages.send(UiText.Plural(R.plurals.moved_to_trash, items.size))
    }

    fun download(items: List<Item>) = perform {
        val files = items.filterNot { it.isFolder }
        transfers.download(files)
        _messages.send(UiText.Plural(R.plurals.downloading, files.size))
    }

    fun upload(uris: List<Uri>) = perform {
        transfers.upload(uris, folder?.id)
        _messages.send(UiText.Plural(R.plurals.uploading, uris.size))
    }

    private fun perform(action: suspend () -> Unit) {
        viewModelScope.launch {
            suspendRunCatching(action).onFailure { _messages.send(it.toUiText()) }
        }
    }

    @OptIn(FlowPreview::class)
    private fun queries(): Flow<String> =
        if (isSearch) snapshotFlow { query.text.toString().trim() }.debounce(300) else flowOf("")

    private suspend fun load(sorting: Sorting, query: String) {
        _state.update { it.copy(sorting = sorting, error = null) }
        suspendRunCatching { fetch(sorting, query) }
            .onSuccess { items ->
                _state.update {
                    it.copy(
                        items = items.sortedBy { item -> !item.isFolder },
                        isLoading = false,
                        isRefreshing = false
                    )
                }
            }
            .onFailure { failure ->
                val error = failure.toUiText()
                if (_state.value.items.isNotEmpty()) _messages.send(error)
                _state.update { it.copy(error = error, isLoading = false, isRefreshing = false) }
            }
    }

    private suspend fun fetch(sorting: Sorting, query: String): List<Item> = when {
        !isSearch -> api.items(folder?.id, sorting.field, sorting.isDescending)
        query.isEmpty() -> emptyList()
        else -> api.search(query)
    }
}
