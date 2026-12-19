package hr.primelink.sipclient.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import hr.primelink.sipclient.R

/** Boje s dizajn-platna. Iste uloge u svijetloj i tamnoj temi. */
@Immutable
data class AppColors(
    val bg: Color,
    val surface: Color,
    val key: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val line: Color,
    val green: Color,
    val red: Color,
    val isDark: Boolean,
)

val LightColors = AppColors(
    bg = Color(0xFFF2F6FB),
    surface = Color(0xFFFFFFFF),
    key = Color(0xFFFFFFFF),
    ink = Color(0xFF0E1B2C),
    muted = Color(0xFF5B6B7F),
    accent = Color(0xFF1877F2),
    accentSoft = Color(0xFFE4EFFD),
    accentInk = Color(0xFF1565D8),
    line = Color(0xFFE3EAF3),
    green = Color(0xFF1FBF75),
    red = Color(0xFFD92D41),
    isDark = false,
)

val DarkColors = AppColors(
    bg = Color(0xFF0A1120),
    surface = Color(0xFF121B2D),
    key = Color(0xFF172236),
    ink = Color(0xFFE9EFF8),
    muted = Color(0xFF93A3B8),
    accent = Color(0xFF2F80F5),
    accentSoft = Color(0xFF17294A),
    accentInk = Color(0xFF8CBBFF),
    line = Color(0xFF1F2B42),
    green = Color(0xFF22C27A),
    red = Color(0xFFFF6B7A),
    isDark = true,
)

val LocalAppColors = staticCompositionLocalOf { LightColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable
        get() = LocalAppColors.current
}

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

private fun TextStyle.manrope() = copy(fontFamily = Manrope)

private val base = Typography()

val AppTypography = Typography(
    displayLarge = base.displayLarge.manrope(),
    displayMedium = base.displayMedium.manrope(),
    displaySmall = base.displaySmall.manrope(),
    headlineLarge = base.headlineLarge.manrope(),
    headlineMedium = base.headlineMedium.manrope(),
    headlineSmall = base.headlineSmall.manrope(),
    titleLarge = base.titleLarge.manrope(),
    titleMedium = base.titleMedium.manrope(),
    titleSmall = base.titleSmall.manrope(),
    bodyLarge = base.bodyLarge.manrope(),
    bodyMedium = base.bodyMedium.manrope(),
    bodySmall = base.bodySmall.manrope(),
    labelLarge = base.labelLarge.manrope(),
    labelMedium = base.labelMedium.manrope(),
    labelSmall = base.labelSmall.manrope(),
)

@Composable
fun SipTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = Color.White,
            background = c.bg, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink,
            onSurfaceVariant = c.muted, outline = c.line, error = c.red,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = Color.White,
            background = c.bg, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink,
            onSurfaceVariant = c.muted, outline = c.line, error = c.red,
        )
    }
    CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
