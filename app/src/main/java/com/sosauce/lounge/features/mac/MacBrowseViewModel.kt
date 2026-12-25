package com.sosauce.lounge.features.mac

import android.net.Uri
import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.R
import com.sosauce.lounge.core.datastore.BrowsePreferences
import com.sosauce.lounge.core.datastore.Sorting
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.MacStore
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.network.SortField
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.browse.BrowseState
import com.sosauce.lounge.features.transfers.TransferManager
import com.sosauce.lounge.features.transfers.TransferStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MacBrowseState(val isSetUp: Boolean = true, val browse: BrowseState = BrowseState())

class MacBrowseViewModel(
    screen: Screen.MacFolder,
    private val mac: MacClient,
    private val macStore: MacStore,
    private val transfers: TransferManager,
    private val preferences: BrowsePreferences
) : ViewModel() {
    val path = screen.path
    val query = TextFieldState()

    private val _state = MutableStateFlow(MacBrowseState())
    val state = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val refreshes = MutableSharedFlow<Unit>()

    init {
        viewModelScope.launch {
            combine(
                macStore.connection.map { it != null },
                preferences.sorting,
                merge(mac.changes, refreshes).onStart { emit(Unit) }
            ) { isSetUp, sorting, _ -> isSetUp to sorting }
                .collectLatest { (isSetUp, sorting) -> load(isSetUp, sorting) }
        }
        viewModelScope.launch {
            preferences.isGrid.collect { isGrid -> updateBrowse { it.copy(isGrid = isGrid) } }
        }
        viewModelScope.launch {
            transfers.transfers.collect { all ->
                val active = all.count {
                    it.status == TransferStatus.Running || it.status == TransferStatus.Waiting
                }
                updateBrowse { it.copy(activeTransfers = active) }
            }
        }
    }

    fun refresh() {
        updateBrowse { it.copy(isRefreshing = true) }
        viewModelScope.launch { refreshes.emit(Unit) }
    }

    fun toggleLayout() {
        viewModelScope.launch { preferences.setGrid(!_state.value.browse.isGrid) }
    }

    fun sortBy(sorting: Sorting) {
        viewModelScope.launch { preferences.setSorting(sorting) }
    }

    fun createFolder(name: String) = perform { mac.createFolder(path, name) }

    fun rename(item: Item, name: String) = perform { mac.rename(item.id, name) }

    fun delete(items: List<Item>) = perform {
        items.forEach { mac.delete(it.id) }
        _messages.send(UiText.Plural(R.plurals.mac_deleted, items.size))
    }

    fun download(items: List<Item>) = perform {
        transfers.download(items, isOnMac = true)
        _messages.send(UiText.Plural(R.plurals.downloading, items.size))
    }

    fun upload(uris: List<Uri>) = perform {
        transfers.upload(uris, path, isOnMac = true)
        _messages.send(UiText.Plural(R.plurals.uploading, uris.size))
    }

    private fun perform(action: suspend () -> Unit) {
        viewModelScope.launch {
            suspendRunCatching(action).onFailure { _messages.send(it.toUiText()) }
        }
    }

    private fun updateBrowse(change: (BrowseState) -> BrowseState) {
        _state.update { it.copy(browse = change(it.browse)) }
    }

    private suspend fun load(isSetUp: Boolean, sorting: Sorting) {
        _state.update { it.copy(isSetUp = isSetUp) }
        updateBrowse { it.copy(sorting = sorting, error = null) }
        if (!isSetUp) {
            updateBrowse { it.copy(items = emptyList(), isLoading = false, isRefreshing = false) }
            return
        }
        suspendRunCatching { mac.items(path).sortedWith(sorting.comparator()) }
            .onSuccess { items ->
                updateBrowse { it.copy(items = items, isLoading = false, isRefreshing = false) }
            }
            .onFailure { failure ->
                val error = failure.toUiText()
                if (_state.value.browse.items.isNotEmpty()) _messages.send(error)
                updateBrowse { it.copy(error = error, isLoading = false, isRefreshing = false) }
            }
    }
}

fun Sorting.comparator(): Comparator<Item> {
    val byName = compareBy<Item, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    val byField = when (field) {
        SortField.Name -> byName
        SortField.UpdatedAt -> compareBy { it.updatedAt }
        SortField.Size -> compareBy { it.size }
    }
    return compareBy<Item> { !it.isFolder }
        .then(if (isDescending) byField.reversed() else byField)
        .then(byName)
}
