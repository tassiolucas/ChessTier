package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.chesstier.resources.Res
import app.chesstier.resources.archivo_condensed_bold
import app.chesstier.resources.archivo_semibold
import app.chesstier.resources.newsreader_regular
import app.chesstier.resources.newsreader_regular_italic
import app.chesstier.resources.newsreader_medium
import app.chesstier.resources.newsreader_semibold
import org.jetbrains.compose.resources.Font

/** Semantic colour tokens of the "one screen" redesign. The interface never uses a character colour. */
@Immutable
class ChessTierColors(
    /** Screen background. */
    val background: Color,
    /** Speech bubble and card surface. */
    val bubble: Color,
    /** Primary text ("ink" by day, "chalk" by night). */
    val ink: Color,
    /** Secondary text. */
    val support: Color,
    /** Highlight, the single accent. */
    val accent: Color,
) {
    /** Hairline and divider colour, derived from [support]. */
    val line: Color get() = support.copy(alpha = LINE_ALPHA)

    private companion object {
        const val LINE_ALPHA = 0.35f
    }
}

val DayColors = ChessTierColors(
    background = Color(0xFFF4EFE4),
    bubble = Color(0xFFFBF8F1),
    ink = Color(0xFF1E2230),
    support = Color(0xFF4A4F5C),
    accent = Color(0xFFD9661F),
)

/** Feedback of the training (#456): right move / arrow in green, mistake in red; the night variants keep contrast on the dark card. */
val ChessTierColors.good: Color get() = if (this === NightColors) Color(0xFF6FBF8A) else Color(0xFF2F7D4F)
val ChessTierColors.bad: Color get() = if (this === NightColors) Color(0xFFE3715F) else Color(0xFFB93A2B)

val NightColors = ChessTierColors(
    background = Color(0xFF161A23),
    bubble = Color(0xFF1F2430),
    ink = Color(0xFFECE5D6),
    support = Color(0xFFA9A496),
    accent = Color(0xFFF09A4E),
)

/** Named text styles: Newsreader for voice, Archivo for the interface. */
@Immutable
class ChessTierType(
    val characterName: TextStyle,
    val speech: TextStyle,
    val plate: TextStyle,
    val action: TextStyle,
)

private val LocalChessTierColors = compositionLocalOf { DayColors }
private val LocalChessTierType = compositionLocalOf {
    ChessTierType(TextStyle.Default, TextStyle.Default, TextStyle.Default, TextStyle.Default)
}

/** Entry point to the design tokens: `ChessTier.colors.ink`, `ChessTier.type.speech`. */
object ChessTier {
    val colors: ChessTierColors @Composable @ReadOnlyComposable get() = LocalChessTierColors.current
    val type: ChessTierType @Composable @ReadOnlyComposable get() = LocalChessTierType.current
}


@Composable
private fun newsreaderFamily(): FontFamily = FontFamily(
    Font(Res.font.newsreader_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.newsreader_regular_italic, FontWeight.Normal, FontStyle.Italic),
    Font(Res.font.newsreader_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(Res.font.newsreader_medium, FontWeight.Medium, FontStyle.Normal),
)

@Composable
private fun archivoFamily(): FontFamily = FontFamily(Font(Res.font.archivo_semibold, FontWeight.SemiBold))

/** Archivo at 75% width, used by the plate. */
@Composable
private fun archivoCondensedFamily(): FontFamily = FontFamily(Font(Res.font.archivo_condensed_bold, FontWeight.Bold))

@Composable
private fun rememberChessTierType(): ChessTierType {
    val serif = newsreaderFamily()
    val sans = archivoFamily()
    val condensed = archivoCondensedFamily()
    return remember(serif, sans, condensed) {
        ChessTierType(
            characterName = TextStyle(fontFamily = serif, fontWeight = FontWeight.Medium, fontSize = 54.sp, lineHeight = (54 * 0.9f).sp),
            speech = TextStyle(fontFamily = serif, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 26.sp),
            plate = TextStyle(
                fontFamily = condensed,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.18.em,
            ),
            action = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        )
    }
}

private fun materialTypography(type: ChessTierType, colors: ChessTierColors): Typography {
    val base = Typography()
    fun TextStyle.voice() = type.speech.copy(fontSize = fontSize, lineHeight = lineHeight, color = colors.ink)
    return Typography(
        displaySmall = base.displaySmall.voice().copy(fontWeight = FontWeight.SemiBold),
        headlineMedium = base.headlineMedium.voice().copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = base.headlineSmall.voice().copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.voice().copy(fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
        titleMedium = base.titleMedium.voice().copy(fontWeight = FontWeight.Medium, fontSize = 18.sp),
        bodyLarge = base.bodyLarge.voice().copy(fontSize = 17.sp, lineHeight = 25.sp),
        bodyMedium = base.bodyMedium.voice().copy(fontSize = 16.sp, lineHeight = 22.sp),
        bodySmall = base.bodySmall.voice().copy(fontSize = 14.sp, color = colors.support),
        labelLarge = type.action.copy(color = colors.ink),
        labelMedium = type.action.copy(fontSize = 14.sp, color = colors.ink),
        labelSmall = type.plate.copy(color = colors.support),
    )
}

private fun materialColors(c: ChessTierColors, night: Boolean): ColorScheme =
    if (night) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.background, secondary = c.accent,
            background = c.background, onBackground = c.ink, surface = c.bubble, onSurface = c.ink,
            surfaceVariant = c.bubble, onSurfaceVariant = c.support, outline = c.line,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.bubble, secondary = c.accent,
            background = c.background, onBackground = c.ink, surface = c.bubble, onSurface = c.ink,
            surfaceVariant = c.bubble, onSurfaceVariant = c.support, outline = c.line,
        )
    }

private val SquareCorner = RoundedCornerShape(0.dp)
private val SquareShapes = Shapes(extraSmall = SquareCorner, small = SquareCorner, medium = SquareCorner, large = SquareCorner, extraLarge = SquareCorner)

/** Theme root. Night follows the system theme unless [night] is given. */
@Composable
fun ChessTierTheme(night: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (night) NightColors else DayColors
    val type = rememberChessTierType()
    val typography = remember(type, colors) { materialTypography(type, colors) }
    // No Surface wraps the screens, so uncoloured Text/Icon would fall back to Material's black (#419).
    CompositionLocalProvider(
        LocalChessTierColors provides colors,
        LocalChessTierType provides type,
        LocalContentColor provides colors.ink,
    ) {
        MaterialTheme(
            colorScheme = materialColors(colors, night),
            typography = typography,
            shapes = SquareShapes,
            content = content,
        )
    }
}

val HAIRLINE_WIDTH = 2.dp

/** Square corners with a 2dp line: the only border of the interface. */
fun Modifier.hairline(color: Color, width: Dp = HAIRLINE_WIDTH): Modifier = border(width, color, RectangleShape)

/** Hard, un-blurred shadow offset down-right. Reserved for achievement moments. */
fun Modifier.flatShadow(color: Color, offset: Dp = 5.dp): Modifier = drawBehind {
    val o = offset.toPx()
    drawRect(color, topLeft = Offset(o, o), size = size)
}

/** Flat screen background that follows the active theme. */
@Composable
fun PaperBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(ChessTier.colors.background), content = content)
}
