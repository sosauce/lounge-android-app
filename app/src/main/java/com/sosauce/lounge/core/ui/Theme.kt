@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.core.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LoungeColors = darkColorScheme(
    primary = Color(0xFFE08A3C),
    onPrimary = Color(0xFF2A1404),
    primaryContainer = Color(0xFF6B3A17),
    onPrimaryContainer = Color(0xFFFFDCC0),
    inversePrimary = Color(0xFF8F4E16),
    secondary = Color(0xFFB08568),
    onSecondary = Color(0xFF24140A),
    secondaryContainer = Color(0xFF4A3224),
    onSecondaryContainer = Color(0xFFF3DCCB),
    tertiary = Color(0xFFD9B36C),
    onTertiary = Color(0xFF2A1E05),
    tertiaryContainer = Color(0xFF4D3B14),
    onTertiaryContainer = Color(0xFFF8E3B5),
    background = Color(0xFF17100C),
    onBackground = Color(0xFFF5E9DC),
    surface = Color(0xFF211711),
    onSurface = Color(0xFFF5E9DC),
    surfaceVariant = Color(0xFF3B2B21),
    onSurfaceVariant = Color(0xFFC4AE9C),
    surfaceTint = Color(0xFFE08A3C),
    inverseSurface = Color(0xFFF5E9DC),
    inverseOnSurface = Color(0xFF2D2018),
    error = Color(0xFFF2857A),
    onError = Color(0xFF3B0A06),
    errorContainer = Color(0xFF5C1D17),
    onErrorContainer = Color(0xFFFFDAD5),
    outline = Color(0xFF4A362A),
    outlineVariant = Color(0xFF35261C),
    surfaceDim = Color(0xFF17100C),
    surfaceBright = Color(0xFF423025),
    surfaceContainerLowest = Color(0xFF120C08),
    surfaceContainerLow = Color(0xFF1C130E),
    surfaceContainer = Color(0xFF261A13),
    surfaceContainerHigh = Color(0xFF2D2018),
    surfaceContainerHighest = Color(0xFF3A2A20)
)

@Composable
fun LoungeTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = LoungeColors,
        motionScheme = MotionScheme.expressive(),
        typography = LoungeTypography,
        content = content
    )
}
