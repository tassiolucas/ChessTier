package app.chesstier.data

actual class FirebaseProgressRepository actual constructor(
    @Suppress("UNUSED_PARAMETER") userId: String,
) : ProgressRepository by InMemoryProgressRepository()
