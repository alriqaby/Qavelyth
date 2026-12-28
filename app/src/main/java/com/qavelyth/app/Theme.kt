package com.qavelyth.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// Colours taken from the app icon: deep navy, violet and cyan.
val Navy = Color(0xFF07042A)
val Violet = Color(0xFF5B21D9)

private val Light = lightColorScheme(
    primary = Violet, onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE7FD), onPrimaryContainer = Color(0xFF2A0C6B),
    secondary = Color(0xFF0E7490), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCF5FA), onSecondaryContainer = Color(0xFF083F4D),
    background = Color(0xFFF6F5FB), onBackground = Color(0xFF16132B),
    surface = Color.White, onSurface = Color(0xFF16132B),
    onSurfaceVariant = Color(0xFF66627D), outlineVariant = Color(0xFFE5E2F0), outline = Color(0xFFC9C5DA),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFB79CFF), onPrimary = Color(0xFF21005E),
    primaryContainer = Color(0xFF2E2170), onPrimaryContainer = Color(0xFFE7DEFF),
    secondary = Color(0xFF5CE1F2), onSecondary = Color(0xFF00363F),
    secondaryContainer = Color(0xFF0C3A50), onSecondaryContainer = Color(0xFFC5F4FB),
    background = Navy, onBackground = Color(0xFFEDEBF8),
    surface = Color(0xFF141043), onSurface = Color(0xFFEDEBF8),
    onSurfaceVariant = Color(0xFFADA8CC), outlineVariant = Color(0xFF2A2563), outline = Color(0xFF423C80),
)

val Good: Color @Composable @ReadOnlyComposable
    get() = if (LocalDark.current) Color(0xFF6EE7A8) else Color(0xFF12784A)
val GoodBg: Color @Composable @ReadOnlyComposable
    get() = if (LocalDark.current) Color(0xFF0F3A2B) else Color(0xFFE3F6EC)
val Bad: Color @Composable @ReadOnlyComposable
    get() = if (LocalDark.current) Color(0xFFFF9DA6) else Color(0xFFB4232F)
val BadBg: Color @Composable @ReadOnlyComposable
    get() = if (LocalDark.current) Color(0xFF44182A) else Color(0xFFFDE8EA)

private val LocalDark = staticCompositionLocalOf { false }

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
    }
