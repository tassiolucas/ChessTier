package app.chesstier.coach.writer

import app.chesstier.analysis.OpeningIdeas
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext

/** Skeleton: still says nothing about the family's idea. */
class OpeningIdeaWriter(
    private val delegate: CoachWriter,
    private val ideas: () -> OpeningIdeas?,
) : CoachWriter {
    override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = delegate.write(spec, ctx)
}
