package app.chesstier.config

/** Desktop e testes: sem Firebase. */
actual fun platformAppConfig(): AppConfig = LocalAppConfig()
