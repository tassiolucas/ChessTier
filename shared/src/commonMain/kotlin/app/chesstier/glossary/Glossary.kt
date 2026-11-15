package app.chesstier.glossary

import app.chesstier.insight.Concept
import app.chesstier.training.LessonCatalog

/**
 * Verbete do glossário. [term] é a forma de busca (minúscula); as falas do coach marcam
 * `[[termo]]` e a UI abre o verbete com [Glossary.find].
 */
data class GlossaryEntry(
    val term: String,
    /** Título do cartão (com maiúscula inicial). */
    val title: String,
    /** Definição curta, em pt-BR, de no máximo três frases. */
    val definition: String,
    /** Conceito relacionado (selos e árvore de conhecimentos). */
    val concept: Concept? = null,
    /** Outras formas em que o termo aparece nas falas. */
    val aliases: List<String> = emptyList(),
) {
    /** Id da aula relacionada (vazio quando não há aula com esse id no catálogo). */
    val lessonId: String get() = lessonIdIn(LessonCatalog.allIds())

    /** Como [lessonId], contra um catálogo dado: só o id que existe nele é mantido. */
    fun lessonIdIn(knownLessonIds: Set<String>): String = concept?.lesson?.takeIf { it in knownLessonIds }.orEmpty()
}

/** Glossário offline, em código: cada termo do banco de frases e de [Concept.term] tem verbete. */
object Glossary {
    val entries: List<GlossaryEntry> = listOf(
        GlossaryEntry(
            "centro", "Centro",
            "As quatro casas do meio do tabuleiro: d4, e4, d5 e e5. Peças e peões ali controlam mais casas e chegam depressa a qualquer lado.",
            Concept.CONTROLS_CENTER,
        ),
        GlossaryEntry(
            "desenvolver", "Desenvolver",
            "Tirar cavalos e bispos da fila de trás e levá-los a casas ativas. Quanto antes as peças menores entram em jogo, melhor.",
            Concept.DEVELOPS_MINOR,
        ),
        GlossaryEntry(
            "roque", "Roque",
            "Lance especial que põe o rei em segurança e a torre em jogo de uma vez. Só vale se nem o rei nem a torre se mexeram e não há peças entre eles.",
            Concept.CASTLES,
        ),
        GlossaryEntry(
            "dama cedo", "Dama cedo",
            "Sair com a dama logo no começo costuma custar tempo: o adversário a ataca com peças menores enquanto desenvolve. Primeiro cavalos e bispos.",
            Concept.EARLY_QUEEN,
        ),
        GlossaryEntry(
            "tempo", "Tempo",
            "Cada lance é um tempo. Mexer a mesma peça duas vezes na abertura, sem motivo, deixa as outras atrasadas e dá vantagem ao adversário.",
            Concept.SAME_PIECE_TWICE,
        ),
        GlossaryEntry(
            "teoria", "Teoria",
            "Sequências de lances testadas por séculos de partidas. Seguir a teoria na abertura leva a posições equilibradas e conhecidas.",
            Concept.BOOK_OPENING,
        ),
        GlossaryEntry(
            "peça solta", "Peça solta",
            "Peça sem nenhuma defesa: se for atacada, pode ser capturada de graça. Antes de cada lance, confira se alguma peça, sua ou do adversário, está solta.",
            Concept.CAPTURES_HANGING,
            aliases = listOf("peças soltas", "peça pendurada"),
        ),
        GlossaryEntry(
            "garfo", "Garfo",
            "Um único lance que ataca duas ou mais peças ao mesmo tempo. O adversário só consegue salvar uma. Os cavalos são ótimos nisso.",
            Concept.FORK,
        ),
        GlossaryEntry(
            "cravada", "Cravada",
            "Uma peça não pode sair do lugar porque deixaria outra, mais valiosa, exposta atrás dela. Se a de trás é o rei, a cravada é absoluta.",
            Concept.PIN,
        ),
        GlossaryEntry(
            "espeto", "Espeto",
            "O contrário da cravada: a peça valiosa é atacada primeiro e, quando sai do caminho, deixa outra atrás dela cair.",
            Concept.SKEWER,
        ),
        GlossaryEntry(
            "ataque descoberto", "Ataque descoberto",
            "Mover uma peça para abrir a linha de outra, que passa a atacar. Se a peça que andou também ameaça algo, são dois ataques num lance só.",
            Concept.DISCOVERED_ATTACK,
        ),
        GlossaryEntry(
            "xeque", "Xeque",
            "Ataque direto ao rei. É preciso sair dele no mesmo lance: mover o rei, capturar quem dá o xeque ou pôr uma peça no meio.",
            Concept.CHECK,
        ),
        GlossaryEntry(
            "xeque-mate", "Xeque-mate",
            "Xeque sem defesa possível: o rei não escapa, ninguém captura o atacante e nenhuma peça se interpõe. A partida termina.",
            Concept.CHECKMATE,
            aliases = listOf("mate"),
        ),
        GlossaryEntry(
            "ameaça de mate", "Ameaça de mate",
            "Lance que, se não for respondido, dá xeque-mate no próximo. Quem sofre a ameaça precisa se defender na hora.",
            Concept.MATE_THREAT,
        ),
        GlossaryEntry(
            "peões dobrados", "Peões dobrados",
            "Dois peões do mesmo lado na mesma coluna. Costumam ser fracos: um não protege o outro e a estrutura perde mobilidade.",
            Concept.DOUBLED_PAWN_CREATED,
            aliases = listOf("dobrados", "peão dobrado"),
        ),
        GlossaryEntry(
            "peão passado", "Peão passado",
            "Peão sem peões adversários à frente, na sua coluna e nas vizinhas. Nenhum peão o para, por isso ele vale ouro nos finais.",
            Concept.PASSED_PAWN_PUSH,
        ),
        GlossaryEntry(
            "rei ativo", "Rei ativo",
            "No final, com poucas peças, o rei deixa de correr perigo e vira peça de ataque. Leve-o ao centro e perto dos peões.",
            Concept.KING_ACTIVATION,
        ),
        GlossaryEntry(
            "coluna aberta", "Coluna aberta",
            "Coluna sem nenhum peão. As torres adoram: dali chegam ao campo adversário e criam pressão.",
            Concept.ROOK_OPEN_FILE,
        ),
        GlossaryEntry(
            "posto avançado", "Posto avançado",
            "Casa no campo adversário que nenhum peão inimigo consegue atacar e que um peão seu protege. Um cavalo ali é difícil de tirar.",
            Concept.KNIGHT_OUTPOST,
        ),
        GlossaryEntry(
            "coluna semiaberta", "Coluna semiaberta",
            "Coluna onde você não tem peão, mas o adversário tem. Uma torre ali pressiona esse peão e prepara o ataque.",
            Concept.SEMI_OPEN_FILE,
        ),
        GlossaryEntry(
            "par de bispos", "Par de bispos",
            "Ter os dois bispos, um de cada cor de casa. Em posições abertas eles cobrem o tabuleiro todo e costumam valer mais que um cavalo.",
            Concept.BISHOP_PAIR_GAINED,
        ),
        GlossaryEntry(
            "torre na sétima", "Torre na sétima",
            "Torre na fileira onde os peões do adversário começam (a sétima, do seu ponto de vista). Ali ela ataca os peões que ainda estão em casa e prende o rei.",
            Concept.ROOK_ON_SEVENTH,
        ),
        GlossaryEntry(
            "oposição", "Oposição",
            "Os reis frente a frente, na mesma coluna ou fileira, com uma casa no meio. Em final só de reis e peões, quem precisa mover o rei cede espaço ao outro, por isso tomar a oposição ajuda muito.",
            Concept.OPPOSITION,
        ),
        GlossaryEntry(
            "regra do quadrado", "Regra do quadrado",
            "Imagine um quadrado cujo lado vai do peão até a última fileira. Em um final de rei e peão contra rei, se o rei adversário, na vez dele, não consegue entrar nesse quadrado, o peão promove sozinho.",
            Concept.SQUARE_RULE,
        ),
        GlossaryEntry(
            "rei na frente do peão", "Rei na frente do peão",
            "Rei uma ou duas fileiras à frente do próprio peão, na mesma coluna ou numa vizinha. Dali ele abre caminho e atrapalha o rei adversário. Com peão de torre (coluna a ou h), isso não basta.",
            Concept.KING_IN_FRONT_OF_PAWN,
        ),
        GlossaryEntry(
            "peão de torre", "Peão de torre",
            "Peão da coluna a ou h. Num final só de rei e peão, se o rei de quem defende chega ao canto, na casa de coroação do peão, a partida empata.",
            Concept.ROOK_PAWN_DRAW,
        ),
        GlossaryEntry(
            "posição de Lucena", "Posição de Lucena",
            "Final de torre e peão clássico: peão na sétima, rei na frente dele e o rei adversário afastado por pelo menos uma coluna. A técnica da ponte, com a torre na quarta fileira, protege o rei dos xeques e ganha.",
            Concept.LUCENA_BRIDGE,
        ),
        GlossaryEntry(
            "defesa de Philidor", "Defesa de Philidor",
            "Defesa clássica de torre contra torre e peão: a torre fica na terceira fileira de quem defende e o rei, na última, na frente do peão. É o caminho para buscar o empate.",
            Concept.PHILIDOR_DEFENSE,
        ),
        GlossaryEntry(
            "peão isolado", "Peão isolado",
            "Peão sem nenhum peão amigo nas colunas vizinhas. Nenhum peão o protege; só as peças podem defendê-lo, então ele vira alvo.",
            Concept.ISOLATES_ENEMY_PAWN,
        ),
        GlossaryEntry(
            "rei exposto", "Rei exposto",
            "Rei com poucos peões na frente. Sem esse escudo, as peças inimigas chegam perto dele com facilidade.",
            Concept.KING_SHIELD_BROKEN,
        ),
        GlossaryEntry(
            "casa fraca", "Casa fraca",
            "Casa do campo adversário que nenhum peão dele consegue mais atacar. Uma peça sua ali, perto do rei dele, vira perigo.",
            Concept.HOLE_NEAR_KING,
        ),
        GlossaryEntry(
            "trocar peças", "Trocar peças",
            "Quando você está na frente em material, trocar peças ajuda: com menos peças, a vantagem pesa mais e o adversário tem menos recursos.",
            Concept.TRADES_WHEN_AHEAD,
        ),
    )

    private val index: Map<String, GlossaryEntry> =
        entries.flatMap { e -> (listOf(e.term) + e.aliases).map { normalize(it) to e } }.toMap()

    fun normalize(term: String): String = term.trim().lowercase()

    /** Verbete de um termo como aparece na fala (qualquer caixa), ou null. */
    fun find(term: String): GlossaryEntry? = index[normalize(term)]

    /** Verbete do conceito (pelo [Concept.term]). */
    fun forConcept(concept: Concept): GlossaryEntry? = find(concept.term)
}
