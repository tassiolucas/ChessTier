package app.chesstier.coach.director

/** Classe de arbitragem de um evento (spec #561, seção 3.3). */
enum class EventClass { A, L, B, C, F }

/**
 * Os eventos que geram fala (spec #561, seção 3.2), com a classe e a prioridade padrão (0–100).
 * Algumas falas mudam de classe ou de prioridade conforme o caso (mate, coroação, troca de damas): a [UtteranceSpec] leva a final.
 */
enum class CommentaryEvent(val eventClass: EventClass, val priority: Int) {
    /** Mate contra o jogador, depois do lance do tutor. */
    A1(EventClass.A, 98),
    /** Ameaça nova do tutor. */
    A2(EventClass.L, 85),
    /** Erro grave do jogador. */
    E1(EventClass.A, 95),
    /** Imprecisão com razão. */
    E2(EventClass.B, 70),
    /** Tática executada pelo jogador. */
    T1(EventClass.B, 80),
    /** Tática disponível (dica) ou mate pronto. */
    T2(EventClass.B, 70),
    /** Tática perdida. */
    T3(EventClass.B, 85),
    /** Tática do tutor (lição, não susto). */
    T4(EventClass.C, 60),
    /** Plano típico ou estrutura. */
    P1(EventClass.C, 55),
    /** Peão passado avança ou coroa. */
    P2(EventClass.C, 60),
    /** Roque. */
    P4(EventClass.C, 45),
    /** Troca. */
    P5(EventClass.C, 40),
    /** Nome da abertura. */
    P6(EventClass.L, 60), // nomear a família ao entrar nela (AC-TUT-06, #740): só o intervalo mínimo, não a janela de rotina
    /** Saiu do livro. */
    P7(EventClass.C, 45),
    /** Fase nova. */
    F1(EventClass.C, 50),
    /** Estado da partida (cruzou 70% ou 30%). */
    F2(EventClass.C, 55),
    /** Virada. */
    F3(EventClass.B, 78),
    /** Gangorra. */
    F4(EventClass.C, 45),
    /** Converter a vantagem. */
    F5(EventClass.C, 50),
    /** Dica de fase depois de um longo silêncio. */
    F6(EventClass.F, 20),
    /** Fim da partida. */
    G1(EventClass.A, 90),
}
