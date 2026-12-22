package com.emtiaj.dndscheduler.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.ThemeMode

// ---- Brand: taken from the app icon (navy #0B1C4B, cobalt #0047AB, azure #4FACFE, cyan #00F2FE) ----
object Brand {
    val Navy = Color(0xFF0B1C4B)
    val Cobalt = Color(0xFF0047AB)
    val Azure = Color(0xFF2F6BFF)
    val Sky = Color(0xFF4FACFE)
    val Cyan = Color(0xFF22C5F0)
    val gradient = Brush.linearGradient(listOf(Cobalt, Azure, Cyan))
    val heroGradientDark = Brush.linearGradient(listOf(Color(0xFF0B1C4B), Color(0xFF0E2D7A), Color(0xFF0047AB)))
}

/** Extra colours Material doesn't name, used for the Apple-style grouped look. */
@Immutable
data class ExtendedColors(
    val groupedBackground: Color,
    val card: Color,
    val cardPressed: Color,
    val separator: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    /** Solid button/tile fill that always carries white text. */
    val accentFill: Color,
    val heroOn: Brush,
    val heroOff: Brush,
    val isDark: Boolean,
)

private val LightExt = ExtendedColors(
    groupedBackground = Color(0xFFF2F4F8),
    card = Color(0xFFFFFFFF),
    cardPressed = Color(0xFFE9EDF5),
    separator = Color(0xFFE3E7EF),
    textSecondary = Color(0xFF5B6478),
    textTertiary = Color(0xFF646D82),
    success = Color(0xFF15803D),
    warning = Color(0xFFB45309),
    danger = Color(0xFFBE123C),
    accentFill = Color(0xFF1D5BD6),
    heroOn = Brush.linearGradient(listOf(Color(0xFF0B1C4B), Color(0xFF123A9C), Color(0xFF1D5BD6))),
    heroOff = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF7F9FD))),
    isDark = false,
)

private val DarkExt = ExtendedColors(
    groupedBackground = Color(0xFF060B1A),
    card = Color(0xFF101830),
    cardPressed = Color(0xFF18223F),
    separator = Color(0xFF1E2944),
    textSecondary = Color(0xFF96A0B8),
    textTertiary = Color(0xFF8590AA),
    success = Color(0xFF4ADE80),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFB7185),
    accentFill = Color(0xFF2A62F0),
    heroOn = Brush.linearGradient(listOf(Color(0xFF0B1C4B), Color(0xFF0E2D7A), Color(0xFF1A4FC4))),
    heroOff = Brush.linearGradient(listOf(Color(0xFF101830), Color(0xFF131D38))),
    isDark = true,
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1D5BD6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF0B1C4B),
    secondary = Color(0xFF0047AB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EBFA),
    onSecondaryContainer = Color(0xFF0B1C4B),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5F4FB),
    onTertiaryContainer = Color(0xFF053B4A),
    background = Color(0xFFF2F4F8),
    onBackground = Color(0xFF0E1526),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E1526),
    surfaceVariant = Color(0xFFEEF1F7),
    onSurfaceVariant = Color(0xFF5B6478),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FC),
    surfaceContainer = Color(0xFFF2F4F8),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE9EDF5),
    outline = Color(0xFFC9D0DD),
    outlineVariant = Color(0xFFE3E7EF),
    error = Color(0xFFBE123C),
    inverseSurface = Color(0xFF0E1526),
    inverseOnSurface = Color(0xFFEEF2FA),
    inversePrimary = Color(0xFF8DB6FF),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8DB6FF),
    onPrimary = Color(0xFF06194A),
    primaryContainer = Color(0xFF173E9E),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF6FA0FF),
    onSecondary = Color(0xFF06194A),
    secondaryContainer = Color(0xFF16254A),
    onSecondaryContainer = Color(0xFFDCE6FF),
    tertiary = Color(0xFF5FDDF5),
    onTertiary = Color(0xFF003543),
    tertiaryContainer = Color(0xFF0B3A4A),
    onTertiaryContainer = Color(0xFFD5F4FB),
    background = Color(0xFF060B1A),
    onBackground = Color(0xFFEEF2FA),
    surface = Color(0xFF101830),
    onSurface = Color(0xFFEEF2FA),
    surfaceVariant = Color(0xFF18223F),
    onSurfaceVariant = Color(0xFF96A0B8),
    surfaceContainerLowest = Color(0xFF060B1A),
    surfaceContainerLow = Color(0xFF0B1226),
    surfaceContainer = Color(0xFF101830),
    surfaceContainerHigh = Color(0xFF151F3A),
    surfaceContainerHighest = Color(0xFF1C2747),
    outline = Color(0xFF34405F),
    outlineVariant = Color(0xFF1E2944),
    error = Color(0xFFFB7185),
    inverseSurface = Color(0xFFEEF2FA),
    inverseOnSurface = Color(0xFF0E1526),
    inversePrimary = Color(0xFF1D5BD6),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/**
 * Inter for English, Kalpurush for Bangla, chosen letter by letter: a line that mixes
 * "DND" and Bangla words draws each in its own font. Kalpurush ships inside the app
 * (SIL Open Font License), so every phone shows the same Bangla letters and line breaks
 * whatever its own system font is. Needs Android 10's custom fallback; older phones keep
 * Inter with the phone's own Bangla font.
 */
