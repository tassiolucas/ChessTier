package app.chesstier.academy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.resources.*
import org.jetbrains.compose.resources.stringResource

/** The player's journey, so the Academia can reveal tutors (name) and insignias only when earned (#412). */
val LocalJourney = staticCompositionLocalOf { JourneyProgress() }

/** Name of the tutor of [band] once reachable, "???" before that. */
@Composable
fun tutorName(band: TutorBand, journey: JourneyProgress = LocalJourney.current): String =
    if (band.floor in TutorBands.unlockedFloors(journey)) Roster.forFloor(band.floor)?.name ?: stringResource(Res.string.academy_tutor_unknown)
    else stringResource(Res.string.academy_tutor_unknown)

/** "Sarah · 0–400" for a reachable tutor, "??? · 400–800" otherwise. */
@Composable
fun tutorBandLabel(band: TutorBand, journey: JourneyProgress = LocalJourney.current): String =
    stringResource(Res.string.academy_tutor_band, tutorName(band, journey), band.minElo, band.maxElo)

/** "Elo 1000–2000": the span of content that used to be tagged N1..N4. */
@Composable
fun eloSpanText(span: EloSpan): String = stringResource(Res.string.academy_openings_band, span.min, span.max)
