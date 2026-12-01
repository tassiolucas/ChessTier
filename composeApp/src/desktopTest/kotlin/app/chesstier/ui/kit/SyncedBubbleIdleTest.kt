package app.chesstier.ui.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.speech.SpeechCue
import app.chesstier.speech.pack.VoiceAlignment
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * #778 / AC-REV-05: com a fala já dita por inteiro (o cue com alinhamento continua no balão depois do áudio acabar),
 * o balão parado não pode pedir quadro nem alocar sem parar. Mede os bytes alocados por quadro depois que o texto completou.
 */
class SyncedBubbleIdleTest {
    private val raw = "Um lance pesado. O melhor era outro: a dama ficava protegida e você mantinha o peso."
    private val alignment = VoiceAlignment.parse(
        """{"words":[""" + raw.split(" ").mapIndexed { i, w -> """{"w":"$w","start":${i * 0.2},"end":${i * 0.2 + 0.15}}""" }.joinToString(",") + "]}",
    )!!

    @Test
    fun balaoSincronizadoParadoNaoAlocaPorQuadro() {
        val scene = ImageComposeScene(720, 400, Density(2f)) {
            ChessTierTheme(night = false) {
                PaperBackground { Box(Modifier.fillMaxWidth()) { TypingSpeechBubble(listOf(raw), cue = SpeechCue(raw, alignment)) } }
            }
        }
        try {
            var t = 0L
            fun pump() { t += 16_000_000L; scene.render(t).close() }
            repeat(200) { pump() } // 3,2 s de relógio: o áudio (~3 s) acabou e o texto completou
            val mx = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
            val tid = Thread.currentThread().id
            val before = mx.getThreadAllocatedBytes(tid)
            repeat(300) { pump() }
            val perFrame = (mx.getThreadAllocatedBytes(tid) - before) / 300
            println("BUBBLE-IDLE alocado/quadro=$perFrame B")
            assertTrue(perFrame < LIMIT_BYTES_PER_FRAME, "balão parado alocou $perFrame B por quadro (limite $LIMIT_BYTES_PER_FRAME)")
        } finally { scene.close() }
    }

    private companion object { const val LIMIT_BYTES_PER_FRAME = 4L * 1024 }
}