fun appFontFamily(context: android.content.Context): FontFamily {
    if (Build.VERSION.SDK_INT < 29) return Inter
    return try {
        val res = context.resources
        fun font(id: Int, weight: Int) = android.graphics.fonts.Font.Builder(res, id).setWeight(weight).build()
        val latin = android.graphics.fonts.FontFamily.Builder(font(R.font.inter_regular, 400))
            .addFont(font(R.font.inter_medium, 500))
            .addFont(font(R.font.inter_semibold, 600))
            .addFont(font(R.font.inter_bold, 700))
            .build()
        val bangla = android.graphics.fonts.FontFamily.Builder(font(R.font.kalpurush, 400)).build()
        val typeface = android.graphics.Typeface.CustomFallbackBuilder(latin)
            .addCustomFallback(bangla)
            .setSystemFallback("sans-serif")
            .build()
        FontFamily(androidx.compose.ui.text.font.Typeface(typeface))
    } catch (e: Exception) {
        Inter
    }
}

/**
 * Inter's tight tracking suits Latin text, but Bangla falls back to the phone's own
 * Bangla font, and on many phones (Xiaomi, Oppo, Vivo) negative letter spacing makes
 * Android measure a Bangla word narrower than it draws, so words break in the middle
 * ("নামা / জ"). Bangla gets normal spacing, taller lines for its vowel signs, and no
 * hyphenation, and lines only ever break between words.
 */
private fun appTypography(bangla: Boolean, family: FontFamily = Inter): Typography {
    val base = Typography()
    fun TextStyle.inter(size: Int, weight: FontWeight, line: Int, track: Double = 0.0) =
        copy(
            fontFamily = family, fontSize = size.sp, fontWeight = weight,
            lineHeight = (if (bangla) (line * 1.22f).toInt() + 1 else line).sp,
            letterSpacing = (if (bangla) 0.0 else track).sp,
            hyphens = androidx.compose.ui.text.style.Hyphens.None,
            lineBreak = androidx.compose.ui.text.style.LineBreak.Simple,
        )
    return Typography(
        displayLarge = base.displayLarge.inter(48, FontWeight.Bold, 54, -1.2),
        displayMedium = base.displayMedium.inter(40, FontWeight.Bold, 46, -1.0),
        displaySmall = base.displaySmall.inter(34, FontWeight.Bold, 40, -0.7),   // iOS large title
        headlineLarge = base.headlineLarge.inter(30, FontWeight.Bold, 36, -0.6),
        headlineMedium = base.headlineMedium.inter(26, FontWeight.Bold, 32, -0.5),
        headlineSmall = base.headlineSmall.inter(22, FontWeight.SemiBold, 28, -0.3),
        titleLarge = base.titleLarge.inter(20, FontWeight.SemiBold, 26, -0.3),
        titleMedium = base.titleMedium.inter(17, FontWeight.SemiBold, 22, -0.2),
        titleSmall = base.titleSmall.inter(15, FontWeight.SemiBold, 20, -0.1),
        bodyLarge = base.bodyLarge.inter(17, FontWeight.Normal, 24, -0.2),
        bodyMedium = base.bodyMedium.inter(15, FontWeight.Normal, 21, -0.1),
        bodySmall = base.bodySmall.inter(13, FontWeight.Normal, 18),
        labelLarge = base.labelLarge.inter(15, FontWeight.SemiBold, 20, -0.1),
        labelMedium = base.labelMedium.inter(13, FontWeight.Medium, 18),
        labelSmall = base.labelSmall.inter(11, FontWeight.Medium, 14, 0.2),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExt }

object AppTheme {
    val ext: ExtendedColors @Composable get() = LocalExtendedColors.current
}

@Composable
fun DNDSchedulerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val ctx = LocalContext.current
    val scheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> {
            val d = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            // keep the grouped look: background stays neutral
            d.copy(background = if (dark) DarkScheme.background else LightScheme.background)
        }
        dark -> DarkScheme
        else -> LightScheme
    }
    CompositionLocalProvider(LocalExtendedColors provides if (dark) DarkExt else LightExt) {
        val bangla = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "bn"
        val family = androidx.compose.runtime.remember { appFontFamily(ctx) }
        val typography = androidx.compose.runtime.remember(bangla, family) { appTypography(bangla, family) }
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = AppShapes) {
            // Screens outside a Scaffold/Surface would otherwise default text to black,
            // which disappears in dark mode.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
