@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.browse.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.datastore.Sorting
import com.sosauce.lounge.core.ui.components.CuteNavigationButtonSurface
import com.sosauce.lounge.core.ui.components.CuteTextField

@Composable
fun BrowseToolbar(
    isGrid: Boolean,
    sorting: Sorting,
    activeTransfers: Int,
    onNavigateUp: (() -> Unit)?,
    onSort: (Sorting) -> Unit,
    onToggleLayout: () -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    var isSortMenuOpen by remember { mutableStateOf(false) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 15.dp)
    ) {
        onNavigateUp?.let { CuteNavigationButtonSurface(onNavigateUp = it) }
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            ToolbarButton(R.drawable.search, stringResource(R.string.search)) { onNavigate(Screen.Search) }
            ToolbarButton(R.drawable.sort, stringResource(R.string.sort)) { isSortMenuOpen = true }
            SortMenu(
                isExpanded = isSortMenuOpen,
                sorting = sorting,
                onSort = onSort,
                onDismiss = { isSortMenuOpen = false }
            )
            ToolbarButton(
                icon = if (isGrid) R.drawable.list_view else R.drawable.grid_view,
                description = stringResource(if (isGrid) R.string.show_list else R.string.show_grid),
                onClick = onToggleLayout
            )
            BadgedBox(badge = { if (activeTransfers > 0) Badge { Text("$activeTransfers") } }) {
                ToolbarButton(R.drawable.transfers, stringResource(R.string.transfers)) {
                    onNavigate(Screen.Transfers)
                }
            }
            ToolbarButton(R.drawable.settings, stringResource(R.string.settings)) {
                onNavigate(Screen.Settings)
            }
        }
    }
}

@Composable
private fun ToolbarButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(icon), description)
    }
}

@Composable
fun SearchBar(query: TextFieldState, onNavigateUp: () -> Unit, modifier: Modifier = Modifier) {
    val focusRequester = remember { FocusRequester() }
    var hasRequestedFocus by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hasRequestedFocus) focusRequester.requestFocus()
        hasRequestedFocus = true
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 15.dp, vertical = 4.dp)
    ) {
        CuteNavigationButtonSurface(onNavigateUp = onNavigateUp)
        CuteTextField(
            state = query,
            placeholder = stringResource(R.string.search_hint),
            leadingIcon = { Icon(painterResource(R.drawable.search), null) },
            trailingIcon = {
                if (query.text.isNotEmpty()) {
                    IconButton(onClick = query::clearText, shapes = IconButtonDefaults.shapes()) {
                        Icon(painterResource(R.drawable.cancel_filled), stringResource(R.string.clear))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
        )
    }
}
