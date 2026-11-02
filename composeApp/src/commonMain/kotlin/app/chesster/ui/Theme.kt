package app.chesster.ui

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
import app.chesster.resources.Res
import app.chesster.resources.spectral_italic
import app.chesster.resources.spectral_medium
import app.chesster.resources.spectral_regular
import app.chesster.resources.spectral_semibold
import org.jetbrains.compose.resources.Font
import kotlin.random.Random

/** Paleta "papel e tinta" do ChessTer. */
object Paper {
    val Base = Color(0xFFEFE2CA)
    val Light = Color(0xFFF7EEDD)
    val Deep = Color(0xFFE3D2B4)
    val Edge = Color(0xFFC9B48F)
    val Ink = Color(0xFF2E2620)
    val InkSoft = Color(0xFF5E5146)
    val InkFaint = Color(0xFF8C7B69)
    val Rust = Color(0xFFA5533A)
    val RustSoft = Color(0xFFC77A5C)
    val Sage = Color(0xFF5F7A63)
    val Bubble = Color(0xFFF4EAD7)
    val BubbleBorder = Color(0xFFCCB894)
    val Shadow = Color(0x33000000)

    // Tabuleiro
    val SquareLight = Color(0xFFF3E7CF)
    val SquareDark = Color(0xFFD8C19B)
    val Stipple = Color(0xFF9E8159)
    val LastMove = Color(0x8CC9C46A)
    val Awaiting = Color(0x99E3A44B)
    val Selected = Color(0x80A5533A)
    val Check = Color(0xCCB8432F)
    val Hint = Color(0xCCA5533A)
    val Halo = Color(0x40C0605A)
    val Hover = Color(0x55C0605A)
    val TargetDot = Color(0x99A5533A)
}

@Composable
fun spectralFamily(): FontFamily = FontFamily(
    Font(Res.font.spectral_regular, FontWeight.Normal),
    Font(Res.font.spectral_medium, FontWeight.Medium),
    Font(Res.font.spectral_semibold, FontWeight.SemiBold),
    Font(Res.font.spectral_italic, FontWeight.Normal, FontStyle.Italic),
)

@Composable
fun ChessTerTheme(content: @Composable () -> Unit) {
    val serif = spectralFamily()
    val base = Typography()
    fun TextStyle.serif() = copy(fontFamily = serif, color = Paper.Ink)
    val typography = Typography(
        displaySmall = base.displaySmall.serif().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
        headlineMedium = base.headlineMedium.serif().copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = base.headlineSmall.serif().copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.serif().copy(fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
        titleMedium = base.titleMedium.serif().copy(fontWeight = FontWeight.Medium, fontSize = 19.sp),
        bodyLarge = base.bodyLarge.serif().copy(fontSize = 19.sp, lineHeight = 26.sp),
        bodyMedium = base.bodyMedium.serif().copy(fontSize = 16.sp, lineHeight = 22.sp),
        bodySmall = base.bodySmall.serif().copy(fontSize = 14.sp, color = Paper.InkSoft),
        labelLarge = base.labelLarge.serif().copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
        labelMedium = base.labelMedium.serif().copy(fontSize = 14.sp),
        labelSmall = base.labelSmall.serif().copy(fontSize = 12.sp, letterSpacing = 1.2.sp),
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

/** Fundo de papel: degradê suave + grão fino gerado uma vez. */
@Composable
fun PaperBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val grain = remember {
        val rnd = Random(7)
        List(900) { Triple(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()) }
    }
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Paper.Light, Paper.Base, Paper.Deep))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            for ((x, y, a) in grain) {
                drawCircle(
                    color = Paper.InkFaint.copy(alpha = 0.05f + a * 0.08f),
                    radius = 0.6f + a * 1.1f,
                    center = Offset(x * size.width, y * size.height),
                )
            }
        }
        content()
    }
}
