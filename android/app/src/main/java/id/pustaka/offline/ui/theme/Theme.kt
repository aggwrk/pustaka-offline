package id.pustaka.offline.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF8C4A1F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF6E3D2),
    onPrimaryContainer = Color(0xFF341605),
    secondary = Color(0xFF2D4F4A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5E8E4),
    onSecondaryContainer = Color(0xFF102A26),
    background = Color(0xFFF8F6F1),
    onBackground = Color(0xFF1C1B18),
    surface = Color(0xFFFFFDF9),
    onSurface = Color(0xFF1C1B18),
    surfaceVariant = Color(0xFFECE8DF),
    onSurfaceVariant = Color(0xFF5D5950),
    outline = Color(0xFFD4CFC4)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE5A472),
    onPrimary = Color(0xFF3E1C07),
    primaryContainer = Color(0xFF5D2F12),
    onPrimaryContainer = Color(0xFFF9DFCA),
    secondary = Color(0xFF8CC4BA),
    onSecondary = Color(0xFF0E2C27),
    secondaryContainer = Color(0xFF1F453F),
    onSecondaryContainer = Color(0xFFCDE9E4),
    background = Color(0xFF111110),
    onBackground = Color(0xFFEBE8E1),
    surface = Color(0xFF1A1917),
    onSurface = Color(0xFFEBE8E1),
    surfaceVariant = Color(0xFF282623),
    onSurfaceVariant = Color(0xFFB5B0A5),
    outline = Color(0xFF3E3B36)
)

data class CoverPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val accent: Color,
    val textColor: Color = Color(0xFFFDFBF7)
)

val BookCoverPalettes = listOf(
    CoverPalette(Color(0xFF1B365D), Color(0xFF0F203A), Color(0xFFE5A472)),
    CoverPalette(Color(0xFF2C4A3E), Color(0xFF1A2F27), Color(0xFFD9C382)),
    CoverPalette(Color(0xFF6B2D26), Color(0xFF421814), Color(0xFFF3C6A5)),
    CoverPalette(Color(0xFF3D315B), Color(0xFF241C38), Color(0xFFE8B4BC)),
    CoverPalette(Color(0xFF7A4E24), Color(0xFF4E3012), Color(0xFFF4DFB6)),
    CoverPalette(Color(0xFF1D4E5F), Color(0xFF0E2E3A), Color(0xFFA8DADC)),
    CoverPalette(Color(0xFF4A3B32), Color(0xFF2D221C), Color(0xFFE0B48A)),
    CoverPalette(Color(0xFF264653), Color(0xFF162C35), Color(0xFFE9C46A)),
    CoverPalette(Color(0xFF5C2B42), Color(0xFF381727), Color(0xFFF2C6D8)),
    CoverPalette(Color(0xFF384D28), Color(0xFF212F16), Color(0xFFCFE1B9)),
    CoverPalette(Color(0xFF843B21), Color(0xFF542211), Color(0xFFFAD2B8)),
    CoverPalette(Color(0xFF2B3A42), Color(0xFF182227), Color(0xFFBDD4DE)),
    CoverPalette(Color(0xFF5A4632), Color(0xFF382A1D), Color(0xFFE6CEAA)),
    CoverPalette(Color(0xFF283863), Color(0xFF17213E), Color(0xFFA9C5F5)),
    CoverPalette(Color(0xFF4F2F4C), Color(0xFF311B2F), Color(0xFFE3B8DF)),
    CoverPalette(Color(0xFF254441), Color(0xFF152927), Color(0xFFA7DCD4))
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun PustakaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
