package app.chesstier.lesson

/** Lessons shipped with the app, as JSON keyed by lesson id. Each passes [LessonParser]; a test proves it. */
object LessonLibrary {
    val sources: Map<String, String> = mapOf(
        "tatica-garfo" to """
{
  "id": "tatica-garfo",
  "title": "Garfo: um lance, dois ataques",
  "steps": [
    {"type": "explain", "text": "Um garfo acontece quando uma peça ataca duas peças do adversário ao mesmo tempo. Ele só consegue salvar uma."},
    {"type": "show", "fen": "r3k3/8/8/3N4/8/8/8/2R1K3 w - - 0 1", "text": "Seu cavalo está na d5 e a torre branca protege a coluna c. Veja a casa c7: dali o cavalo ameaça o rei e a torre.", "arrows": ["d5c7"]},
    {"type": "ask", "fen": "r3k3/8/8/3N4/8/8/8/2R1K3 w - - 0 1", "prompt": "Mova o cavalo para atacar o rei e a torre ao mesmo tempo.", "expected": ["d5c7"], "hints": ["O cavalo salta em L. Procure uma casa de onde ele alcance o rei preto.", "Vá para c7: dali o cavalo ataca o rei em e8 e a torre em a8."], "feedback": "Isso! O rei precisa sair e a torre fica sem defesa."},
    {"type": "explain", "text": "Quando um cavalo salta, ele ataca casas que nenhuma peça comum vigia. Por isso o garfo de cavalo é tão perigoso."}
  ]
}
""".trimIndent(),
    )

    fun find(id: String): Lesson? = (sources[id]?.let(LessonParser::parse) as? LessonParse.Valid)?.lesson
}
