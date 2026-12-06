package com.shrenixcodes.paisatrail

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** The "Bold" design tokens from the Figma file; dark first, light to match. */
@Immutable
data class Palette(
    val bg: Color, val surface1: Color, val surface2: Color, val surface3: Color, val hairline: Color,
    val text1: Color, val text2: Color, val text3: Color,
    val accent: Color, val onAccent: Color, val accentText: Color,
    val chartHi: Color, val chartLo: Color,
    val positive: Color, val negative: Color, val warning: Color,
    val food: Color, val travel: Color, val bills: Color, val shopping: Color, val other: Color,
    val dark: Boolean,
)

private val darkPalette = Palette(
    bg = Color(0xFF0A0C0B), surface1 = Color(0xFF131614), surface2 = Color(0xFF1A1E1C), surface3 = Color(0xFF242927),
    hairline = Color(0xFF2B312E),
    text1 = Color(0xFFF3F6F4), text2 = Color(0xFF9BA5A0), text3 = Color(0xFF5E6863),
    accent = Color(0xFFD4FF3A), onAccent = Color(0xFF0A0C0B), accentText = Color(0xFFD4FF3A),
    chartHi = Color(0xFFD4FF3A), chartLo = Color(0xFF2B312E),
    positive = Color(0xFF5BE49B), negative = Color(0xFFFF6B57), warning = Color(0xFFFFB547),
    food = Color(0xFFFFB547), travel = Color(0xFF5AC8FA), bills = Color(0xFFB49CFF), shopping = Color(0xFFFF7AB6), other = Color(0xFF9BA5A0),
    dark = true,
)

private val lightPalette = Palette(
    bg = Color(0xFFF3F4EF), surface1 = Color(0xFFFFFFFF), surface2 = Color(0xFFECEEE8), surface3 = Color(0xFFDFE2DA),
    hairline = Color(0xFFDADDD5),
    text1 = Color(0xFF0B0E0C), text2 = Color(0xFF5B645F), text3 = Color(0xFF9AA29D),
    accent = Color(0xFFC8F031), onAccent = Color(0xFF0A0C0B), accentText = Color(0xFF4D7C0F),
    chartHi = Color(0xFF0B0E0C), chartLo = Color(0xFFDADDD5),
    positive = Color(0xFF15803D), negative = Color(0xFFDC2626), warning = Color(0xFFB45309),
    food = Color(0xFFD97706), travel = Color(0xFF0284C7), bills = Color(0xFF7C3AED), shopping = Color(0xFFDB2777), other = Color(0xFF6B7280),
    dark = false,
)

val LocalPalette = staticCompositionLocalOf { darkPalette }

/** Shorthand for the current palette inside composables. */
val palette: Palette @Composable get() = LocalPalette.current

val Manrope = FontFamily(
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
    // Regular text falls back to Medium: the design never uses 400.
    Font(R.font.manrope_medium, FontWeight.Normal),
)

/** Tabular figures so amounts don't jiggle as they change. */
private fun style(weight: FontWeight, size: Int, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Manrope, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = tracking.em, fontFeatureSettings = "tnum",
)

object Type {
    val hero = style(FontWeight.ExtraBold, 52, 56, -0.04)
    val heroUnit = style(FontWeight.Bold, 28, 34, -0.02)
    val keypad = style(FontWeight.Medium, 28, 34)
    val title = style(FontWeight.Bold, 22, 28, -0.02)
    val amountLarge = style(FontWeight.Bold, 20, 26, -0.01)
    val amount = style(FontWeight.Bold, 16, 22, -0.01)
    val body = style(FontWeight.Medium, 15, 22)
    val bodyStrong = style(FontWeight.SemiBold, 15, 22)
    val caption = style(FontWeight.Medium, 13, 18)
    val overline = style(FontWeight.Bold, 11, 16, 0.10)
    val button = style(FontWeight.Bold, 16, 22)
    val chip = style(FontWeight.SemiBold, 14, 20)
}

private val typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Manrope), displayMedium = displayMedium.copy(fontFamily = Manrope),
        displaySmall = displaySmall.copy(fontFamily = Manrope),
        headlineLarge = headlineLarge.copy(fontFamily = Manrope), headlineMedium = headlineMedium.copy(fontFamily = Manrope),
        headlineSmall = Type.title, titleLarge = Type.title, titleMedium = Type.bodyStrong, titleSmall = Type.bodyStrong,
        bodyLarge = Type.body, bodyMedium = Type.body, bodySmall = Type.caption,
        labelLarge = Type.button.copy(fontSize = 15.sp), labelMedium = Type.caption, labelSmall = Type.overline,
    )
}

private fun Palette.scheme() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = accentText, onPrimary = if (dark) onAccent else Color.White,
    primaryContainer = accent, onPrimaryContainer = onAccent,
    secondary = text2, onSecondary = bg, secondaryContainer = surface3, onSecondaryContainer = text1,
    tertiary = accentText, surfaceTint = Color.Transparent,
    background = bg, onBackground = text1, surface = bg, onSurface = text1,
    surfaceVariant = surface2, onSurfaceVariant = text2, outline = text3, outlineVariant = hairline,
    surfaceContainerLowest = bg, surfaceContainerLow = surface1, surfaceContainer = surface1,
    surfaceContainerHigh = surface2, surfaceContainerHighest = surface3,
    inverseSurface = surface3, inverseOnSurface = text1, inversePrimary = accent,
    error = negative, onError = Color.White, errorContainer = negative.copy(alpha = 0.16f), onErrorContainer = negative,
    scrim = Color.Black,
)

/** Emil's ease-out: fast start, gentle landing. */
val easeOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** Sheets and drawers. */
val drawerEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/** True when the phone's "Remove animations" setting is on: keep fades, drop movement. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun PaisaTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val p = if (isSystemInDarkTheme()) darkPalette else lightPalette
    MaterialTheme(colorScheme = remember(p) { p.scheme() }, typography = typography) {
        CompositionLocalProvider(LocalPalette provides p, LocalReduceMotion provides reduceMotion, content = content)
    }
}
