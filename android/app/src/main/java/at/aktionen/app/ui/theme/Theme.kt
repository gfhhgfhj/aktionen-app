package at.aktionen.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Fixed colors (no wallpaper colors): the app must look the same and stay
// readable on every phone. Red = "Aktion", green = savings, amber = hurry.
// Pages sit on a warm tinted background; cards are raised above it.
private val LightColors = lightColorScheme(
    primary = Color(0xFFC0122C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF5B0013),
    secondary = Color(0xFF1E6B32),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3EFD2),
    onSecondaryContainer = Color(0xFF0A3816),
    tertiary = Color(0xFF8A4F00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1BF),
    onTertiaryContainer = Color(0xFF462600),
    background = Color(0xFFF7F1EF),
    onBackground = Color(0xFF1C1716),
    surface = Color(0xFFF7F1EF),
    onSurface = Color(0xFF1C1716),
    surfaceVariant = Color(0xFFF0E5E2),
    onSurfaceVariant = Color(0xFF4E4441),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCF7F5),
    surfaceContainer = Color(0xFFF1EAE8),
    surfaceContainerHigh = Color(0xFFEBE3E1),
    surfaceContainerHighest = Color(0xFFE4DCDA),
    outline = Color(0xFF81736F),
    outlineVariant = Color(0xFFDDD0CC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB3B1),
    onPrimary = Color(0xFF680019),
    primaryContainer = Color(0xFF8F0A25),
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = Color(0xFF98D69B),
    onSecondary = Color(0xFF003911),
    secondaryContainer = Color(0xFF1C4C27),
    onSecondaryContainer = Color(0xFFC6F0C6),
    tertiary = Color(0xFFFFB960),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF5E3A00),
    onTertiaryContainer = Color(0xFFFFDDB6),
    background = Color(0xFF151110),
    onBackground = Color(0xFFEDE0DD),
    surface = Color(0xFF151110),
    onSurface = Color(0xFFEDE0DD),
    surfaceVariant = Color(0xFF2A2321),
    onSurfaceVariant = Color(0xFFD8C2BE),
    surfaceContainerLowest = Color(0xFF100C0B),
    surfaceContainerLow = Color(0xFF1D1817),
    surfaceContainer = Color(0xFF221C1B),
    surfaceContainerHigh = Color(0xFF2C2625),
    surfaceContainerHighest = Color(0xFF37302F),
    outline = Color(0xFFA08C88),
    outlineVariant = Color(0xFF524341),
)

/** Colors Material has no slot for. */
@Immutable
data class AppColors(
    /** Raised cards on the tinted page. */
    val card: Color,
    /** Background behind product photos (photos have white backgrounds). */
    val photo: Color,
    /** Floating navigation bar. */
    val navBar: Color,
)

private val LightAppColors = AppColors(card = Color.White, photo = Color.White, navBar = Color.White)
private val DarkAppColors = AppColors(card = Color(0xFF26201F), photo = Color.White, navBar = Color(0xFF302928))

private val LocalAppColors = staticCompositionLocalOf { LightAppColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable
        get() = LocalAppColors.current
}

// Font sizes are settled (body >= 18sp, see CLAUDE.md); only the screen
// titles are new. All sizes are in sp, so the phone's font setting scales them.
private val base = Typography()
private val AppTypography = Typography(
    headlineMedium = base.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 18.sp, lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
    bodySmall = base.bodySmall.copy(fontSize = 18.sp, lineHeight = 24.sp),
    labelLarge = base.labelLarge.copy(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AktionenTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppColors provides if (darkTheme) DarkAppColors else LightAppColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
