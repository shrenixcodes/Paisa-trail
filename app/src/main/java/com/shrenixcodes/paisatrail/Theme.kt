package com.shrenixcodes.paisatrail

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

private val light = lightColorScheme(
    primary = Color(0xFF146C4E), onPrimary = Color.White,
    primaryContainer = Color(0xFFBDEFD6), onPrimaryContainer = Color(0xFF002115),
    secondaryContainer = Color(0xFFD3E8DB), onSecondaryContainer = Color(0xFF0E1F17),
    background = Color(0xFFF6FAF7), surface = Color(0xFFF6FAF7),
    // Every surface role set explicitly; unset ones fall back to Material's default purple.
    secondary = Color(0xFF4D6357), tertiary = Color(0xFF3D6373), surfaceTint = Color(0xFF146C4E),
    surfaceVariant = Color(0xFFDBE5DD), onSurfaceVariant = Color(0xFF404943),
    outline = Color(0xFF707973), outlineVariant = Color(0xFFBFC9C1),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF0F5F1),
    surfaceContainer = Color(0xFFEAF0EB), surfaceContainerHigh = Color(0xFFE4EAE5),
    surfaceContainerHighest = Color(0xFFDFE4E0),
)

private val dark = darkColorScheme(
    primary = Color(0xFF8AD6B2), onPrimary = Color(0xFF003826),
    primaryContainer = Color(0xFF005139), onPrimaryContainer = Color(0xFFBDEFD6),
    secondaryContainer = Color(0xFF354B41), onSecondaryContainer = Color(0xFFD3E8DB),
    background = Color(0xFF0F1512), surface = Color(0xFF0F1512),
    secondary = Color(0xFFB5CCBF), tertiary = Color(0xFFA5CCDF), surfaceTint = Color(0xFF8AD6B2),
    surfaceVariant = Color(0xFF404943), onSurfaceVariant = Color(0xFFBFC9C1),
    outline = Color(0xFF8A938C), outlineVariant = Color(0xFF404943),
    surfaceContainerLowest = Color(0xFF0A0F0C), surfaceContainerLow = Color(0xFF171D1A),
    surfaceContainer = Color(0xFF1B211E), surfaceContainerHigh = Color(0xFF252B28),
    surfaceContainerHighest = Color(0xFF303633),
)

/** True when the phone's "Remove animations" setting is on: keep fades, drop movement. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun PaisaTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light) {
        CompositionLocalProvider(LocalReduceMotion provides reduceMotion, content = content)
    }
}
