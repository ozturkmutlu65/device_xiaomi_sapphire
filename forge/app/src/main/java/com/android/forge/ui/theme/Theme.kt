/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.android.forge.data.Settings

// Fallback palette without dynamic color: orange on near black
private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB68A),
    onPrimary = Color(0xFF522300),
    primaryContainer = Color(0xFF743500),
    onPrimaryContainer = Color(0xFFFFDBC8),
    secondary = Color(0xFFE5BFAB),
    onSecondary = Color(0xFF432B1D),
    secondaryContainer = Color(0xFF5C4131),
    onSecondaryContainer = Color(0xFFFFDBC8),
    tertiary = Color(0xFFF2C94C),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E1E9),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF2A2730),
    onSurfaceVariant = Color(0xFFCAC4CF),
    surfaceContainerLowest = Color(0xFF0C0C0C),
    surfaceContainerLow = Color(0xFF181818),
    surfaceContainer = Color(0xFF1E1E1E),
    surfaceContainerHigh = Color(0xFF282828),
    surfaceContainerHighest = Color(0xFF333333),
    outline = Color(0xFF948F99),
    outlineVariant = Color(0xFF49454E),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF99461A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBC8),
    onPrimaryContainer = Color(0xFF331200),
    secondary = Color(0xFF765848),
    secondaryContainer = Color(0xFFFFDBC8),
    background = Color(0xFFFFF8F6),
    surface = Color(0xFFFFF8F6),
)

private val ForgeTypography = Typography().let { base ->
    base.copy(
        displayMedium = base.displayMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

/**
 * Whether the app should be dark with these settings.
 */
@Composable
fun Settings.isDark(): Boolean = when (themeMode) {
    Settings.ThemeMode.SYSTEM -> isSystemInDarkTheme()
    Settings.ThemeMode.DARK -> true
    Settings.ThemeMode.LIGHT -> false
}

@Composable
fun ForgeTheme(
    settings: Settings,
    content: @Composable () -> Unit,
) {
    val dark = settings.isDark()
    val context = LocalContext.current

    val base: ColorScheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> when (dark) {
            true -> dynamicDarkColorScheme(context)
            false -> dynamicLightColorScheme(context)
        }

        dark -> DarkColors
        else -> LightColors
    }

    val colorScheme = when (dark && settings.pureBlack) {
        true -> base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
        )

        false -> base
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ForgeTypography,
        content = content,
    )
}
