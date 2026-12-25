@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.mac

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R
import com.sosauce.nekobites.components.Spacer

@Composable
fun MacTabs(isTerminal: Boolean, onSwitch: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = 320.dp)
            .padding(bottom = 8.dp)
    ) {
        MacTab(R.drawable.folder_filled, stringResource(R.string.files), !isTerminal, onSwitch)
        MacTab(R.drawable.terminal, stringResource(R.string.terminal), isTerminal, onSwitch)
    }
}

@Composable
private fun RowScope.MacTab(@DrawableRes icon: Int, label: String, isSelected: Boolean, onSwitch: () -> Unit) {
    val corners by animateDpAsState(if (isSelected) 50.dp else 12.dp)
    val containerColor by animateColorAsState(
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    )
    val contentColor = contentColorFor(
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    )
    Button(
        onClick = { if (!isSelected) onSwitch() },
        shape = RoundedCornerShape(corners),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        modifier = Modifier
            .weight(1f)
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
    ) {
        Icon(painterResource(icon), null)
        Spacer(8.dp)
        Text(label, style = MaterialTheme.typography.labelLargeEmphasized)
    }
}
