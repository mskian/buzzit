package com.santhoshveer.buzzit.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.santhoshveer.buzzit.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0B6E75),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6F0F2),
    onPrimaryContainer = Color(0xFF002427),
    secondary = Color(0xFF3F5E78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFEBF7),
    onSecondaryContainer = Color(0xFF0C2236),
    tertiary = Color(0xFF5A4EA3),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEBE6FF),
    onTertiaryContainer = Color(0xFF1A104C),
    background = Color(0xFFF6F8FC),
    onBackground = Color(0xFF141B24),
    surface = Color(0xFFF6F8FC),
    onSurface = Color(0xFF141B24),
    surfaceVariant = Color(0xFFDCE4EE),
    onSurfaceVariant = Color(0xFF424E5D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF3F8),
    surfaceContainer = Color(0xFFE6EDF4),
    surfaceContainerHigh = Color(0xFFDDE6EF),
    surfaceContainerHighest = Color(0xFFD3DFEA),
    outline = Color(0xFF6B7888),
    outlineVariant = Color(0xFFBDC8D6),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5EE0E5),
    onPrimary = Color(0xFF00363A),
    primaryContainer = Color(0xFF0A4F55),
    onPrimaryContainer = Color(0xFFC5F2F5),
    secondary = Color(0xFFA9CBE8),
    onSecondary = Color(0xFF10314A),
    secondaryContainer = Color(0xFF244662),
    onSecondaryContainer = Color(0xFFD6E6F7),
    tertiary = Color(0xFFC7BFFF),
    onTertiary = Color(0xFF2B206D),
    tertiaryContainer = Color(0xFF423688),
    onTertiaryContainer = Color(0xFFE5DFFF),
    background = Color(0xFF0E131A),
    onBackground = Color(0xFFE7EEF6),
    surface = Color(0xFF0E131A),
    onSurface = Color(0xFFE7EEF6),
    surfaceVariant = Color(0xFF333F4D),
    onSurfaceVariant = Color(0xFFB8C6D6),
    surfaceContainerLowest = Color(0xFF090D12),
    surfaceContainerLow = Color(0xFF161D27),
    surfaceContainer = Color(0xFF1C2531),
    surfaceContainerHigh = Color(0xFF242F3E),
    surfaceContainerHighest = Color(0xFF2E3B4D),
    outline = Color(0xFF8494A6),
    outlineVariant = Color(0xFF3B4858),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D24),
    onErrorContainer = Color(0xFFFFDAD6)
)

private fun ColorScheme.softenDynamicLight(): ColorScheme {
    val softBase = surfaceContainerLowest
    return copy(
        primaryContainer = lerp(primaryContainer, softBase, 0.54f),
        onPrimaryContainer = lerp(onPrimaryContainer, Color(0xFF0D1418), 0.35f),
        secondaryContainer = lerp(secondaryContainer, softBase, 0.45f),
        onSecondaryContainer = lerp(onSecondaryContainer, Color(0xFF0D1418), 0.30f),
        tertiaryContainer = lerp(tertiaryContainer, softBase, 0.48f),
        onTertiaryContainer = lerp(onTertiaryContainer, Color(0xFF0D1418), 0.30f),
        background = lerp(background, Color(0xFFF7F9FB), 0.40f),
        surface = lerp(surface, Color(0xFFF7F9FB), 0.40f),
        surfaceContainerLow = lerp(surfaceContainerLow, Color(0xFFF0F3F6), 0.35f)
    )
}

private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F6FA),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F6FA),
    onSurfaceVariant = Color(0xFFC2CEDB),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0E12),
    surfaceContainer = Color(0xFF12161D),
    surfaceContainerHigh = Color(0xFF19202A),
    surfaceContainerHighest = Color(0xFF222B37),
    outlineVariant = Color(0xFF2C3542)
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val ExpressiveTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.25).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun BuzzItTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val context = LocalContext.current

    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val raw = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context).softenDynamicLight()
            if (themeMode == ThemeMode.AMOLED) raw.toAmoled() else raw
        }
        themeMode == ThemeMode.AMOLED -> DarkColorScheme.toAmoled()
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val animSpec = tween<Color>(durationMillis = 220, easing = FastOutSlowInEasing)
    val bg by animateColorAsState(baseScheme.background, animSpec, label = "bg")
    val surface by animateColorAsState(baseScheme.surface, animSpec, label = "surface")
    val primary by animateColorAsState(baseScheme.primary, animSpec, label = "primary")
    val animatedScheme = baseScheme.copy(background = bg, surface = surface, primary = primary)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !useDark
            insets.isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = animatedScheme,
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        content = content
    )
}
