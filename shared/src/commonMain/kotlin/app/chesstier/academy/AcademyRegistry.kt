package app.chesstier.academy

import app.chesstier.data.KeyValueStore

/**
 * The only place an area is plugged into the Academia: add its [AcademyArea] to the list
 * (`app.chesstier.academy.<area>`) and its screen to `AcademyAreaScreens` in composeApp.
 * Areas keep their own progress in [store] under keys prefixed `academy_<area>_`.
 */
fun registeredAcademyAreas(store: KeyValueStore): List<AcademyArea> = listOf(app.chesstier.academy.endgames.EndgamesArea(store))
