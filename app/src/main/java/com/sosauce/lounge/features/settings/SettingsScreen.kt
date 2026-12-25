@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.network.StorageUsage
import com.sosauce.lounge.core.session.LocalSession
import com.sosauce.lounge.core.ui.components.ConfirmDialog
import com.sosauce.lounge.core.ui.components.CuteNavigationButton
import com.sosauce.lounge.core.utils.formatBytes
import com.sosauce.nekobites.components.settings.ScrollPage
import com.sosauce.nekobites.components.settings.SettingsClickable
import com.sosauce.nekobites.components.settings.SettingsGroup
import com.sosauce.nekobites.components.settings.SettingsItem

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigate: (Screen) -> Unit,
    onNavigateUp: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var isConfirmingSignOut by remember { mutableStateOf(false) }

    if (isConfirmingSignOut) {
        ConfirmDialog(
            icon = R.drawable.logout,
            title = stringResource(R.string.sign_out),
            text = stringResource(R.string.sign_out_confirmation),
            onDismiss = { isConfirmingSignOut = false },
            onConfirm = viewModel::signOut
        )
    }

    Scaffold(bottomBar = { CuteNavigationButton(onNavigateUp = onNavigateUp) }) { paddingValues ->
        ScrollPage(paddingValues) {
            Text(
                text = stringResource(R.string.settings),
                style = MaterialTheme.typography.displaySmallEmphasized,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)
            )
            SettingsGroup(title = stringResource(R.string.storage)) {
                val storage = state.storage
                val error = state.storageError
                when {
                    storage != null -> StorageCard(storage)
                    error != null -> SettingsClickable(
                        title = stringResource(R.string.retry),
                        description = error.resolve(LocalResources.current),
                        icon = R.drawable.storage,
                        onClick = viewModel::loadStorage
                    )

                    else -> SettingsItem { LoadingIndicator(Modifier.padding(16.dp)) }
                }
            }
            SettingsGroup(title = stringResource(R.string.library)) {
                SettingsClickable(
                    title = stringResource(R.string.trash),
                    description = stringResource(R.string.trash_description),
                    icon = R.drawable.delete_filled,
                    onClick = { onNavigate(Screen.Trash) }
                )
                SettingsClickable(
                    title = stringResource(R.string.transfers),
                    description = stringResource(R.string.transfers_description),
                    icon = R.drawable.transfers,
                    onClick = { onNavigate(Screen.Transfers) }
                )
            }
            SettingsGroup(title = stringResource(R.string.my_mac)) {
                SettingsClickable(
                    title = stringResource(R.string.mac_connection),
                    description = stringResource(R.string.mac_connection_description),
                    icon = R.drawable.laptop_mac,
                    onClick = { onNavigate(Screen.MacSettings) }
                )
            }
            SettingsGroup(title = stringResource(R.string.server)) {
                SettingsClickable(
                    title = stringResource(R.string.sign_out),
                    description = LocalSession.current.baseUrl,
                    icon = R.drawable.logout,
                    enabled = !state.isSigningOut,
                    trailing = {
                        if (state.isSigningOut) LoadingIndicator(Modifier.size(32.dp))
                    },
                    onClick = { isConfirmingSignOut = true }
                )
            }
        }
    }
}

@Composable
private fun StorageCard(storage: StorageUsage) {
    SettingsItem {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = stringResource(R.string.storage_used, formatBytes(storage.usedBytes)),
                style = MaterialTheme.typography.headlineMediumEmphasized
            )
            LinearWavyProgressIndicator(
                progress = {
                    if (storage.totalBytes == 0L) 0f else storage.usedBytes / storage.totalBytes.toFloat()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = stringResource(
                    R.string.storage_free,
                    formatBytes(storage.freeBytes),
                    formatBytes(storage.totalBytes)
                ),
                style = MaterialTheme.typography.bodyMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
