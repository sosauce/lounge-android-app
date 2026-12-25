package com.sosauce.lounge.features.terminal

import android.content.Context
import android.system.ErrnoException
import android.system.OsConstants
import com.sosauce.lounge.R
import com.sosauce.lounge.core.mac.MacConnection
import com.sosauce.lounge.core.ssh.HostKey
import com.sosauce.lounge.core.ssh.SshConnection
import com.sosauce.lounge.core.ssh.SshKeyStore
import com.sosauce.lounge.core.ssh.UntrustedHostException
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.core.utils.toUiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.userauth.UserAuthException
import org.connectbot.terminal.TerminalDimensions
import org.connectbot.terminal.TerminalEmulator
import org.connectbot.terminal.TerminalEmulatorFactory
import java.io.IOException
import java.security.KeyPair

private const val SSH_PORT = 22
private const val READ_BUFFER_BYTES = 16 * 1024
private const val INITIAL_COLUMNS = 80
private const val INITIAL_ROWS = 24
private const val UI_RELEASE_DELAY_MS = 1_000L

sealed interface TerminalState {
    data class Disconnected(val error: UiText? = null, val hasHostKeyChanged: Boolean = false) : TerminalState
    data object Connecting : TerminalState
    data class ConfirmingHost(val hostKey: HostKey) : TerminalState
    data class Connected(val emulator: TerminalEmulator) : TerminalState
}

private class HostKeyChangedException : Exception()

private class ConnectionLostException : Exception()

class TerminalSession(
    private val context: Context,
    private val keys: SshKeyStore,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<TerminalState>(TerminalState.Disconnected())
    val state = _state.asStateFlow()

    private var job: Job? = null
    private var hostConfirmation = CompletableDeferred<Unit>()

    fun connect(mac: MacConnection, keyPair: KeyPair) {
        if (_state.value !is TerminalState.Disconnected) return
        _state.value = TerminalState.Connecting
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = try {
                run(mac, keyPair)
                TerminalState.Disconnected()
            } catch (exception: Exception) {
                if (currentCoroutineContext().isActive) exception.toState() else TerminalState.Disconnected()
            }
            _state.value = result
        }
        TerminalService.start(context)
    }

    fun trustHost() {
        hostConfirmation.complete(Unit)
    }

    fun disconnect() {
        job?.cancel()
    }

    private suspend fun run(mac: MacConnection, keyPair: KeyPair) {
        val trustedKey = keys.trustedKeyOf(mac.host)
        try {
            runShell(mac, keyPair, trustedKey)
        } catch (exception: UntrustedHostException) {
            if (trustedKey != null) throw HostKeyChangedException()
            confirm(exception.hostKey)
            keys.trust(mac.host, exception.hostKey)
            _state.value = TerminalState.Connecting
            runShell(mac, keyPair, exception.hostKey.text)
        }
    }

    private suspend fun confirm(hostKey: HostKey) {
        hostConfirmation = CompletableDeferred()
        _state.value = TerminalState.ConfirmingHost(hostKey)
        hostConfirmation.await()
    }

    private suspend fun runShell(mac: MacConnection, keyPair: KeyPair, trustedKey: String?) = coroutineScope {
        val connection = SshConnection(mac.host, SSH_PORT, trustedKey)
        val closeWhenCancelled = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { connection.close() }
            }
        }
        try {
            withContext(Dispatchers.IO) {
                connection.connect()
                ensureActive()
                val shell = connection.openShell(mac.username, keyPair, INITIAL_COLUMNS, INITIAL_ROWS)
                ensureActive()
                relay(shell)
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { connection.close() }
            closeWhenCancelled.cancel()
        }
    }

    private suspend fun relay(shell: Session.Shell) {
        val input = Channel<ByteArray>(Channel.UNLIMITED)
        val sizes = Channel<TerminalDimensions>(Channel.CONFLATED)
        val emulator = TerminalEmulatorFactory.create(
            initialRows = INITIAL_ROWS,
            initialCols = INITIAL_COLUMNS,
            onKeyboardInput = { input.trySend(it) },
            onResize = { sizes.trySend(it) }
        )
        _state.value = TerminalState.Connected(emulator)
        try {
            coroutineScope {
                launch {
                    for (bytes in input) {
                        shell.outputStream.write(bytes)
                        shell.outputStream.flush()
                    }
                }
                launch {
                    for (size in sizes) {
                        shell.changeWindowDimensions(size.columns, size.rows, size.widthPixels, size.heightPixels)
                    }
                }
                val buffer = ByteArray(READ_BUFFER_BYTES)
                while (true) {
                    val count = shell.inputStream.read(buffer)
                    if (count < 0) break
                    emulator.writeInput(buffer, 0, count)
                }
                coroutineContext.cancelChildren()
            }
        } catch (_: IOException) {
            throw ConnectionLostException()
        } finally {
            scope.launch(Dispatchers.Main) {
                delay(UI_RELEASE_DELAY_MS)
                emulator.close()
            }
        }
    }
}

private fun Exception.toState(): TerminalState.Disconnected {
    val causes = generateSequence<Throwable>(this) { it.cause }
    return when {
        this is HostKeyChangedException ->
            TerminalState.Disconnected(UiText.Resource(R.string.terminal_host_changed), hasHostKeyChanged = true)

        this is ConnectionLostException -> disconnected(R.string.terminal_connection_lost)
        causes.any { it is UserAuthException } -> disconnected(R.string.terminal_key_rejected)
        causes.any { it is ErrnoException && it.errno == OsConstants.ECONNREFUSED } ->
            disconnected(R.string.terminal_refused)

        this is IOException -> disconnected(R.string.terminal_unreachable)
        else -> TerminalState.Disconnected(toUiText())
    }
}

private fun disconnected(messageId: Int) = TerminalState.Disconnected(UiText.Resource(messageId))
