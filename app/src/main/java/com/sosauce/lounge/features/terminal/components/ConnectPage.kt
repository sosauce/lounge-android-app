@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.terminal.components

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ui.components.CuteHero
import com.sosauce.lounge.features.terminal.TerminalState
import com.sosauce.nekobites.animations.icon
import com.sosauce.nekobites.animations.rememberClipboardIconController
import kotlinx.coroutines.launch

@Composable
fun ConnectPage(
    publicKey: String,
    state: TerminalState.Disconnected,
    onConnect: () -> Unit,
    onForgetHostKey: () -> Unit
) {
    CuteHero(
        icon = R.drawable.terminal,
        title = stringResource(R.string.terminal),
        description = stringResource(R.string.terminal_setup_description),
        size = 140.dp,
        modifier = Modifier.padding(bottom = 14.dp)
    )
    CopyCard(label = stringResource(R.string.terminal_public_key), text = publicKey)
    CopyCard(
        label = stringResource(R.string.terminal_add_key_command),
        text = "mkdir -p -m 700 ~/.ssh && echo '$publicKey' >> ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys"
    )
    ErrorText(state.error)
    if (state.hasHostKeyChanged) {
        TextButton(onClick = onForgetHostKey, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.terminal_reset_host), color = MaterialTheme.colorScheme.error)
        }
    } else {
        Button(onClick = onConnect, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.terminal_connect))
        }
    }
}

@Composable
private fun CopyCard(label: String, text: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copyIcon = rememberClipboardIconController()
    val copyStatus by copyIcon.status.collectAsStateWithLifecycle()
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, end = 8.dp, bottom = 12.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmallEmphasized,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    copyIcon.setSuccess()
                    scope.launch { clipboard.setClipEntry(ClipData.newPlainText(label, text).toClipEntry()) }
                },
                shapes = IconButtonDefaults.shapes()
            ) {
                Icon(copyStatus.icon(R.drawable.copy), stringResource(R.string.copy_text, label))
            }
        }
    }
}
