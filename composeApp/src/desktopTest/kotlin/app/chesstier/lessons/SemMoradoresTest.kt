package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Decisão do Tássio na Mesa de 30/11 (cartão d-andar1-516): "não temos mais esse conceito de moradores, só o mapa de
 * dentro, que agora são as lições com o tutor". Nenhum texto, tela ou retrato de morador pode voltar ao app (#398–#411).
 */
class SemMoradoresTest {
    private val res = File("src/commonMain/composeResources")
    private val kotlinSources = listOf("src/commonMain", "../shared/src/commonMain").map(::File)

    @Test fun noResidentStringsInTheApp() {
        val keys = Regex("""name="(npc_[^"]+)"""").findAll(File(res, "values/strings.xml").readText()).map { it.groupValues[1] }.toList()
        assertTrue(keys.isEmpty(), "strings de morador (npc_*) sobraram: ${keys.size}, ex.: ${keys.take(3)}")
    }

    @Test fun noResidentTypesOrScreensInTheCode() {
        val hits = kotlinSources.flatMap { it.walkTopDown().filter { f -> f.extension == "kt" }.toList() }
            .filter { Regex("""\b(ResidentRoster|ResidentProfile|ResidentBadge|ResidentHeader|LessonMatchScreen)\b""").containsMatchIn(it.readText()) }
            .map { it.name }
        assertTrue(hits.isEmpty(), "restos do conceito de morador em: $hits")
    }
}
