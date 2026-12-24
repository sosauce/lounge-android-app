package com.sosauce.lounge.features.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.lounge.core.datastore.BrowsePreferences
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrashState(
    val items: List<Item> = emptyList(),
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val isGrid: Boolean = true
)

class TrashViewModel(
    private val api: LoungeApi,
    preferences: BrowsePreferences
) : ViewModel() {
    private val _state = MutableStateFlow(TrashState())
    val state = _state.asStateFlow()

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            api.changes.onStart { emit(Unit) }.collectLatest { load() }
        }
        viewModelScope.launch {
            preferences.isGrid.collect { isGrid -> _state.update { it.copy(isGrid = isGrid) } }
        }
    }

    fun retry() {
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch { load() }
    }

    fun restore(items: List<Item>) = perform { items.forEach { api.restore(it.id) } }

    fun deleteForever(items: List<Item>) = perform { items.forEach { api.deleteForever(it.id) } }

    fun empty() = perform { api.emptyTrash() }

    private fun perform(action: suspend () -> Unit) {
        viewModelScope.launch {
            suspendRunCatching(action).onFailure { _messages.send(it.toUiText()) }
        }
    }

    private suspend fun load() {
        suspendRunCatching { api.trash() }
            .onSuccess { items -> _state.update { it.copy(items = items, isLoading = false, error = null) } }
            .onFailure { failure ->
                _state.update { it.copy(isLoading = false, error = failure.toUiText()) }
            }
    }
}
