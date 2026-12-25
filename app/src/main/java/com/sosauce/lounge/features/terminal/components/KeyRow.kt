@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.features.terminal.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ui.components.connectedShape
import com.sosauce.lounge.features.terminal.TerminalKeyboard
import org.connectbot.terminal.VTermKey

@Composable
fun KeyRow(keyboard: TerminalKeyboard, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Key(onClick = { keyboard.press(VTermKey.ESCAPE) }, isFirst = true) { Text(stringResource(R.string.key_escape)) }
        Key(onClick = { keyboard.press(VTermKey.TAB) }) { Text(stringResource(R.string.key_tab)) }
        Key(onClick = { keyboard.isCtrlActive = !keyboard.isCtrlActive }, isSelected = keyboard.isCtrlActive) {
            Text(stringResource(R.string.key_ctrl))
        }
        Key(onClick = { keyboard.press(VTermKey.LEFT) }) {
            Icon(painterResource(R.drawable.left), stringResource(R.string.key_left))
        }
        Key(onClick = { keyboard.press(VTermKey.DOWN) }) {
            Icon(painterResource(R.drawable.down), stringResource(R.string.key_down))
        }
        Key(onClick = { keyboard.press(VTermKey.UP) }) {
            Icon(painterResource(R.drawable.up), stringResource(R.string.key_up))
        }
        Key(onClick = { keyboard.press(VTermKey.RIGHT) }, isLast = true) {
            Icon(painterResource(R.drawable.right), stringResource(R.string.key_right))
        }
    }
}

@Composable
private fun RowScope.Key(
    onClick: () -> Unit,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isSelected: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Button(
        onClick = onClick,
        shape = connectedShape(isFirst, isLast),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColorFor(containerColor)
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .semantics { selected = isSelected },
        content = content
    )
}
