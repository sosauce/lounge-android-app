package com.sosauce.lounge.features.picker

import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.network.SortField
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.transfers.TransferManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FolderPickerState(
    val path: List<Item> = emptyList(),
    val folders: List<Item> = emptyList(),
    val isLoading: Boolean = true,
    val isConfirming: Boolean = false,
    val error: UiText? = null
)

sealed interface FolderPickerEvent {
    data object Done : FolderPickerEvent
    data class Failed(val message: UiText) : FolderPickerEvent
}

class FolderPickerViewModel(
    private val screen: Screen.FolderPicker,
    private val api: LoungeApi,
    private val transfers: TransferManager
) : ViewModel() {
    val isUpload: Boolean = screen.urisToUpload.isNotEmpty()

    private val _state = MutableStateFlow(FolderPickerState())
    val state = _state.asStateFlow()

    private val _events = Channel<FolderPickerEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var loading: Job? = null

    init {
        load()
    }

    fun open(folder: Item) {
        _state.update { it.copy(path = it.path + folder) }
        load()
    }

    fun goUp() {
        _state.update { it.copy(path = it.path.dropLast(1)) }
        load()
    }

    fun load() {
        loading?.cancel()
        _state.update { it.copy(folders = emptyList(), isLoading = true, error = null) }
        loading = viewModelScope.launch {
            suspendRunCatching { api.items(currentFolderId(), SortField.Name, descending = false) }
                .onSuccess { items ->
                    val folders = items.filter { it.isFolder && it.id !in screen.itemsToMove }
                    _state.update { it.copy(folders = folders, isLoading = false) }
                }
                .onFailure { failure ->
                    _state.update { it.copy(isLoading = false, error = failure.toUiText()) }
                }
        }
    }

    fun confirm() {
        if (_state.value.isConfirming) return
        _state.update { it.copy(isConfirming = true) }
        val destinationId = currentFolderId()
        viewModelScope.launch {
            suspendRunCatching {
                if (isUpload) {
                    transfers.upload(screen.urisToUpload.map { it.toUri() }, destinationId)
                } else {
                    screen.itemsToMove.forEach { api.move(it, destinationId) }
                }
            }
                .onSuccess { _events.send(FolderPickerEvent.Done) }
                .onFailure { _events.send(FolderPickerEvent.Failed(it.toUiText())) }
            _state.update { it.copy(isConfirming = false) }
        }
    }

    private fun currentFolderId(): String? = _state.value.path.lastOrNull()?.id
}
