package app.chesstier.academy

import androidx.compose.runtime.Composable
import app.chesstier.resources.*
import org.jetbrains.compose.resources.stringResource

/** "Sarah · 0–400" for an unlocked tutor, "??? · 400–800" otherwise. Only Sarah has a name so far (#412). */
@Composable
fun tutorBandLabel(band: TutorBand, unlocked: Set<Int> = setOf(1)): String {
    val name = if (band.floor == 1 && band.floor in unlocked) stringResource(Res.string.academy_tutor_sarah) else stringResource(Res.string.academy_tutor_unknown)
    return stringResource(Res.string.academy_tutor_band, name, band.minElo, band.maxElo)
}
