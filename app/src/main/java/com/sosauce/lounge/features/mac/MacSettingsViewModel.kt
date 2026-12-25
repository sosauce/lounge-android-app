package com.sosauce.lounge.features.mac

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.lounge.R
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.MacConnection
import com.sosauce.lounge.core.mac.MacStore
import com.sosauce.lounge.core.mac.MacUnreachableException
import com.sosauce.lounge.core.mac.parseMacHost
import com.sosauce.lounge.core.mac.parseMacShare
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.lacksLocalNetworkAccess
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.transfers.TransferManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class MacSettingsState(val isLoading: Boolean = false, val error: UiText? = null)

class MacSettingsViewModel(
    private val context: Context,
    private val mac: MacClient,
    private val macStore: MacStore,
    private val transfers: TransferManager
) : ViewModel() {
    val host = TextFieldState()
    val share = TextFieldState()
    val username = TextFieldState()
    val password = TextFieldState()

    private val _state = MutableStateFlow(MacSettingsState())
    val state = _state.asStateFlow()

    private val _saved = Channel<Unit>(Channel.CONFLATED)
    val saved = _saved.receiveAsFlow()

    private val _localNetworkRequests = Channel<Unit>(Channel.CONFLATED)
    val localNetworkRequests = _localNetworkRequests.receiveAsFlow()

    private var hasAskedForLocalNetwork = false

    init {
        viewModelScope.launch {
            val details = macStore.lastDetails()
            host.setTextAndPlaceCursorAtEnd(details.host)
            share.setTextAndPlaceCursorAtEnd(details.share)
            username.setTextAndPlaceCursorAtEnd(details.username)
        }
    }

    fun save() {
        if (_state.value.isLoading) return
        val validHost = parseMacHost(host.text.toString()) ?: return showError(R.string.mac_invalid_host)
        val validShare = parseMacShare(share.text.toString()) ?: return showError(R.string.mac_invalid_share)
        val connection = MacConnection(
            host = validHost,
            share = validShare,
            username = username.text.toString().trim(),
            password = password.text.toString()
        )
        _state.value = MacSettingsState(isLoading = true)
        viewModelScope.launch {
            suspendRunCatching { verifyAndSave(connection) }
                .onSuccess { _saved.send(Unit) }
                .onFailure { failure ->
                    _state.value = MacSettingsState(error = failure.toUiText())
                    val mayBeBlocked = failure is MacUnreachableException && context.lacksLocalNetworkAccess()
                    if (mayBeBlocked && !hasAskedForLocalNetwork) {
                        hasAskedForLocalNetwork = true
                        _localNetworkRequests.send(Unit)
                    }
                }
        }
    }

    private fun showError(@StringRes messageId: Int) {
        _state.value = MacSettingsState(error = UiText.Resource(messageId))
    }

    private suspend fun verifyAndSave(connection: MacConnection) {
        mac.verify(connection)
        val previous = macStore.connection.first()
        if (previous != null && !previous.isSameShareAs(connection)) transfers.cancelUnfinishedOnMac()
        macStore.save(connection)
        password.clearText()
    }
}
