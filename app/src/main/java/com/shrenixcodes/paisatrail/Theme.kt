package com.shrenixcodes.paisatrail

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val light = lightColorScheme(
    primary = Color(0xFF146C4E), onPrimary = Color.White,
    primaryContainer = Color(0xFFBDEFD6), onPrimaryContainer = Color(0xFF002115),
    secondaryContainer = Color(0xFFD3E8DB), onSecondaryContainer = Color(0xFF0E1F17),
    background = Color(0xFFF6FAF7), surface = Color(0xFFF6FAF7),
)

private val dark = darkColorScheme(
    primary = Color(0xFF8AD6B2), onPrimary = Color(0xFF003826),
    primaryContainer = Color(0xFF005139), onPrimaryContainer = Color(0xFFBDEFD6),
    secondaryContainer = Color(0xFF354B41), onSecondaryContainer = Color(0xFFD3E8DB),
    background = Color(0xFF0F1512), surface = Color(0xFF0F1512),
)

@Composable
fun PaisaTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, content = content)
