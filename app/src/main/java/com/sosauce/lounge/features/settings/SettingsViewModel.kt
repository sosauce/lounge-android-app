package com.sosauce.lounge.features.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.MacStore
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.network.StorageUsage
import com.sosauce.lounge.core.session.SessionStore
import com.sosauce.lounge.core.ssh.SshKeyStore
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import com.sosauce.lounge.features.preview.macCacheFolder
import com.sosauce.lounge.features.preview.pdfCacheFolder
import com.sosauce.lounge.features.terminal.TerminalSession
import com.sosauce.lounge.features.transfers.TransferManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val LOGOUT_TIMEOUT_MS = 5_000L

data class SettingsState(
    val storage: StorageUsage? = null,
    val storageError: UiText? = null,
    val isSigningOut: Boolean = false
)

class SettingsViewModel(
    private val context: Context,
    private val api: LoungeApi,
    private val sessionStore: SessionStore,
    private val transfers: TransferManager,
    private val macStore: MacStore,
    private val mac: MacClient,
    private val terminal: TerminalSession,
    private val sshKeys: SshKeyStore
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsState())
    val state = _state.asStateFlow()

    init {
        loadStorage()
    }

    fun loadStorage() {
        _state.update { it.copy(storageError = null) }
        viewModelScope.launch {
            suspendRunCatching { api.storage() }
                .onSuccess { storage -> _state.update { it.copy(storage = storage) } }
                .onFailure { failure -> _state.update { it.copy(storageError = failure.toUiText()) } }
        }
    }

    fun signOut() {
        if (_state.value.isSigningOut) return
        _state.update { it.copy(isSigningOut = true) }
        viewModelScope.launch {
            transfers.cancelAll()
            macStore.clearPassword()
            mac.disconnect()
            terminal.disconnect()
            sshKeys.deleteKeyPair()
            sshKeys.forgetTrustedHost()
            withTimeoutOrNull(LOGOUT_TIMEOUT_MS) { suspendRunCatching { api.logout() } }
            withContext(Dispatchers.IO) { deleteCachedFiles() }
            sessionStore.clear()
        }
    }

    private fun deleteCachedFiles() {
        val imageLoader = SingletonImageLoader.get(context)
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
        context.pdfCacheFolder().deleteRecursively()
        context.macCacheFolder().deleteRecursively()
    }
}
