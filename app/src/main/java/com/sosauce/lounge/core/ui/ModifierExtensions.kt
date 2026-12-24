package com.sosauce.lounge.core.ui

import androidx.annotation.FloatRange
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

fun Modifier.selfAlignHorizontally(
    align: Alignment.Horizontal = Alignment.CenterHorizontally,
    @FloatRange fraction: Float = 1f
): Modifier = fillMaxWidth(fraction).wrapContentWidth(align)
