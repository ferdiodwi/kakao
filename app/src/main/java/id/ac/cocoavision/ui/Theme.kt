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

val Forest = Color(0xFF24543E)
val Paper = Color(0xFFF8F7F2)
val Cocoa = Color(0xFF704B36)
val Leaf = Color(0xFFE6EDDF)
val Ink = Color(0xFF202D24)
val Muted = Color(0xFF556154)

private val Colors = lightColorScheme(
    primary = Forest, onPrimary = Color.White,
    primaryContainer = Leaf, onPrimaryContainer = Forest,
    secondary = Cocoa, onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E5D9), onSecondaryContainer = Color(0xFF52341F),
    tertiary = Forest,
    background = Paper, onBackground = Ink,
    surface = Paper, onSurface = Ink,
    surfaceVariant = Color(0xFFEEEFE7), onSurfaceVariant = Muted,
    surfaceContainer = Color(0xFFF0F1E9),
    surfaceContainerLow = Color(0xFFF4F4ED),
    surfaceContainerHigh = Color(0xFFE9ECE2),
    outline = Color(0xFF737D70), outlineVariant = Color(0xFFD7DCCF),
    error = Color(0xFF9C3029), onError = Color.White,
    errorContainer = Color(0xFFFCE4DF), onErrorContainer = Color(0xFF70201A),
)

@Composable
fun CocoaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Colors,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 40.sp),
            headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 28.sp, lineHeight = 34.sp),
            titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
            titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
            labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        ),
        content = content,
    )
}

