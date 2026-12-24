@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.core.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R
import com.sosauce.nekobites.components.Spacer
import com.sosauce.nekobites.helpers.rememberInteractionSource

class ConnectedAction(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun SelectionBar(
    selectedCount: Int,
    isEverythingSelected: Boolean,
    onClear: () -> Unit,
    onToggleAll: () -> Unit,
    actions: List<ConnectedAction>,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TonalButton(
                icon = R.drawable.close,
                iconDescription = stringResource(R.string.clear_selection),
                text = "$selectedCount",
                onClick = onClear
            )
            AnimatedContent(isEverythingSelected) { everythingSelected ->
                TonalButton(
                    icon = if (everythingSelected) R.drawable.deselect else R.drawable.select_all,
                    iconDescription = null,
                    text = stringResource(if (everythingSelected) R.string.unselect_all else R.string.select_all),
                    onClick = onToggleAll
                )
            }
        }
        ConnectedActions(actions)
    }
}

@Composable
fun TonalButton(
    @DrawableRes icon: Int,
    iconDescription: String?,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        colors = tonalButtonColors(),
        modifier = modifier
    ) {
        Icon(painterResource(icon), iconDescription)
        Spacer(8.dp)
        Text(text, style = MaterialTheme.typography.labelLargeEmphasized)
    }
}

@Composable
private fun ConnectedActions(actions: List<ConnectedAction>) {
    ButtonGroup(
        overflowIndicator = {},
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        actions.forEachIndexed { index, action ->
            customItem(
                buttonGroupContent = {
                    key(action.label) {
                        val interactionSource = rememberInteractionSource()
                        Button(
                            onClick = action.onClick,
                            interactionSource = interactionSource,
                            shape = connectedShape(index == 0, index == actions.lastIndex),
                            colors = tonalButtonColors(),
                            modifier = Modifier
                                .animateWidth(interactionSource)
                                .weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(action.icon),
                                contentDescription = stringResource(action.label),
                                tint = if (action.isDestructive) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    contentColorFor(MaterialTheme.colorScheme.surfaceContainerHigh)
                                }
                            )
                        }
                    }
                },
                menuContent = {}
            )
        }
    }
}

@Composable
private fun tonalButtonColors() = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = contentColorFor(MaterialTheme.colorScheme.surfaceContainerHigh)
)

private fun connectedShape(isFirst: Boolean, isLast: Boolean): RoundedCornerShape {
    val start = if (isFirst) 50.dp else 4.dp
    val end = if (isLast) 50.dp else 4.dp
    return RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}
