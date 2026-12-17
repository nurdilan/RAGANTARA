package id.ragantara.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LightColors = lightColorScheme(
    background = Color(0xFFF4F7F5),
    onBackground = Color(0xFF14252D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14252D),
    surfaceContainer = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF4A5D65),
    primary = Color(0xFF16A6A0),
    onPrimary = Color(0xFF14252D),
    tertiary = Color(0xFFC6F36B),
    onTertiary = Color(0xFF14252D),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFF6B7C83),
    outlineVariant = Color(0xFFD5DEDA),
)
val DarkColors = darkColorScheme(
    background = Color(0xFF0E1B21),
    onBackground = Color(0xFFF4F7F5),
    surface = Color(0xFF14252D),
    onSurface = Color(0xFFF4F7F5),
    surfaceContainer = Color(0xFF14252D),
    onSurfaceVariant = Color(0xFFA9BCC2),
    primary = Color(0xFF16A6A0),
    onPrimary = Color(0xFF0E1B21),
    tertiary = Color(0xFFC6F36B),
    onTertiary = Color(0xFF14252D),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF0E1B21),
    outline = Color(0xFF718891),
    outlineVariant = Color(0xFF2A404A),
)

// Warna teks tautan, di luar peran Material
val LinkLight = Color(0xFF0B6E6A)
val LinkDark = Color(0xFF4FD1CA)

private val AppShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
)

// Font dipasang setelah berkas OFL ditambahkan ke res/font
@Composable
fun RagantaraTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, shapes = AppShapes, content = content)
}
