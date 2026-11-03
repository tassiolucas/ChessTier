package app.chesstier.config

/** iOS: Remote Config entra quando o GoogleService-Info.plist estiver no app (#13). */
actual fun platformAppConfig(): AppConfig = LocalAppConfig()
