package app.chesstier.endgame

import io.ktor.client.HttpClient

/** The tablebase the app asks by default: Lichess Syzygy over the network, with answers cached. */
fun defaultEndgameOracle(): EndgameOracle = CachedEndgameOracle(LichessTablebaseOracle(KtorTablebaseSource(HttpClient())))
