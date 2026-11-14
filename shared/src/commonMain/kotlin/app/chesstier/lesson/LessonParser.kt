package app.chesstier.lesson

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.knowledge.KnowledgeTree
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

private class Bad(message: String) : Exception(message)

/** Boundary: turns lesson JSON into a [Lesson] or says why not. Never throws. */
object LessonParser {
    private val PRACTICE_COUNT = 3..5

    fun parse(json: String): LessonParse = try {
        val root = Json.parseToJsonElement(json) as? JsonObject ?: throw Bad("lesson must be a JSON object")
        LessonParse.Valid(lesson(root))
    } catch (e: Bad) {
        LessonParse.Invalid(e.message.orEmpty())
    } catch (e: IllegalArgumentException) {
        LessonParse.Invalid("not valid JSON: ${e.message}")
    }

    private fun lesson(o: JsonObject): Lesson {
        val id = o.text("id")
        if (KnowledgeTree.nodes.none { it.introLessonId == id }) throw Bad("id '$id' is not the intro lesson of any knowledge node")
        val raw = (o["steps"] as? JsonArray)?.takeIf { it.isNotEmpty() } ?: throw Bad("steps must be a non-empty array")
        val steps = raw.map { step(it as? JsonObject ?: throw Bad("each step must be an object")) }
        if (steps.dropLast(1).any { it is LessonStep.Practice }) throw Bad("practice must be the last step")
        return Lesson(id, o.text("title"), steps)
    }

    private fun step(o: JsonObject): LessonStep = when (val type = o.text("type")) {
        "explain" -> LessonStep.Explain(o.text("text"))
        "show" -> {
            val fen = o.fen()
            LessonStep.Show(fen, o.text("text"), o.list("arrows", required = false).map { move(it, fen, "arrow") })
        }
        "ask" -> {
            val fen = o.fen()
            val expected = o.list("expected").map { move(it, fen, "expected") }
            LessonStep.Ask(fen, o.text("prompt"), expected.toSet(), o.list("hints"), o.text("feedback"))
        }
        "practice" -> {
            val count = (o["count"] as? JsonPrimitive)?.intOrNull
            if (count == null || count !in PRACTICE_COUNT) throw Bad("practice count must be in $PRACTICE_COUNT")
            LessonStep.Practice(o.text("theme"), count)
        }
        else -> throw Bad("unknown step type '$type'")
    }

    /** A UCI move that is legal in [fen]. */
    private fun move(uci: String, fen: String, field: String): Move {
        val move = Move.fromUci(uci) ?: throw Bad("$field '$uci' is not a UCI move")
        if (!ChessGame.fromFen(fen).isLegal(move)) throw Bad("$field '$uci' is not legal in $fen")
        return move
    }

    private fun JsonObject.text(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
            ?: throw Bad("$key must be non-blank text")

    private fun JsonObject.list(key: String, required: Boolean = true): List<String> {
        val array = this[key] as? JsonArray ?: if (required) throw Bad("$key must be an array") else return emptyList()
        val items = array.map { item ->
            (item as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: throw Bad("$key items must be text")
        }
        if (required && items.isEmpty()) throw Bad("$key must not be empty")
        return items
    }

    private fun JsonObject.fen(): String {
        val fen = text("fen")
        val ranks = fen.substringBefore(' ').split('/')
        val wellFormed = ranks.size == 8 && ranks.all { r -> r.sumOf { c -> if (c.isDigit()) c.digitToInt() else 1 } == 8 }
        if (!wellFormed) throw Bad("fen '$fen' is not a board")
        return fen
    }
}
