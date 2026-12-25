@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.terminal

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.biometric.AuthenticationRequest.Biometric.Strength.Class3
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.AuthenticationResult
import androidx.biometric.BiometricPrompt
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ssh.HostKey
import com.sosauce.lounge.core.ui.components.CuteHero
import com.sosauce.lounge.core.ui.components.CuteNavigationButton
import com.sosauce.lounge.core.ui.components.LoadingState
import com.sosauce.lounge.core.utils.rememberNotificationGate
import com.sosauce.lounge.features.mac.MacSetupHero
import com.sosauce.lounge.features.mac.MacTabs
import com.sosauce.lounge.features.terminal.components.ConnectPage
import com.sosauce.lounge.features.terminal.components.ErrorText
import com.sosauce.lounge.features.terminal.components.KeyRow
import com.sosauce.lounge.features.terminal.components.TerminalInputView
import com.sosauce.nekobites.helpers.ObserveAsEvents
import kotlinx.coroutines.flow.first
import org.connectbot.terminal.Terminal
import org.connectbot.terminal.TerminalEmulator

private val DISMISSALS = setOf(
    BiometricPrompt.ERROR_USER_CANCELED,
    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
    BiometricPrompt.ERROR_CANCELED
)

@Composable
fun TerminalScreen(viewModel: TerminalViewModel, onSetUpMac: () -> Unit, onNavigateUp: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val session by viewModel.sessionState.collectAsState()
    val promptTitle = stringResource(R.string.terminal_unlock)
    val launcher = rememberAuthenticationLauncher { result ->
        when (result) {
            is AuthenticationResult.Success -> result.crypto?.cipher?.let(viewModel::onUnlocked)
            is AuthenticationResult.Error -> if (result.errorCode !in DISMISSALS) {
                viewModel.onUnlockFailed(result.errString.toString())
            }

            is AuthenticationResult.CustomFallbackSelected -> Unit
        }
    }
    ObserveAsEvents(viewModel.unlockRequests) { cipher ->
        launcher.launch(
            biometricRequest(promptTitle) {
                setMinStrength(Class3(BiometricPrompt.CryptoObject(cipher)))
                setIsConfirmationRequired(false)
            }
        )
    }
    LifecycleStartEffect(viewModel) {
        viewModel.onReturned()
        onStopOrDispose { viewModel.onLeft() }
    }
    HideFromScreenshots()

    val currentSession = session
    if (state.isUnlocked && currentSession is TerminalState.Connected) {
        TerminalView(currentSession.emulator)
        return
    }
    if (state.isUnlocked && currentSession is TerminalState.ConfirmingHost) {
        HostKeyDialog(
            hostKey = currentSession.hostKey,
            onTrust = viewModel::trustHost,
            onDismiss = viewModel::disconnect
        )
    }

    Scaffold(
        bottomBar = {
            Column {
                MacTabs(isTerminal = true, onSwitch = onNavigateUp)
                CuteNavigationButton(onNavigateUp = onNavigateUp)
            }
        }
    ) { paddingValues ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(paddingValues)
                .padding(24.dp)
        ) {
            val publicKey = state.publicKey
            when {
                state.isLoading -> LoadingState()
                !state.isMacSetUp -> MacSetupHero(onSetUp = onSetUpMac)
                publicKey == null -> ActionPage(
                    icon = R.drawable.key_filled,
                    title = stringResource(R.string.terminal_no_key),
                    description = stringResource(R.string.terminal_no_key_description),
                    action = stringResource(R.string.terminal_create_key),
                    onAction = viewModel::requestUnlock
                ) { ErrorText(state.error) }

                !state.isUnlocked -> ActionPage(
                    icon = R.drawable.lock_filled,
                    title = stringResource(R.string.terminal_locked),
                    description = stringResource(R.string.terminal_locked_description),
                    action = stringResource(R.string.unlock),
                    onAction = viewModel::requestUnlock
                ) { ErrorText(state.error) }

                currentSession is TerminalState.Disconnected -> {
                    ErrorText(state.error)
                    ConnectPage(
                        publicKey = publicKey,
                        state = currentSession,
                        onConnect = viewModel::requestUnlock,
                        onForgetHostKey = viewModel::forgetHostKey
                    )
                }

                else -> LoadingState()
            }
        }
    }
}

@Composable
private fun ActionPage(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    action: String,
    onAction: () -> Unit,
    error: @Composable ColumnScope.() -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        CuteHero(icon = icon, title = title, description = description)
        error()
        Button(onClick = onAction, shapes = ButtonDefaults.shapes()) { Text(action) }
    }
}

@Composable
private fun TerminalView(emulator: TerminalEmulator) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val windowInfo = LocalWindowInfo.current
    val keyboard = remember { TerminalKeyboard(emulator::dispatchKey, emulator::dispatchCharacter) }
    val inputView = remember { TerminalInputView(context, keyboard) }
    val askForNotifications = rememberNotificationGate()
    LaunchedEffect(Unit) { askForNotifications() }
    LaunchedEffect(inputView) {
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        inputView.doOnLayout { inputView.showKeyboard() }
    }
    LaunchedEffect(emulator, colors) {
        emulator.setDefaultColors(colors.onBackground.toArgb(), colors.background.toArgb())
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
    ) {
        Terminal(
            terminalEmulator = emulator,
            backgroundColor = colors.background,
            foregroundColor = colors.onBackground,
            onTerminalTap = inputView::showKeyboard,
            modifier = Modifier.weight(1f)
        )
        AndroidView(factory = { inputView }, modifier = Modifier.size(1.dp))
        KeyRow(keyboard)
    }
}

@Composable
private fun HostKeyDialog(hostKey: HostKey, onTrust: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.laptop_mac), null) },
        title = { Text(stringResource(R.string.terminal_trust_host)) },
        text = {
            Text(
                stringResource(
                    R.string.terminal_trust_host_description,
                    hostKey.fingerprint,
                    "ssh-keygen -lf ${hostKey.macFile}"
                )
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = onTrust, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.terminal_trust))
            }
        }
    )
}

@Composable
private fun HideFromScreenshots() {
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}
