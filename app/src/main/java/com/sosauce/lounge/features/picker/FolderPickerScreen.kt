@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.picker

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ui.components.CuteListItem
import com.sosauce.lounge.core.ui.components.CuteListItemDefaults
import com.sosauce.lounge.core.ui.components.CuteNavigationButtonSurface
import com.sosauce.lounge.core.ui.components.ErrorState
import com.sosauce.lounge.core.ui.components.ItemThumbnail
import com.sosauce.lounge.core.ui.components.LoadingState
import com.sosauce.nekobites.components.NoXFound
import com.sosauce.nekobites.helpers.ObserveAsEvents

@Composable
fun FolderPickerScreen(
    viewModel: FolderPickerViewModel,
    onDone: () -> Unit,
    onNavigateUp: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            FolderPickerEvent.Done -> onDone()
            is FolderPickerEvent.Failed ->
                Toast.makeText(context, event.message.resolve(resources), Toast.LENGTH_LONG).show()
        }
    }
    BackHandler(state.path.isNotEmpty()) { viewModel.goUp() }

    Scaffold(
        bottomBar = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 15.dp)
            ) {
                CuteNavigationButtonSurface(
                    onNavigateUp = { if (state.path.isEmpty()) onNavigateUp() else viewModel.goUp() }
                )
                Button(
                    onClick = viewModel::confirm,
                    enabled = !state.isConfirming && !state.isLoading && state.error == null,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                ) {
                    AnimatedContent(state.isConfirming) { isConfirming ->
                        if (isConfirming) {
                            LoadingIndicator(color = LocalContentColor.current, modifier = Modifier.size(32.dp))
                        } else {
                            Text(
                                text = stringResource(
                                    if (viewModel.isUpload) R.string.upload_here else R.string.move_here
                                ),
                                style = MaterialTheme.typography.titleMediumEmphasized
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            contentPadding = paddingValues,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "header") { PickerHeader(state) }
            val error = state.error
            when {
                state.isLoading -> item(key = "loading") { LoadingState() }
                error != null -> item(key = "error") { ErrorState(error, viewModel::load) }
                state.folders.isEmpty() -> item(key = "empty") {
                    NoXFound(
                        headlineText = R.string.empty_picker,
                        bodyText = R.string.empty_picker_description,
                        icon = R.drawable.folder_filled
                    )
                }

                else -> itemsIndexed(state.folders, key = { _, folder -> folder.id }) { index, folder ->
                    CuteListItem(
                        modifier = Modifier
                            .animateItem()
                            .padding(horizontal = 10.dp),
                        onClick = { viewModel.open(folder) },
                        shape = CuteListItemDefaults.getItemShape(index, state.folders.size),
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                        leadingContent = {
                            ItemThumbnail(
                                item = folder,
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    ) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerHeader(state: FolderPickerState) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
        Text(
            text = state.path.lastOrNull()?.name ?: stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmallEmphasized,
            maxLines = 1,
            modifier = Modifier.basicMarquee()
        )
        Text(
            text = stringResource(R.string.choose_folder),
            style = MaterialTheme.typography.bodyLargeEmphasized,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}
