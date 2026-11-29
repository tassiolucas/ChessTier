package app.chesstier.academy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.resources.*
import org.jetbrains.compose.resources.stringResource

/** The player's journey, so the Academia can reveal insignias only when earned (#412). */
val LocalJourney = staticCompositionLocalOf { JourneyProgress() }

/** "0–400": the Elo band of [band]. The Academia has no character (AC-ACA-04), so the tutor's name never shows here. */
@Composable
fun tutorBandLabel(band: TutorBand): String = stringResource(Res.string.academy_tutor_band, band.minElo, band.maxElo)

/** "Elo 1000–2000": the span of content that used to be tagged N1..N4. */
@Composable
fun eloSpanText(span: EloSpan): String = stringResource(Res.string.academy_openings_band, span.min, span.max)
