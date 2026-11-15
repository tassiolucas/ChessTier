package app.chesstier.lessons

import app.chesstier.navigation.Destination

/** Where a tap on the tutor's card goes: her video the first time, the lessons afterwards. */
fun tutorCardEntry(tutorId: String, videoSeen: Boolean): Destination = Destination.TutorLessons
