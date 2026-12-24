@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.browse.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R

@Composable
fun AddMenu(
    isVisible: Boolean,
    onUpload: () -> Unit,
    onCreateFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(isExpanded) { isExpanded = false }

    FloatingActionButtonMenu(
        expanded = isExpanded && isVisible,
        button = {
            ToggleFloatingActionButton(
                checked = isExpanded,
                onCheckedChange = { isExpanded = it },
                modifier = Modifier.animateFloatingActionButton(
                    visible = isVisible,
                    alignment = Alignment.BottomEnd
                )
            ) {
                Icon(
                    painter = painterResource(R.drawable.add),
                    contentDescription = stringResource(if (isExpanded) R.string.close_menu else R.string.add),
                    modifier = Modifier
                        .animateIcon({ checkedProgress })
                        .graphicsLayer { rotationZ = checkedProgress * 135f }
                )
            }
        },
        modifier = modifier.offset(x = 16.dp, y = 16.dp)
    ) {
        FloatingActionButtonMenuItem(
            onClick = {
                isExpanded = false
                onUpload()
            },
            icon = { Icon(painterResource(R.drawable.upload), null) },
            text = { Text(stringResource(R.string.upload_files)) }
        )
        FloatingActionButtonMenuItem(
            onClick = {
                isExpanded = false
                onCreateFolder()
            },
            icon = { Icon(painterResource(R.drawable.create_new_folder_filled), null) },
            text = { Text(stringResource(R.string.new_folder)) }
        )
    }
}
