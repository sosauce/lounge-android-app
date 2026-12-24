@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.transfers

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ui.components.CuteListItem
import com.sosauce.lounge.core.ui.components.CuteListItemDefaults
import com.sosauce.lounge.core.ui.components.CuteNavigationButtonSurface
import com.sosauce.lounge.core.ui.components.TonalButton
import com.sosauce.lounge.core.utils.formatBytes
import com.sosauce.nekobites.components.NoXFound
import com.sosauce.nekobites.components.settings.SettingsIconBadge

@Composable
fun TransfersScreen(viewModel: TransfersViewModel, onNavigateUp: () -> Unit) {
    val transfers by viewModel.transfers.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        bottomBar = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 15.dp)
            ) {
                CuteNavigationButtonSurface(onNavigateUp = onNavigateUp)
                AnimatedVisibility(transfers.any { it.status == TransferStatus.Done }) {
                    TonalButton(
                        icon = R.drawable.check,
                        iconDescription = null,
                        text = stringResource(R.string.clear_finished),
                        onClick = viewModel::clearFinished
                    )
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            contentPadding = paddingValues,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "header") {
                Text(
                    text = stringResource(R.string.transfers),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                )
            }
            if (transfers.isEmpty()) {
                item(key = "empty") {
                    NoXFound(
                        headlineText = R.string.no_transfers,
                        bodyText = R.string.no_transfers_description,
                        icon = R.drawable.transfers
                    )
                }
            }
            itemsIndexed(transfers, key = { _, progress -> progress.transfer.id }) { index, progress ->
                val transfer = progress.transfer
                val downloadedUri = (transfer.task as? TransferTask.Download)
                    ?.destinationUri
                    ?.takeIf { transfer.isDone }
                CuteListItem(
                    modifier = Modifier
                        .animateItem()
                        .padding(horizontal = 10.dp),
                    onClick = downloadedUri?.let { { context.openFile(it, transfer.mimeType) } },
                    shape = CuteListItemDefaults.getItemShape(index, transfers.size),
                    backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                    leadingContent = {
                        SettingsIconBadge(
                            icon = if (transfer.task is TransferTask.Upload) R.drawable.upload else R.drawable.download,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    },
                    trailingContent = {
                        TransferActions(
                            status = progress.status,
                            onRetry = { viewModel.retry(transfer) },
                            onCancel = { viewModel.cancel(transfer) }
                        )
                    }
                ) { TransferDetails(progress) }
            }
        }
    }
}

@Composable
private fun TransferDetails(progress: TransferProgress) {
    Text(
        text = progress.transfer.name,
        style = MaterialTheme.typography.titleMediumEmphasized,
        maxLines = 1,
        modifier = Modifier.basicMarquee()
    )
    if (progress.status == TransferStatus.Running) {
        val indicatorModifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
        if (progress.transferredBytes > 0) {
            LinearWavyProgressIndicator(progress = { progress.fraction }, modifier = indicatorModifier)
        } else {
            LinearWavyProgressIndicator(modifier = indicatorModifier)
        }
    }
    Text(
        text = progress.description(),
        style = MaterialTheme.typography.bodySmallEmphasized,
        color = if (progress.status == TransferStatus.Failed) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

@Composable
private fun TransferActions(status: TransferStatus, onRetry: () -> Unit, onCancel: () -> Unit) {
    if (status == TransferStatus.Failed || status == TransferStatus.Waiting) {
        IconButton(onClick = onRetry, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(R.drawable.retry), stringResource(R.string.retry))
        }
    }
    if (status != TransferStatus.Done) {
        IconButton(onClick = onCancel, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(R.drawable.close), stringResource(R.string.cancel))
        }
    }
}

@Composable
private fun TransferProgress.description(): String {
    val isUpload = transfer.task is TransferTask.Upload
    val total = formatBytes(transfer.size)
    return when (status) {
        TransferStatus.Waiting -> stringResource(R.string.transfer_waiting)
        TransferStatus.Running -> stringResource(
            if (isUpload) R.string.transfer_uploading else R.string.transfer_downloading,
            formatBytes(transferredBytes),
            total
        )

        TransferStatus.Done -> stringResource(
            if (isUpload) R.string.transfer_uploaded else R.string.transfer_downloaded,
            total
        )

        TransferStatus.Failed -> transfer.error ?: stringResource(R.string.transfer_cancelled)
    }
}

private fun Context.openFile(uri: String, mimeType: String) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri.toUri(), mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}
