package app.chesstier.ui.academy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyStore

/** Where an area writes its "Continuar de onde parou" point: the area decides which items it accepts. */
class ResumeTarget(val area: AcademyArea, val store: AcademyStore) {
    fun record(itemId: String, title: String, detail: String) = store.record(area, itemId, title, detail)
}

/** Meio de jogo's resume target, provided by App (null in isolated previews). */
val LocalMiddlegameResume = staticCompositionLocalOf<ResumeTarget?> { null }

/** Records [itemId] as the resume point while the item is on screen; [itemId] null records nothing. */
@Composable
fun RecordResume(target: ResumeTarget?, itemId: String?, title: String, detail: String) {
    LaunchedEffect(target, itemId, title, detail) { if (itemId != null) target?.record(itemId, title, detail) }
}
// prova do gate de prints (sem efeito)
