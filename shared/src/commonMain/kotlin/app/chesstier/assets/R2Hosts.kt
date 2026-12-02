package app.chesstier.assets

/**
 * Public R2 hosts of the content bucket. Content moved from bucket chesstier-videos ([LEGACY]) to chesstier-content
 * ([CURRENT]) with the same object keys, so a URL on one host is the same URL on the other.
 * [LEGACY] stays as a fallback for ONE app version (cached manifests, installs still pointing at it); then delete it.
 */
object R2Hosts {
    const val CURRENT = "https://pub-8c0c94397695464aaca3878ae54a5c04.r2.dev"
    const val LEGACY = "https://pub-5c1f24bd7127460f93ad539d4927bad2.r2.dev"

    /** Same object on the legacy host, or null when [url] is not on [CURRENT]. */
    fun legacyOf(url: String): String? = if (url.startsWith("$CURRENT/")) LEGACY + url.removePrefix(CURRENT) else null

    /** A published `assets.json` may still say `"base": LEGACY/`: files are read from [CURRENT] (and fall back to LEGACY by [legacyOf]). */
    fun migrate(base: String): String = if (base.startsWith("$LEGACY/")) CURRENT + base.removePrefix(LEGACY) else base
}
