package app.chesstier.data

import kotlinx.serialization.Serializable

/** Nome que o perfil usava antes de existir "sem nome": perfis salvos ainda o trazem e valem como sem nome. */
const val LEGACY_DEFAULT_NAME = "Jogador"

/** Nome para tratar o jogador, ou "" quando não há: vazio, só espaços ou o [LEGACY_DEFAULT_NAME] antigo valem como sem nome. */
fun effectiveName(name: String): String =
    name.trim().takeUnless { it.isEmpty() || it.equals(LEGACY_DEFAULT_NAME, ignoreCase = true) }.orEmpty()

/** Coach de quem cria o perfil agora. */
const val NEW_PROFILE_COACH_ID = "sarah"

/** Coach de perfis salvos sem o campo `coachId` (quem nunca escolheu um coach): migram para a Sarah, a primeira tutora (#548, #629, #643). */
const val LEGACY_COACH_ID = NEW_PROFILE_COACH_ID

/** Coaches cancelados pelo Dono em 25/12/2026 (#88, #89, #99): quem os tinha salvos abre com a Sarah. */
val REMOVED_COACH_IDS = setOf("lia", "phael")

/** O id que vale hoje: os cancelados viram [NEW_PROFILE_COACH_ID]; os demais passam como estão. */
fun canonicalCoachId(id: String): String = if (id in REMOVED_COACH_IDS) NEW_PROFILE_COACH_ID else id

@Serializable
data class PlayerProfile(
    /** Vazio = sem nome cadastrado (o coach não usa vocativo). */
    val name: String = "",
    /** Starts at 0 (#367), below the first tutor; capped by the current tutor's ceiling. */
    val estimatedRating: Int = 0,
    val engineElo: Int = 1500,
    val engineKind: String = "HUMAN_MAIA",
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val recurringMistakes: List<String> = emptyList(),
    /** Estilo visual do tabuleiro/peças (id de ChessStyles no app). */
    val boardStyle: String = "jornal",
    /** Personagem que treina o jogador (id de CoachCharacters no app). Perfil novo começa no [NEW_PROFILE_COACH_ID]. */
    val coachId: String = NEW_PROFILE_COACH_ID,
    /** true = coach sem voz (botão de mudo no menu). */
    val voiceMuted: Boolean = false,
    /** Momento de ensino após erro: "always", "blunders" ou "never" (TeachMode). */
    val teachMode: String = "always",
    /** Frequência das falas do coach: "auto", "few", "normal" ou "many" (CoachFrequency). */
    val coachFrequency: String = "auto",
    /** Retry after a mistake (#63): good move found with no hint / after at least one hint. */
    val retriesFoundAlone: Int = 0,
    val retriesFoundWithHint: Int = 0,
    /** Acessibilidade: true = o balão mostra a fala inteira de uma vez, sem revelar palavra a palavra com a voz. */
    val showFullTextAtOnce: Boolean = false,
)

@Serializable
data class GameRecord(
    val id: String = "",
    val playedAt: String = "",
    val result: String = "",
    val pgn: String = "",
    val userColor: String = "white",
    val engineElo: Int = 1500,
    val analysisJson: String = "{}",
    /** Resumo do coach no fim da partida (#17). */
    val summary: String = "",
    /** Lances-chave para rever a partida (#17). */
    val keyMoments: List<app.chesstier.review.KeyMoment> = emptyList(),
    /** Journey opponent (Roster id) of the game; null in games saved before #143 or played outside the journey. */
    val opponentId: String? = null,
    /** AC-JOG-12: partida livre (sem tutor); a revisão dela também é sem tutor. Partidas salvas antes valem false. */
    val free: Boolean = false,
    /** #834: false = o motor não analisou a partida; sem lances-chave isso é "análise indisponível", nunca "partida limpa". Salvas antes valem true. */
    val analysisAvailable: Boolean = true,
    /** AC-PAR-05 (#177): motivo do fim ("tempo esgotado", "xeque-mate"...); null em partidas salvas antes ou sem motivo. */
    val endReason: String? = null,
    /** AC-PAR-06: how the game was played (a `MatchKind.key`: "free", "lesson", "challenge", "proof", "journey"); null in games saved before the history. */
    val mode: String? = null,
    /** AC-PAR-06: number (1-based) of the tutor lesson this game was, when [mode] is "lesson". */
    val lessonNumber: Int? = null,
    /** AC-PAR-07: start position when the game did not begin at the initial one (lesson games from a middlegame); null = the initial position. */
    val startFen: String? = null,
)
