package app.chesstier.academy.endgames

/** Our own catalog of endings (ideas and positions written by us). */
object EndgameCatalog {
    val lessons: List<EndgameLesson> = emptyList()

    fun byId(id: String): EndgameLesson? = lessons.firstOrNull { it.id == id }

    fun inGroup(group: EndgameGroup): List<EndgameLesson> = lessons.filter { it.group == group }
}
