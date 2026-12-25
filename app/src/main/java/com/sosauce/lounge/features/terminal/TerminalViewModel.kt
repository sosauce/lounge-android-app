package com.sosauce.lounge.features.terminal

import android.content.Context
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sosauce.lounge.R
import com.sosauce.lounge.core.mac.MacStore
import com.sosauce.lounge.core.ssh.SshKeyStore
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.suspendRunCatching
import com.sosauce.lounge.core.utils.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.crypto.Cipher

private const val LOCK_AFTER_MS = 60_000L

data class TerminalScreenState(
    val isLoading: Boolean = true,
    val isMacSetUp: Boolean = true,
    val publicKey: String? = null,
    val isUnlocked: Boolean = false,
    val error: UiText? = null
)

class TerminalViewModel(
    private val context: Context,
    private val macStore: MacStore,
    private val keys: SshKeyStore,
    private val session: TerminalSession
) : ViewModel() {
    val sessionState = session.state

    private val _state = MutableStateFlow(TerminalScreenState())
    val state = _state.asStateFlow()

    private val _unlockRequests = Channel<Cipher>(Channel.CONFLATED)
    val unlockRequests = _unlockRequests.receiveAsFlow()

    private var leftAt: Long? = null

    init {
        viewModelScope.launch {
            combine(macStore.connection, keys.publicKey) { mac, publicKey -> (mac != null) to publicKey }
                .collect { (isMacSetUp, publicKey) ->
                    val isOpening = _state.value.isLoading
                    _state.update {
                        it.copy(isLoading = false, isMacSetUp = isMacSetUp, publicKey = publicKey)
                    }
                    if (isOpening) unlockIfPossible()
                }
        }
    }

    fun requestUnlock() = perform {
        val hasKey = _state.value.publicKey != null
        val cipher = when {
            !canUseBiometrics() -> return@perform showError(R.string.terminal_no_biometrics)
            hasKey -> keys.lockedDecryptionCipher()
            else -> keys.lockedEncryptionCipher()
        }
        if (cipher == null) {
            session.disconnect()
            keys.deleteKeyPair()
            showError(R.string.terminal_key_invalidated)
        } else {
            _unlockRequests.send(cipher)
        }
    }

    fun onUnlocked(cipher: Cipher) = perform {
        if (_state.value.publicKey == null) {
            keys.createKeyPair(cipher)
            _state.update { it.copy(isUnlocked = true) }
        } else {
            val keyPair = keys.keyPair(cipher)
            _state.update { it.copy(isUnlocked = true) }
            macStore.connection.first()?.let { session.connect(it, keyPair) }
        }
    }

    fun onUnlockFailed(message: String) {
        _state.update { it.copy(error = UiText.Plain(message)) }
    }

    fun trustHost() = session.trustHost()

    fun disconnect() = session.disconnect()

    fun forgetHostKey() = perform {
        keys.forgetTrustedHost()
        requestUnlock()
    }

    fun onLeft() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun onReturned() {
        val awayMs = SystemClock.elapsedRealtime() - (leftAt ?: return)
        leftAt = null
        if (awayMs >= LOCK_AFTER_MS && _state.value.isUnlocked) {
            _state.update { it.copy(isUnlocked = false) }
            unlockIfPossible()
        }
    }

    private fun unlockIfPossible() {
        if (_state.value.isMacSetUp && _state.value.publicKey != null) requestUnlock()
    }

    private fun canUseBiometrics(): Boolean =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    private fun showError(@StringRes messageId: Int) {
        _state.update { it.copy(error = UiText.Resource(messageId)) }
    }

    private fun perform(action: suspend () -> Unit) {
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            suspendRunCatching(action).onFailure { failure ->
                _state.update { it.copy(error = failure.toUiText()) }
            }
        }
    }
}
