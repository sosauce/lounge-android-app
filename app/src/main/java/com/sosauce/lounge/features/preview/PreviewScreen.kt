@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.preview

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.ui.components.CuteHero
import com.sosauce.lounge.core.ui.components.PawLoadingIndicator
import com.sosauce.lounge.core.ui.components.CuteNavigationButtonSurface
import com.sosauce.lounge.core.utils.formatBytes
import com.sosauce.lounge.core.utils.kind
import com.sosauce.lounge.core.utils.mimeTypeFromName
import com.sosauce.lounge.core.utils.openFile
import com.sosauce.lounge.core.utils.rememberDownloadGate
import com.sosauce.lounge.features.preview.components.ImagePreview
import com.sosauce.lounge.features.preview.components.MediaControls
import com.sosauce.lounge.features.preview.components.PdfPreview
import com.sosauce.lounge.features.preview.components.VideoPreview
import com.sosauce.nekobites.helpers.ObserveAsEvents

@Composable
fun PreviewScreen(viewModel: PreviewViewModel, onNavigateUp: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val item = viewModel.item
    val requestDownload = rememberDownloadGate()
    var areBarsVisible by rememberSaveable { mutableStateOf(true) }

    ObserveAsEvents(viewModel.messages) {
        Toast.makeText(context, it.resolve(resources), Toast.LENGTH_SHORT).show()
    }

    ObserveAsEvents(viewModel.filesToOpen) {
        context.openFile(it, item.mimeType ?: mimeTypeFromName(item.name))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (val current = state) {
            PreviewState.Loading -> PawLoadingIndicator()
            is PreviewState.Image -> ImagePreview(
                item = item,
                source = current.source,
                onTap = { areBarsVisible = !areBarsVisible },
                onError = viewModel::showImageFailure
            )

            is PreviewState.Media -> if (current.isVideo) {
                VideoPreview(current.player, onTap = { areBarsVisible = !areBarsVisible })
            } else {
                FileHero(item, formatBytes(item.size))
            }

            is PreviewState.Pdf -> PdfPreview(current.document)
            is PreviewState.Unavailable -> FileHero(item, current.reason.resolve(resources))
        }

        AnimatedVisibility(
            visible = areBarsVisible,
            enter = slideInVertically(spring()) { it } + fadeIn(),
            exit = slideOutVertically(spring()) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 15.dp)
            ) {
                (state as? PreviewState.Media)?.let { MediaControls(it.player) }
                PreviewBar(
                    name = item.name,
                    onNavigateUp = onNavigateUp,
                    onOpen = viewModel::openInAnotherApp.takeIf {
                        viewModel.isOnMac && state is PreviewState.Unavailable
                    },
                    onDownload = { requestDownload(viewModel::download) }
                )
            }
        }
    }
}

@Composable
private fun FileHero(item: Item, description: String) {
    CuteHero(
        icon = item.kind.icon,
        title = item.name,
        description = description,
        modifier = Modifier
            .statusBarsPadding()
            .padding(bottom = 160.dp)
    )
}

@Composable
private fun PreviewBar(
    name: String,
    onNavigateUp: () -> Unit,
    onOpen: (() -> Unit)?,
    onDownload: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        CuteNavigationButtonSurface(onNavigateUp = onNavigateUp)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.weight(1f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee()
                )
                if (onOpen != null) {
                    IconButton(onClick = onOpen, shapes = IconButtonDefaults.shapes()) {
                        Icon(painterResource(R.drawable.open_in_new), stringResource(R.string.open_in_another_app))
                    }
                }
                IconButton(onClick = onDownload, shapes = IconButtonDefaults.shapes()) {
                    Icon(painterResource(R.drawable.download), stringResource(R.string.download))
                }
            }
        }
    }
}
