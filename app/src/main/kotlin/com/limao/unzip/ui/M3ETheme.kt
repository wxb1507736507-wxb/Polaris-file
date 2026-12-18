@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.limao.unzip.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.limao.unzip.UiTheme

private val PolarisLightColors = expressiveLightColorScheme().copy(
    primary = Color(0xFF1B5DA8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E3FF),
    onPrimaryContainer = Color(0xFF001C3B),
    secondary = Color(0xFF4F5E78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E3FF),
    onSecondaryContainer = Color(0xFF0B1C32),
    tertiary = Color(0xFF8C4663),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E5),
    onTertiaryContainer = Color(0xFF390720),
    background = Color(0xFFF6F8FC),
    onBackground = Color(0xFF181C22),
    surface = Color(0xFFF6F8FC),
    onSurface = Color(0xFF181C22),
    surfaceVariant = Color(0xFFE0E5F0),
    onSurfaceVariant = Color(0xFF434752),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3FA),
    surfaceContainer = Color(0xFFEAEEF6),
    surfaceContainerHigh = Color(0xFFE4E9F2),
    surfaceContainerHighest = Color(0xFFDDE2EC),
    outline = Color(0xFF737783),
    outlineVariant = Color(0xFFC3C7D4),
)

private val PolarisDarkColors = darkColorScheme(
    primary = Color(0xFFA7C8FF),
    onPrimary = Color(0xFF003061),
    primaryContainer = Color(0xFF004689),
    onPrimaryContainer = Color(0xFFD5E3FF),
    secondary = Color(0xFFB8C7E5),
    onSecondary = Color(0xFF213148),
    secondaryContainer = Color(0xFF384760),
    onSecondaryContainer = Color(0xFFD6E3FF),
    tertiary = Color(0xFFFFB0CD),
    onTertiary = Color(0xFF551B35),
    tertiaryContainer = Color(0xFF70314B),
    onTertiaryContainer = Color(0xFFFFD9E5),
    background = Color(0xFF101319),
    onBackground = Color(0xFFE2E6EE),
    surface = Color(0xFF101319),
    onSurface = Color(0xFFE2E6EE),
    surfaceVariant = Color(0xFF434752),
    onSurfaceVariant = Color(0xFFC3C7D4),
    surfaceContainerLowest = Color(0xFF0B0E14),
    surfaceContainerLow = Color(0xFF181C23),
    surfaceContainer = Color(0xFF1C2028),
    surfaceContainerHigh = Color(0xFF262B34),
    surfaceContainerHighest = Color(0xFF313640),
    outline = Color(0xFF8D919E),
    outlineVariant = Color(0xFF434752),
)

@Composable
fun PolarisM3ETheme(
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = UiTheme.forcedDark ?: systemDark
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> PolarisDarkColors
        else -> PolarisLightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
