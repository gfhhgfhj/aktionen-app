package at.aktionen.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Fixed, high-contrast colors (no dynamic/wallpaper colors): the app must
// look the same and stay readable on every phone. Red = "Aktion".
private val LightColors = lightColorScheme(
    primary = Color(0xFFB3261E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFF1B5E20),
    onSecondary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF111111),
    surface = Color.White,
    onSurface = Color(0xFF111111),
    onSurfaceVariant = Color(0xFF333333),
    surfaceContainer = Color(0xFFF3F3F3),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB4AB),
    onPrimary = Color(0xFF690005),
    primaryContainer = Color(0xFF93000A),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFA5D6A7),
    onSecondary = Color(0xFF00390A),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFFDDDDDD),
    surfaceContainer = Color(0xFF1E1E1E),
)

// Larger than Material defaults: body text >= 18sp (CLAUDE.md). All sizes are
// in sp, so the phone's font size setting scales them further.
private val base = Typography()
private val AppTypography = Typography(
    headlineSmall = base.headlineSmall.copy(fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = base.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 18.sp, lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
    bodySmall = base.bodySmall.copy(fontSize = 18.sp, lineHeight = 24.sp),
    labelLarge = base.labelLarge.copy(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontSize = 14.sp, lineHeight = 18.sp),
)

@Composable
fun AktionenTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}

