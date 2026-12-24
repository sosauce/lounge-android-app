@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.browse.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R
import com.sosauce.lounge.core.datastore.Sorting
import com.sosauce.lounge.core.network.SortField
import com.sosauce.nekobites.components.Spacer

private val SortField.label: Int
    @StringRes get() = when (this) {
        SortField.Name -> R.string.sort_name
        SortField.UpdatedAt -> R.string.sort_updated
        SortField.Size -> R.string.sort_size
    }

@Composable
fun SortMenu(
    isExpanded: Boolean,
    sorting: Sorting,
    onSort: (Sorting) -> Unit,
    onDismiss: () -> Unit
) {
    DropdownMenuPopup(expanded = isExpanded, onDismissRequest = onDismiss) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 2)) {
            SortField.entries.forEachIndexed { index, field ->
                SelectableDropdownMenuItem(
                    selected = field == sorting.field,
                    onClick = { onSort(sorting.copy(field = field)) },
                    shapes = MenuDefaults.itemShape(index, SortField.entries.size),
                    text = { Text(stringResource(field.label)) },
                    selectedLeadingIcon = { Icon(painterResource(R.drawable.check), null) }
                )
            }
        }
        Spacer(MenuDefaults.GroupSpacing)
        DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 2)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                ToggleButton(
                    checked = !sorting.isDescending,
                    onCheckedChange = { onSort(sorting.copy(isDescending = false)) },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Icon(painterResource(R.drawable.up), stringResource(R.string.ascending)) }
                ToggleButton(
                    checked = sorting.isDescending,
                    onCheckedChange = { onSort(sorting.copy(isDescending = true)) },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Icon(painterResource(R.drawable.down), stringResource(R.string.descending)) }
            }
        }
    }
}
