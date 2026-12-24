@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.login

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ui.components.CuteHero
import com.sosauce.lounge.core.ui.components.CuteTextField
import com.sosauce.lounge.core.ui.components.cuteTextFieldColors
import com.sosauce.nekobites.helpers.ObserveAsEvents

@Composable
fun LoginScreen(viewModel: LoginViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val localNetworkLauncher = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        if (isGranted) viewModel.signIn()
    }
    ObserveAsEvents(viewModel.localNetworkRequests) {
        localNetworkLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }

    Scaffold { paddingValues ->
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
                icon = R.drawable.paw,
                iconTint = Color.Unspecified,
                title = stringResource(R.string.login_title),
                description = stringResource(R.string.login_description),
                size = 180.dp,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            CuteTextField(
                state = viewModel.serverUrl,
                placeholder = stringResource(R.string.server_url_placeholder),
                leadingIcon = {
                    Icon(painterResource(R.drawable.server), stringResource(R.string.server_url))
                },
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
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
                onKeyboardAction = { viewModel.signIn() },
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .semantics { contentType = ContentType.Password }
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
                onClick = viewModel::signIn,
                enabled = !state.isLoading && viewModel.password.text.isNotEmpty(),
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
                            text = stringResource(R.string.sign_in),
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                    }
                }
            }
        }
    }
}
