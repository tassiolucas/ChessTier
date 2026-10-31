package app.chesster.data

actual class FirebaseProgressRepository actual constructor(userId: String) : ProgressRepository by InMemoryProgressRepository()
