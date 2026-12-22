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
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.aktionen.app.R

// Fixed colors (no wallpaper colors): the app must look the same and stay
// readable on every phone. Red = "Aktion", green = savings, amber = hurry.
// Pages sit on a warm tinted background; cards are raised above it.
private val LightColors = lightColorScheme(
    inversePrimary = Color(0xFFFFB3B1),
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
    background = Color(0xFFF4F1F0),
    onBackground = Color(0xFF1D1413),
    surface = Color(0xFFF4F1F0),
    onSurface = Color(0xFF1D1413),
    surfaceVariant = Color(0xFFF0E5E2),
    onSurfaceVariant = Color(0xFF5C4E4C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCF7F5),
    surfaceContainer = Color(0xFFF1EAE8),
    surfaceContainerHigh = Color(0xFFEBE3E1),
    surfaceContainerHighest = Color(0xFFE4DCDA),
    outline = Color(0xFF81736F),
    outlineVariant = Color(0xFFDDD0CC),
)

private val DarkColors = darkColorScheme(
    inversePrimary = Color(0xFFA50D24),
    primary = Color(0xFFFF6B74),
    onPrimary = Color(0xFF2B0006),
    primaryContainer = Color(0xFF5E1420),
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = Color(0xFF98D69B),
    onSecondary = Color(0xFF003911),
    secondaryContainer = Color(0xFF1C4C27),
    onSecondaryContainer = Color(0xFFC6F0C6),
    tertiary = Color(0xFFFFB960),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF5E3A00),
    onTertiaryContainer = Color(0xFFFFDDB6),
    background = Color(0xFF141010),
    onBackground = Color(0xFFF5E9E7),
    surface = Color(0xFF141010),
    onSurface = Color(0xFFF5E9E7),
    surfaceVariant = Color(0xFF2A2321),
    onSurfaceVariant = Color(0xFFCDB9B5),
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
    /** Bottom navigation bar and its hairline. */
    val navBar: Color,
    val hairline: Color,
    /** The red header every screen starts with, and what sits on it. */
    val band: Color,
    val onBand: Color,
    val onBandSoft: Color,
    val bandButton: Color,
    /** Red print on the white price tag. */
    val tagInk: Color,
)

private val LightAppColors = AppColors(
    card = Color.White,
    photo = Color.White,
    navBar = Color.White,
    hairline = Color(0xFFE3DBD9),
    band = Color(0xFFC0122C),
    onBand = Color.White,
    onBandSoft = Color(0xFFFFE1E0),
    bandButton = Color(0x2EFFFFFF),
    tagInk = Color(0xFFA50D24),
)
private val DarkAppColors = LightAppColors.copy(
    card = Color(0xFF231C1B),
    navBar = Color(0xFF1D1716),
    hairline = Color(0xFF3B302E),
    band = Color(0xFF8E0B22),
    onBandSoft = Color(0xFFFFD6D5),
)

private val LocalAppColors = staticCompositionLocalOf { LightAppColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable
        get() = LocalAppColors.current
}

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Sofia Sans (SIL Open Font License, see assets/licenses), as one variable font file. */
private val SofiaSans = FontFamily((500..900 step 100).map { variable(R.font.sofia_sans, it) })

/** The narrow heavy cut, for prices and discounts, as on a shelf label. */
val PriceFont = FontFamily(listOf(800, 900).map { variable(R.font.sofia_sans_extra_condensed, it) })

// Font sizes are settled (body >= 18sp, see CLAUDE.md). All sizes are in sp,
// so the phone's font setting scales them.
private val base = Typography()
private fun style(from: TextStyle, size: Int, line: Int, weight: FontWeight) =
    from.copy(fontFamily = SofiaSans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp)

private val AppTypography = Typography(
    headlineLarge = style(base.headlineLarge, 34, 38, FontWeight.Black),
    headlineMedium = style(base.headlineMedium, 30, 36, FontWeight.Black),
    headlineSmall = style(base.headlineSmall, 26, 31, FontWeight.Black),
    titleLarge = style(base.titleLarge, 22, 27, FontWeight.ExtraBold),
    titleMedium = style(base.titleMedium, 20, 24, FontWeight.Bold),
    titleSmall = style(base.titleSmall, 18, 23, FontWeight.Bold),
    bodyLarge = style(base.bodyLarge, 18, 24, FontWeight.Medium),
    bodyMedium = style(base.bodyMedium, 18, 23, FontWeight.Medium),
    bodySmall = style(base.bodySmall, 18, 23, FontWeight.Medium),
    labelLarge = style(base.labelLarge, 18, 22, FontWeight.Bold),
    labelMedium = style(base.labelMedium, 16, 20, FontWeight.Bold),
    labelSmall = style(base.labelSmall, 15, 19, FontWeight.Bold),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
