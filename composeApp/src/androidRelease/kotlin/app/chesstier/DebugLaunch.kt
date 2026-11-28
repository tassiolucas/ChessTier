package app.chesstier

import android.content.Context
import android.content.Intent
import app.chesstier.navigation.LaunchRequest

/** Release: scripted launches do not exist. */
@Suppress("UNUSED_PARAMETER")
internal fun debugLaunchFrom(intent: Intent?): LaunchRequest? = null

/** Release: nothing is ever seeded. */
@Suppress("UNUSED_PARAMETER")
internal fun debugSeedFrom(context: Context, intent: Intent?) = Unit
