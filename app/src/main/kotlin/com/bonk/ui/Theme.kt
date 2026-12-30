package com.bonk.ui

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Look
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private fun sans(weight: Int) = Font(
    R.font.google_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Sans = FontFamily(sans(400), sans(500), sans(600), sans(700))

private fun TextStyle.sans(weight: FontWeight? = null) =
    copy(fontFamily = Sans, fontWeight = weight ?: fontWeight)

private val BonkTypography = Typography().run {
    Typography(
        displayLarge = displayLarge.sans(FontWeight.SemiBold),
        displayMedium = displayMedium.sans(FontWeight.SemiBold),
        displaySmall = displaySmall.sans(FontWeight.SemiBold),
        headlineLarge = headlineLarge.sans(FontWeight.SemiBold),
        headlineMedium = headlineMedium.sans(FontWeight.SemiBold),
        headlineSmall = headlineSmall.sans(FontWeight.SemiBold),
        titleLarge = titleLarge.sans(FontWeight.SemiBold),
        titleMedium = titleMedium.sans(FontWeight.SemiBold),
        titleSmall = titleSmall.sans(FontWeight.SemiBold),
        bodyLarge = bodyLarge.sans(),
        bodyMedium = bodyMedium.sans(),
        bodySmall = bodySmall.sans(),
        labelLarge = labelLarge.sans(FontWeight.SemiBold),
        labelMedium = labelMedium.sans(),
        labelSmall = labelSmall.sans(),
    )
}

/** Used below Android 12, where the phone has no wallpaper colors to share. */
val FallbackLight = lightColorScheme(
    primary = Color(0xFF8F4C38), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD1), onPrimaryContainer = Color(0xFF723523),
    secondary = Color(0xFF77574E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBD1), onSecondaryContainer = Color(0xFF5D4037),
    tertiary = Color(0xFF6C5D2F), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF5E1A7), onTertiaryContainer = Color(0xFF534619),
    background = Color(0xFFFFF8F6), onBackground = Color(0xFF231917),
    surface = Color(0xFFFFF8F6), onSurface = Color(0xFF231917),
    surfaceVariant = Color(0xFFF5DED8), onSurfaceVariant = Color(0xFF53433F),
    outline = Color(0xFF85736E), outlineVariant = Color(0xFFD8C2BC),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFF1ED),
    surfaceContainer = Color(0xFFFCEAE5), surfaceContainerHigh = Color(0xFFF7E4E0),
    surfaceContainerHighest = Color(0xFFF1DFDA),
)

val FallbackDark = darkColorScheme(
    primary = Color(0xFFFFB5A0), onPrimary = Color(0xFF561F0F),
    primaryContainer = Color(0xFF723523), onPrimaryContainer = Color(0xFFFFDBD1),
    secondary = Color(0xFFE7BDB2), onSecondary = Color(0xFF442A22),
    secondaryContainer = Color(0xFF5D4037), onSecondaryContainer = Color(0xFFFFDBD1),
    tertiary = Color(0xFFD8C58D), onTertiary = Color(0xFF3B2F05),
    tertiaryContainer = Color(0xFF534619), onTertiaryContainer = Color(0xFFF5E1A7),
    background = Color(0xFF1A110F), onBackground = Color(0xFFF1DFDA),
    surface = Color(0xFF1A110F), onSurface = Color(0xFFF1DFDA),
    surfaceVariant = Color(0xFF53433F), onSurfaceVariant = Color(0xFFD8C2BC),
    outline = Color(0xFFA08C87), outlineVariant = Color(0xFF53433F),
    surfaceContainerLowest = Color(0xFF140C0A), surfaceContainerLow = Color(0xFF231917),
    surfaceContainer = Color(0xFF271D1B), surfaceContainerHigh = Color(0xFF322825),
    surfaceContainerHighest = Color(0xFF3D322F),
)

fun bonkColors(context: Context, look: Look, phoneIsDark: Boolean): ColorScheme {
    val dark = look.isDark(phoneIsDark)
    val colors = when {
        Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
        dark -> FallbackDark
        else -> FallbackLight
    }
    return if (look == Look.AMOLED) colors.onBlack() else colors
}

fun Look.isDark(phoneIsDark: Boolean): Boolean = when (this) {
    Look.PHONE -> phoneIsDark
    Look.LIGHT -> false
    Look.DARK, Look.AMOLED -> true
}

/** Backgrounds go fully black. Cards keep a trace of color so they still stand apart. */
private fun ColorScheme.onBlack(): ColorScheme {
    fun Color.darker(keep: Float) = lerp(Color.Black, this, keep)
    return copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = surfaceContainerLow.darker(0.7f),
        surfaceContainer = surfaceContainer.darker(0.82f),
        surfaceContainerHigh = surfaceContainerHigh.darker(0.88f),
        surfaceContainerHighest = surfaceContainerHighest.darker(0.94f),
    )
}

/** For bars along the screen edge, which should also be black in AMOLED dark. */
val ColorScheme.bar: Color get() = if (surface == Color.Black) Color.Black else surfaceContainer

@Composable
fun rememberLook(): Look {
    val prefs = LocalContext.current.bonk.prefs
    val look by remember { prefs.settings.map { it.look }.distinctUntilChanged() }.collectAsState(prefs.now.look)
    return look
}

/** Tells Android too, so the splash screen matches before bonk has drawn anything. */
fun tellAndroid(context: Context, look: Look) {
    if (Build.VERSION.SDK_INT < 31) return
    context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
        when (look) {
            Look.PHONE -> UiModeManager.MODE_NIGHT_AUTO
            Look.LIGHT -> UiModeManager.MODE_NIGHT_NO
            Look.DARK, Look.AMOLED -> UiModeManager.MODE_NIGHT_YES
        },
    )
}

/** Reads the font off the main thread. Otherwise the first screen that uses each weight stalls while it loads. */
fun warmFonts(context: Context) {
    val resolver = createFontFamilyResolver(context)
    listOf(400, 500, 600, 700).forEach { resolver.resolve(Sans, FontWeight(it)) }
}

@Composable
fun BonkTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val look = rememberLook()
    val phoneIsDark = isSystemInDarkTheme()
    // The configuration changes with the wallpaper, so this also picks up new wallpaper colors.
    val colors = remember(look, phoneIsDark, LocalConfiguration.current) { bonkColors(context, look, phoneIsDark) }
    MaterialExpressiveTheme(
        colorScheme = colors,
        typography = BonkTypography,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
