package app.chesstier.data

/**
 * Android: dependências GitLive Firebase já incluídas.
 * Inicialize FirebaseApp no Application antes de usar esta classe.
 * MVP delega ao repositório em memória até Auth + regras Firestore estarem ativas.
 */
actual class FirebaseProgressRepository actual constructor(
    @Suppress("UNUSED_PARAMETER") userId: String,
) : ProgressRepository by InMemoryProgressRepository()
