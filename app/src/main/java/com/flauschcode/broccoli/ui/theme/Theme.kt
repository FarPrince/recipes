package com.flauschcode.broccoli.ui.theme

import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceManager

/** Light, dark or follow the system, stored under the same key and values the old settings screen used. */
enum class ThemeMode(val value: String) {
    SYSTEM("MODE_NIGHT_FOLLOW_SYSTEM"), LIGHT("MODE_NIGHT_NO"), DARK("MODE_NIGHT_YES");

    companion object {
        fun of(value: String?) = entries.firstOrNull { it.value == value } ?: SYSTEM
    }
}

object ThemePrefs {
    const val MODE = "theme"
    const val DYNAMIC = "dynamic-color"
    const val PURE_BLACK = "pure-black"
}

data class ThemeSettings(val mode: ThemeMode, val dynamic: Boolean, val pureBlack: Boolean)

@Composable
fun rememberThemeSettings(): ThemeSettings {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    fun read() = ThemeSettings(
        ThemeMode.of(prefs.getString(ThemePrefs.MODE, null)),
        prefs.getBoolean(ThemePrefs.DYNAMIC, true),
        prefs.getBoolean(ThemePrefs.PURE_BLACK, false),
    )
    var settings by remember { mutableStateOf(read()) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ThemePrefs.MODE || key == ThemePrefs.DYNAMIC || key == ThemePrefs.PURE_BLACK) settings = read()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return settings
}

/**
 * Material 3 Expressive: the wallpaper's colours on Android 12+, otherwise a scheme from Broccoli's green, and the
 * expressive spring motion every component reads.
 */
@Composable
fun BroccoliTheme(settings: ThemeSettings = rememberThemeSettings(), content: @Composable () -> Unit) {
    val dark = when (settings.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = remember(dark, settings, context.resources.configuration) {
        val base = when {
            settings.dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dark -> BroccoliDark
            else -> BroccoliLight
        }
        if (dark && settings.pureBlack) base.pureBlack() else base
    }
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), typography = BroccoliTypography, content = content)
}

fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black, surfaceDim = Color.Black,
)

/** Tonal palettes around the old brand green #2E7D32. */
private val BroccoliLight = lightColorScheme(
    primary = Color(0xFF2E6B30), onPrimary = Color.White, primaryContainer = Color(0xFFB1F2A9), onPrimaryContainer = Color(0xFF00210A),
    inversePrimary = Color(0xFF96D58F),
    secondary = Color(0xFF52634F), onSecondary = Color.White, secondaryContainer = Color(0xFFD5E8CF), onSecondaryContainer = Color(0xFF101F10),
    tertiary = Color(0xFF38656A), onTertiary = Color.White, tertiaryContainer = Color(0xFFBCEBF0), onTertiaryContainer = Color(0xFF002023),
    background = Color(0xFFF7FBF1), onBackground = Color(0xFF181D17), surface = Color(0xFFF7FBF1), onSurface = Color(0xFF181D17),
    surfaceVariant = Color(0xFFDEE5D8), onSurfaceVariant = Color(0xFF424940), surfaceTint = Color(0xFF2E6B30),
    inverseSurface = Color(0xFF2D322C), inverseOnSurface = Color(0xFFEEF2E9),
    outline = Color(0xFF72796F), outlineVariant = Color(0xFFC2C9BD),
    surfaceBright = Color(0xFFF7FBF1), surfaceDim = Color(0xFFD7DBD2),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F5EC), surfaceContainer = Color(0xFFEBEFE6),
    surfaceContainerHigh = Color(0xFFE6E9E0), surfaceContainerHighest = Color(0xFFE0E4DB),
)

private val BroccoliDark = darkColorScheme(
    primary = Color(0xFF96D58F), onPrimary = Color(0xFF00390F), primaryContainer = Color(0xFF13521C), onPrimaryContainer = Color(0xFFB1F2A9),
    inversePrimary = Color(0xFF2E6B30),
    secondary = Color(0xFFB9CCB4), onSecondary = Color(0xFF253423), secondaryContainer = Color(0xFF3B4B38), onSecondaryContainer = Color(0xFFD5E8CF),
    tertiary = Color(0xFFA0CFD4), onTertiary = Color(0xFF00363B), tertiaryContainer = Color(0xFF1F4D52), onTertiaryContainer = Color(0xFFBCEBF0),
    background = Color(0xFF10140F), onBackground = Color(0xFFE0E4DB), surface = Color(0xFF10140F), onSurface = Color(0xFFE0E4DB),
    surfaceVariant = Color(0xFF424940), onSurfaceVariant = Color(0xFFC2C9BD), surfaceTint = Color(0xFF96D58F),
    inverseSurface = Color(0xFFE0E4DB), inverseOnSurface = Color(0xFF2D322C),
    outline = Color(0xFF8C9388), outlineVariant = Color(0xFF424940),
    surfaceBright = Color(0xFF363A34), surfaceDim = Color(0xFF10140F),
    surfaceContainerLowest = Color(0xFF0B0F0A), surfaceContainerLow = Color(0xFF181D17), surfaceContainer = Color(0xFF1C211B),
    surfaceContainerHigh = Color(0xFF272B25), surfaceContainerHighest = Color(0xFF323630),
)
