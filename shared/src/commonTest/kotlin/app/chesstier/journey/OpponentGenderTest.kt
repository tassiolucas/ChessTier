package app.chesstier.journey

import kotlin.test.Test
import kotlin.test.assertEquals

class OpponentGenderTest {
    private fun gender(id: String) = Roster.byId(id)!!.feminine

    @Test
    fun floorOneCoachIsFeminine() = assertEquals(true, gender("sarah"))

    @Test
    fun maleOpponentsAreMasculine() {
        for (id in listOf("raffi", "roberto", "vitor", "igor", "raphael", "fabiano")) assertEquals(false, gender(id), id)
    }

    @Test
    fun femaleOpponentsAreFeminine() {
        for (id in listOf("sarah", "carol", "lygia", "kamila", "laura")) assertEquals(true, gender(id), id)
    }
}
