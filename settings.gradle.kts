rootProject.name = "ChessTier"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

// ---------------------------------------------------------------------------
// Gradle remote build cache (chesstier-gradle-cache on SpaceCloud).
//
// - URL comes from GRADLE_REMOTE_CACHE_URL, e.g. http://chesstier-gradle-cache:5071/cache/
//   (a missing trailing slash is added). Without the variable nothing changes.
// - Everybody reads anonymously. Push happens ONLY when both GRADLE_CACHE_USER and
//   GRADLE_CACHE_PASSWORD are set. The repository must hand these two to jobs of the main
//   branch only, through a protected GitHub environment secret; never to PR or fork jobs
//   and never to devboxes.
// - If the service is down, Gradle warns and disables the remote cache for that build;
//   the build does not fail.
// - Also needs `org.gradle.caching=true` in gradle.properties (or --build-cache).
// ---------------------------------------------------------------------------
fun envOrNull(name: String): String? =
    providers.environmentVariable(name).orNull?.trim()?.takeIf { it.isNotEmpty() }

val remoteCacheUrl: String? = envOrNull("GRADLE_REMOTE_CACHE_URL")?.let { if (it.endsWith("/")) it else "$it/" }
val cacheUser: String? = envOrNull("GRADLE_CACHE_USER")
val cachePassword: String? = envOrNull("GRADLE_CACHE_PASSWORD")

// Cache local numa pasta que o CI escolhe (GRADLE_LOCAL_CACHE_DIR): o job `build` compila uma vez, empacota a pasta
// como artefato do run e os demais jobs do mesmo SHA a restauram, então as tarefas compile* saem FROM-CACHE.
val localCacheDir: String? = envOrNull("GRADLE_LOCAL_CACHE_DIR")

buildCache {
    if (localCacheDir != null) {
        local {
            directory = file(localCacheDir)
        }
    }
    if (remoteCacheUrl != null) {
        remote<HttpBuildCache> {
            url = uri(remoteCacheUrl)
            isAllowInsecureProtocol = true // plain HTTP on the private spacecloud-net network
            if (cacheUser != null && cachePassword != null) {
                isPush = true
                credentials {
                    username = cacheUser
                    password = cachePassword
                }
            } else {
                isPush = false
            }
        }
    }
}

include(":shared")
include(":composeApp")
