@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.mac

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ui.components.CuteHero
import com.sosauce.lounge.core.ui.components.CuteNavigationButton
import com.sosauce.lounge.core.ui.components.CuteTextField
import com.sosauce.lounge.core.ui.components.cuteTextFieldColors
import com.sosauce.nekobites.helpers.ObserveAsEvents

@Composable
fun MacSettingsScreen(viewModel: MacSettingsViewModel, onNavigateUp: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val localNetworkLauncher = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        if (isGranted) viewModel.save()
    }
    ObserveAsEvents(viewModel.localNetworkRequests) {
        localNetworkLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
    ObserveAsEvents(viewModel.saved) { onNavigateUp() }

    Scaffold(bottomBar = { CuteNavigationButton(onNavigateUp = onNavigateUp) }) { paddingValues ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(paddingValues)
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            CuteHero(
                icon = R.drawable.laptop_mac,
                title = stringResource(R.string.my_mac),
                description = stringResource(R.string.mac_setup_description),
                size = 140.dp,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            DetailField(
                state = viewModel.host,
                label = stringResource(R.string.mac_host),
                icon = R.drawable.server,
                isEnabled = !state.isLoading,
                keyboardType = KeyboardType.Uri
            )
            DetailField(
                state = viewModel.share,
                label = stringResource(R.string.mac_share),
                icon = R.drawable.folder_filled,
                isEnabled = !state.isLoading
            )
            DetailField(
                state = viewModel.username,
                label = stringResource(R.string.mac_username),
                icon = R.drawable.person_filled,
                isEnabled = !state.isLoading
            )
            SecureTextField(
                state = viewModel.password,
                placeholder = { Text(stringResource(R.string.password)) },
                leadingIcon = { Icon(painterResource(R.drawable.lock_filled), null) },
                enabled = !state.isLoading,
                shape = FloatingToolbarDefaults.ContainerShape,
                colors = cuteTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Go
                ),
                onKeyboardAction = { viewModel.save() },
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
            )
            AnimatedVisibility(state.error != null) {
                Text(
                    text = state.error?.resolve(LocalResources.current).orEmpty(),
                    style = MaterialTheme.typography.bodyMediumEmphasized,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
            Button(
                onClick = viewModel::save,
                enabled = !state.isLoading &&
                        viewModel.username.text.isNotBlank() &&
                        viewModel.password.text.isNotEmpty(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                AnimatedContent(state.isLoading) { isLoading ->
                    if (isLoading) {
                        LoadingIndicator(color = LocalContentColor.current, modifier = Modifier.size(32.dp))
                    } else {
                        Text(
                            text = stringResource(R.string.mac_connect),
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailField(
    state: TextFieldState,
    label: String,
    @DrawableRes icon: Int,
    isEnabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    CuteTextField(
        state = state,
        placeholder = label,
        leadingIcon = { Icon(painterResource(icon), label) },
        enabled = isEnabled,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = keyboardType,
            imeAction = ImeAction.Next
        ),
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
    )
}
