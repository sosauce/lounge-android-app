package com.sosauce.lounge.features.login

import android.content.Context
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.session.SessionStore
import com.sosauce.lounge.core.session.parseServerUrl
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.lacksLocalNetworkAccess
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.transfers.TransferManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class LoginState(val isLoading: Boolean = false, val error: UiText? = null)

class LoginViewModel(
    private val context: Context,
    private val api: LoungeApi,
    private val sessionStore: SessionStore,
    private val transfers: TransferManager
) : ViewModel() {
    val serverUrl = TextFieldState()
    val password = TextFieldState()

    private val _state = MutableStateFlow(LoginState())
    val state = _state.asStateFlow()

    private val _localNetworkRequests = Channel<Unit>(Channel.CONFLATED)
    val localNetworkRequests = _localNetworkRequests.receiveAsFlow()

    private var hasAskedForLocalNetwork = false

    init {
        viewModelScope.launch {
            sessionStore.lastServerUrl()?.let(serverUrl::setTextAndPlaceCursorAtEnd)
        }
    }

    fun signIn() {
        if (_state.value.isLoading) return
        val url = parseServerUrl(serverUrl.text.toString())
        if (url == null) {
            _state.update { it.copy(error = UiText.Resource(R.string.error_server_url)) }
            return
        }
        _state.value = LoginState(isLoading = true)
        viewModelScope.launch {
            suspendRunCatching { startSession(url) }.onFailure { failure ->
                _state.value = LoginState(error = failure.toUiText())
                val mayBeBlocked = failure is IOException && context.lacksLocalNetworkAccess()
                if (mayBeBlocked && !hasAskedForLocalNetwork) {
                    hasAskedForLocalNetwork = true
                    _localNetworkRequests.send(Unit)
                }
            }
        }
    }

    private suspend fun startSession(url: String) {
        val token = api.login(url, password.text.toString())
        val isSameServer = sessionStore.lastServerUrl() == url
        if (!isSameServer) transfers.cancelAll()
        sessionStore.save(url, token)
        password.clearText()
        if (isSameServer) transfers.resumeUnfinished()
        _state.value = LoginState()
    }
}
