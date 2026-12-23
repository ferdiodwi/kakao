package id.ac.cocoavision.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Forest = Color(0xFF24543A)
val Paper = Color(0xFFF8F9F5)
val Cocoa = Color(0xFF704B36)
val Leaf = Color(0xFFE5EDE2)
val Ink = Color(0xFF18261E)
val Muted = Color(0xFF69736C)

private val Colors = lightColorScheme(
    primary = Forest, onPrimary = Color.White,
    primaryContainer = Leaf, onPrimaryContainer = Forest,
    secondary = Cocoa, onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E5D9), onSecondaryContainer = Color(0xFF52341F),
    tertiary = Forest,
    background = Paper, onBackground = Ink,
    surface = Color.White, onSurface = Ink,
    surfaceVariant = Color(0xFFEEEFE7), onSurfaceVariant = Muted,
    surfaceContainer = Color(0xFFF0F1E9),
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color(0xFFE9ECE2),
    outline = Color(0xFF879289), outlineVariant = Color(0xFFE0E5E0),
    error = Color(0xFFBD4545), onError = Color.White,
    errorContainer = Color(0xFFFCE4DF), onErrorContainer = Color(0xFF70201A),
)

@Composable
fun CocoaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Colors,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(20.dp),
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
            headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
            titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
            titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
            labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        ),
        content = content,
    )
}

