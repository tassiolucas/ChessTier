package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.chesstier.resources.Res
import app.chesstier.resources.spectral_italic
import app.chesstier.resources.spectral_medium
import app.chesstier.resources.spectral_regular
import app.chesstier.resources.spectral_semibold
import org.jetbrains.compose.resources.Font
import kotlin.random.Random

/** Paleta "papel e tinta" do ChessTier. */
object Paper {
    val Base = Color(0xFFF4F3EE)
    val Light = Color(0xFFFFFEFA)
    val Deep = Color(0xFFE8ECE9)
    val Edge = Color(0xFFCCD5D3)
    val Ink = Color(0xFF202E32)
    val InkSoft = Color(0xFF526368)
    val InkFaint = Color(0xFF66777A)
    val Rust = Color(0xFF176A73)
    val RustSoft = Color(0xFF3B7D85)
    val Sage = Color(0xFF337158)
    val Bubble = Color(0xFFEBF1EF)
    val BubbleBorder = Color(0xFFD9E1DD)
    val Shadow = Color(0x33000000)

}

@Composable
fun spectralFamily(): FontFamily = FontFamily(
    Font(Res.font.spectral_regular, FontWeight.Normal),
    Font(Res.font.spectral_medium, FontWeight.Medium),
    Font(Res.font.spectral_semibold, FontWeight.SemiBold),
    Font(Res.font.spectral_italic, FontWeight.Normal, FontStyle.Italic),
)

@Composable
fun ChessTierTheme(content: @Composable () -> Unit) {
    val serif = FontFamily.SansSerif
    val base = Typography()
    fun TextStyle.serif() = copy(fontFamily = serif, color = Paper.Ink)
    val typography = Typography(
        displaySmall = base.displaySmall.serif().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
        headlineMedium = base.headlineMedium.serif().copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = base.headlineSmall.serif().copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.serif().copy(fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
        titleMedium = base.titleMedium.serif().copy(fontWeight = FontWeight.Medium, fontSize = 18.sp),
        bodyLarge = base.bodyLarge.serif().copy(fontSize = 17.sp, lineHeight = 25.sp),
        bodyMedium = base.bodyMedium.serif().copy(fontSize = 16.sp, lineHeight = 22.sp),
        bodySmall = base.bodySmall.serif().copy(fontSize = 14.sp, color = Paper.InkSoft),
        labelLarge = base.labelLarge.serif().copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        labelMedium = base.labelMedium.serif().copy(fontSize = 14.sp),
        labelSmall = base.labelSmall.serif().copy(fontSize = 12.sp, letterSpacing = 0.5.sp),
    )
    val colors = lightColorScheme(
        primary = Paper.Rust,
        onPrimary = Paper.Light,
        secondary = Paper.Sage,
        background = Paper.Base,
        onBackground = Paper.Ink,
        surface = Paper.Light,
        onSurface = Paper.Ink,
        surfaceVariant = Paper.Deep,
        onSurfaceVariant = Paper.InkSoft,
        outline = Paper.Edge,
    )
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}

/** Flat mineral surface; board and feedback carry the visual emphasis. */
@Composable
fun PaperBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Paper.Base), content = content)
}
