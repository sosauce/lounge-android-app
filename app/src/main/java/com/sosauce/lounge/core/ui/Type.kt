@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.core.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.sosauce.lounge.R

private val googleSansFlex = FontFamily(
    roundedFont(FontWeight.Normal),
    roundedFont(FontWeight.Medium),
    roundedFont(FontWeight.Bold)
)

private fun roundedFont(weight: FontWeight) = Font(
    resId = R.font.google_sans_flex,
    weight = weight,
    variationSettings = FontVariation.Settings(
        weight,
        FontStyle.Normal,
        FontVariation.Setting("ROND", 100f)
    )
)

val LoungeTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = googleSansFlex),
        displayMedium = displayMedium.copy(fontFamily = googleSansFlex),
        displaySmall = displaySmall.copy(fontFamily = googleSansFlex),
        headlineLarge = headlineLarge.copy(fontFamily = googleSansFlex),
        headlineMedium = headlineMedium.copy(fontFamily = googleSansFlex),
        headlineSmall = headlineSmall.copy(fontFamily = googleSansFlex),
        titleLarge = titleLarge.copy(fontFamily = googleSansFlex),
        titleMedium = titleMedium.copy(fontFamily = googleSansFlex),
        titleSmall = titleSmall.copy(fontFamily = googleSansFlex),
        bodyLarge = bodyLarge.copy(fontFamily = googleSansFlex),
        bodyMedium = bodyMedium.copy(fontFamily = googleSansFlex),
        bodySmall = bodySmall.copy(fontFamily = googleSansFlex),
        labelLarge = labelLarge.copy(fontFamily = googleSansFlex),
        labelMedium = labelMedium.copy(fontFamily = googleSansFlex),
        labelSmall = labelSmall.copy(fontFamily = googleSansFlex),
        displayLargeEmphasized = displayLargeEmphasized.copy(fontFamily = googleSansFlex, fontWeight = FontWeight.Bold),
        displayMediumEmphasized = displayMediumEmphasized.copy(fontFamily = googleSansFlex, fontWeight = FontWeight.Bold),
        displaySmallEmphasized = displaySmallEmphasized.copy(fontFamily = googleSansFlex, fontWeight = FontWeight.Bold),
        headlineLargeEmphasized = headlineLargeEmphasized.copy(fontFamily = googleSansFlex, fontWeight = FontWeight.Bold),
        headlineMediumEmphasized = headlineMediumEmphasized.copy(fontFamily = googleSansFlex, fontWeight = FontWeight.Bold),
        headlineSmallEmphasized = headlineSmallEmphasized.copy(fontFamily = googleSansFlex, fontWeight = FontWeight.Bold),
        titleLargeEmphasized = titleLargeEmphasized.copy(fontFamily = googleSansFlex),
        titleMediumEmphasized = titleMediumEmphasized.copy(fontFamily = googleSansFlex),
        titleSmallEmphasized = titleSmallEmphasized.copy(fontFamily = googleSansFlex),
        bodyLargeEmphasized = bodyLargeEmphasized.copy(fontFamily = googleSansFlex),
        bodyMediumEmphasized = bodyMediumEmphasized.copy(fontFamily = googleSansFlex),
        bodySmallEmphasized = bodySmallEmphasized.copy(fontFamily = googleSansFlex),
        labelLargeEmphasized = labelLargeEmphasized.copy(fontFamily = googleSansFlex),
        labelMediumEmphasized = labelMediumEmphasized.copy(fontFamily = googleSansFlex),
        labelSmallEmphasized = labelSmallEmphasized.copy(fontFamily = googleSansFlex)
    )
}
