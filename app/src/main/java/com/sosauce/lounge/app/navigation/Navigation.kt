package com.sosauce.lounge.app.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.sosauce.lounge.features.browse.BrowseScreen
import com.sosauce.lounge.features.browse.BrowseViewModel
import com.sosauce.lounge.features.mac.MacBrowseScreen
import com.sosauce.lounge.features.mac.MacBrowseViewModel
import com.sosauce.lounge.features.mac.MacSettingsScreen
import com.sosauce.lounge.features.picker.FolderPickerScreen
import com.sosauce.lounge.features.picker.FolderPickerViewModel
import com.sosauce.lounge.features.preview.PreviewScreen
import com.sosauce.lounge.features.preview.PreviewViewModel
import com.sosauce.lounge.features.settings.SettingsScreen
import com.sosauce.lounge.features.terminal.TerminalScreen
import com.sosauce.lounge.features.transfers.TransfersScreen
import com.sosauce.lounge.features.trash.TrashScreen
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun Navigation(startScreen: Screen, onShared: () -> Unit) {
    val backStack = rememberNavBackStack(startScreen)
    val navigate = { screen: Screen -> if (backStack.lastOrNull() != screen) backStack.add(screen) }
    val navigateUp = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    NavDisplay(
        backStack = backStack,
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        transitionSpec = { forwardTransition() },
        popTransitionSpec = { backTransition() },
        predictivePopTransitionSpec = { backTransition() },
        entryProvider = entryProvider {
            entry<Screen.Folder> { screen ->
                BrowseScreen(
                    viewModel = koinViewModel<BrowseViewModel> { parametersOf(screen) },
                    onNavigate = { navigate(it) },
                    onNavigateUp = { navigateUp() }
                )
            }
            entry<Screen.Search> { screen ->
                BrowseScreen(
                    viewModel = koinViewModel<BrowseViewModel> { parametersOf(screen) },
                    onNavigate = { navigate(it) },
                    onNavigateUp = { navigateUp() }
                )
            }
            entry<Screen.FolderPicker> { screen ->
                val viewModel = koinViewModel<FolderPickerViewModel> { parametersOf(screen) }
                FolderPickerScreen(
                    viewModel = viewModel,
                    onDone = { if (viewModel.isUpload) onShared() else navigateUp() },
                    onNavigateUp = { if (viewModel.isUpload) onShared() else navigateUp() }
                )
            }
            entry<Screen.Preview> { screen ->
                PreviewScreen(
                    viewModel = koinViewModel<PreviewViewModel> { parametersOf(screen) },
                    onNavigateUp = { navigateUp() }
                )
            }
            entry<Screen.MacFolder> { screen ->
                MacBrowseScreen(
                    viewModel = koinViewModel<MacBrowseViewModel> { parametersOf(screen) },
                    onNavigate = { navigate(it) },
                    onNavigateUp = { navigateUp() }
                )
            }
            entry<Screen.MacSettings> {
                MacSettingsScreen(viewModel = koinViewModel(), onNavigateUp = { navigateUp() })
            }
            entry<Screen.MacTerminal> {
                TerminalScreen(
                    viewModel = koinViewModel(),
                    onSetUpMac = { navigate(Screen.MacSettings) },
                    onNavigateUp = { navigateUp() }
                )
            }
            entry<Screen.Trash> {
                TrashScreen(viewModel = koinViewModel(), onNavigateUp = { navigateUp() })
            }
            entry<Screen.Transfers> {
                TransfersScreen(viewModel = koinViewModel(), onNavigateUp = { navigateUp() })
            }
            entry<Screen.Settings> {
                SettingsScreen(
                    viewModel = koinViewModel(),
                    onNavigate = { navigate(it) },
                    onNavigateUp = { navigateUp() }
                )
            }
        }
    )
}

private fun forwardTransition(): ContentTransform =
    slideInHorizontally { it } + fadeIn() togetherWith slideOutHorizontally { -it / 4 } + fadeOut()

private fun backTransition(): ContentTransform =
    slideInHorizontally { -it / 4 } + fadeIn() togetherWith slideOutHorizontally { it } + fadeOut()
