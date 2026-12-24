@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)
package com.sosauce.lounge.core.ui.components

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sosauce.nekobites.animations.AnimatedFab
import com.sosauce.lounge.R
import com.sosauce.lounge.core.ui.selfAlignHorizontally

@Composable
fun CuteNavigationButton(
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit
) {
    CuteNavigationButtonSurface(
        modifier = modifier
            .selfAlignHorizontally(Alignment.Start)
            .navigationBarsPadding()
            .padding(start = 15.dp),
        onNavigateUp = onNavigateUp
    )
}

@Composable
fun CuteNavigationButtonSurface(
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit
) {
    val description = stringResource(R.string.back)
    AnimatedFab(
        modifier = modifier.semantics { contentDescription = description },
        onClick = onNavigateUp,
        icon = R.drawable.back,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    )
}
