package app.chesstier.sim

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessStyles
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalChessStyle
import app.chesstier.ui.ChessTier

/** Largura do painel do Chessnut nos prints do simulador. */
val LARGURA_PAINEL_CHESSNUT = 340.dp

private val GUTTER = 18.dp
private val LED = Color(0xFFE53935)

/**
 * O Chessnut simulado como ele está na mesa: peças na posição física (referencial do tabuleiro, brancas embaixo),
 * LEDs acesos no canto inferior esquerdo de cada casa (como no Chessnut Go) e o estado da conexão.
 * Não passa pela facade: mostra o que o tabuleiro tem, não o que o app acha que ele tem.
 */
@Composable
fun PainelChessnut(chessnut: SimulatedChessnutBoard, modifier: Modifier = Modifier) {
    val conectado = chessnut.connected.value
    val leds = chessnut.leds
    ChessTierTheme {
        androidx.compose.runtime.CompositionLocalProvider(LocalChessStyle provides ChessStyles.Default) {
            Column(
                modifier.fillMaxHeight().background(Color(0xFF3B342E)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Chessnut Go simulado", color = ChessTier.colors.bubble, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("o tabuleiro físico, na mesa", color = ChessTier.colors.line, fontSize = 14.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(if (conectado) Color(0xFF66BB6A) else Color(0xFF9E9E9E), CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(if (conectado) "conectado" else "desconectado", color = ChessTier.colors.bubble, fontSize = 16.sp)
                }
                Box(Modifier.fillMaxWidth().border(2.dp, if (conectado) ChessTier.colors.line else Color(0xFF6E6E6E))) {
                    Box(Modifier.background(ChessTier.colors.bubble).padding(6.dp)) {
                        ChessBoardView(
                            placement = chessnut.lastPlacement.value,
                            userColor = PlayerColor.WHITE,
                            orientation = null,
                            highlight = null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        CamadaLeds(leds, Modifier.padding(start = GUTTER).fillMaxWidth())
                        if (!conectado) {
                            Box(Modifier.matchParentSize().background(Color(0x88303030)), contentAlignment = Alignment.Center) {
                                Text("sem conexão", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text(
                    "LEDs: " + if (leds.isEmpty()) "apagados" else leds.sorted().joinToString(" "),
                    color = if (leds.isEmpty()) ChessTier.colors.line else Color(0xFFFF8A80),
                    fontSize = 16.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text("posição física:", color = ChessTier.colors.line, fontSize = 13.sp)
                Text(chessnut.lastPlacement.value ?: "(nenhuma)", color = ChessTier.colors.bubble, fontSize = 12.sp)
            }
        }
    }
}

/** Pontos de LED no canto inferior esquerdo das casas acesas, sobre a área das casas do [ChessBoardView]. */
@Composable
private fun CamadaLeds(leds: Set<String>, modifier: Modifier) {
    Canvas(modifier.aspectRatio(1f)) {
        val cell = size.width / 8f
        for (sq in leds) {
            val col = sq[0] - 'a'
            val row = 8 - sq[1].digitToInt()
            if (col !in 0..7 || row !in 0..7) continue
            val r = cell * 0.13f
            val centro = Offset(col * cell + r * 1.6f, (row + 1) * cell - r * 1.6f)
            drawCircle(LED, radius = r, center = centro)
            drawCircle(Color.White, radius = r, center = centro, style = Stroke(width = r * 0.35f))
            drawRect(LED.copy(alpha = 0.18f), Offset(col * cell, row * cell), androidx.compose.ui.geometry.Size(cell, cell))
        }
    }
}
