package app.chesstier.data

/**
 * Implementação Firestore (GitLive Firebase KMP).
 * Requer `google-services.json` / `GoogleService-Info.plist` e regras de segurança.
 *
 * Estrutura:
 * users/{uid}/profile
 * users/{uid}/games/{gameId}
 * users/{uid}/notes/{noteId}
 */
expect class FirebaseProgressRepository(userId: String) : ProgressRepository
