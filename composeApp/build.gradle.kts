import java.util.Base64
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

// Firebase (#13): o plugin só entra quando composeApp/google-services.json existe
// (local ou decodificado do secret GOOGLE_SERVICES_JSON no CI). Sem ele, o app roda local.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.lifecycle("ChessTier: google-services.json ausente, build sem Firebase.")
}

kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_11)
                }
            }
        }
    }
    // Alvo desktop: roda o app com o simulador no PC e gera capturas das telas.
    jvm("desktop")

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.kotlinx.coroutines.core)
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
                @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
            }
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.runtime.ktx)
            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.ui)
        }
    }
}

compose.resources {
    packageOfResClass = "app.chesstier.resources"
    generateResClass = always
}

compose.desktop {
    application {
        mainClass = "app.chesstier.MainKt"
    }
}

// ---------------------------------------------------------------------------
// Motores embutidos no APK (Stockfish, Lc0 e pesos Maia 1100–1900).
// Baixados uma vez no build (cache em ~/.gradle/chesstier-engines) e empacotados como
// bibliotecas nativas: o Android só permite executar binários a partir da pasta de libs do app.
// ---------------------------------------------------------------------------
val engineCache = File(gradle.gradleUserHomeDir, "chesstier-engines")
val engineOut = layout.buildDirectory.dir("engines")
val maiaBins = (1100..1900 step 100).toList()

fun download(url: String, target: File) {
    if (target.exists() && target.length() > 0) return
    target.parentFile.mkdirs()
    val tmp = File(target.path + ".part")
    logger.lifecycle("Baixando $url")
    uri(url).toURL().openStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
    tmp.renameTo(target)
}

val prepareEngines by tasks.registering {
    description = "Baixa Stockfish, Lc0 e Maia e prepara jniLibs/assets."
    val out = engineOut
    outputs.dir(out)
    doLast {
        val root = out.get().asFile
        val sfTar = File(engineCache, "stockfish-16.1-android-armv8.tar")
        val lc0Apk = File(engineCache, "lc0-v0.32.1-android.apk")
        download("https://github.com/official-stockfish/Stockfish/releases/download/sf_16.1/stockfish-android-armv8.tar", sfTar)
        download("https://github.com/LeelaChessZero/lc0/releases/download/v0.32.1/lc0-v0.32.1-android.apk", lc0Apk)
        val libs = File(root, "jniLibs/arm64-v8a").apply { mkdirs() }
        copy {
            from(tarTree(sfTar)) { include("**/stockfish-android-armv8") }
            eachFile { path = "libstockfish.so" }
            includeEmptyDirs = false
            into(libs)
        }
        copy {
            from(zipTree(lc0Apk)) { include("lib/arm64-v8a/liblc0.so") }
            eachFile { path = "liblc0.so" }
            includeEmptyDirs = false
            into(libs)
        }
        val maiaDir = File(root, "assets/maia").apply { mkdirs() }
        for (bin in maiaBins) {
            val cached = File(engineCache, "maia-$bin.pb.gz")
            download("https://github.com/CSSLab/maia-chess/releases/download/v1.0/maia-$bin.pb.gz", cached)
            cached.copyTo(File(maiaDir, cached.name), overwrite = true)
        }
    }
}

tasks.matching { it.name.startsWith("merge") && (it.name.endsWith("JniLibFolders") || it.name.endsWith("Assets")) }
    .configureEach { dependsOn(prepareEngines) }
tasks.matching { it.name.startsWith("generate") && it.name.endsWith("Assets") }
    .configureEach { dependsOn(prepareEngines) }
// Lint tasks read the jniLibs/assets produced by prepareEngines: declare the dependency.
tasks.matching { it.name.startsWith("lint") || it.name.contains("Lint") }
    .configureEach { dependsOn(prepareEngines) }
// O lint (vital/analyze/report) lê jniLibs/assets gerados por prepareEngines: declara a dependência.
tasks.matching { it.name.startsWith("lint") }
    .configureEach { dependsOn(prepareEngines) }

android {
    sourceSets["main"].jniLibs.srcDir(engineOut.map { it.dir("jniLibs") })
    sourceSets["main"].assets.srcDir(engineOut.map { it.dir("assets") })
    packaging {
        // Extrai as "libs" para nativeLibraryDir, onde a execução é permitida.
        jniLibs.useLegacyPackaging = true
    }
}

// Release signing (upload key) comes only from the environment. With none of the variables set,
// release stays unsigned and local builds work; with only some set, fail fast.
class ReleaseSigning(val storeFile: File, val storePassword: String, val keyAlias: String, val keyPassword: String)

val releaseSigning: ReleaseSigning? = run {
    val names = listOf("ANDROID_KEYSTORE_BASE64", "ANDROID_KEYSTORE_PASSWORD", "ANDROID_KEY_ALIAS", "ANDROID_KEY_PASSWORD")
    val values = names.associateWith { System.getenv(it)?.takeIf { v -> v.isNotBlank() } }
    if (values.values.all { it == null }) return@run null
    val missing = values.filterValues { it == null }.keys
    require(missing.isEmpty()) { "Release signing is incomplete, missing env: ${missing.joinToString()}" }
    val keystore = layout.buildDirectory.file("signing/upload.jks").get().asFile
    keystore.parentFile.mkdirs()
    keystore.writeBytes(Base64.getMimeDecoder().decode(values.getValue("ANDROID_KEYSTORE_BASE64")))
    ReleaseSigning(
        keystore,
        values.getValue("ANDROID_KEYSTORE_PASSWORD")!!,
        values.getValue("ANDROID_KEY_ALIAS")!!,
        values.getValue("ANDROID_KEY_PASSWORD")!!,
    )
}

// Prints the resolved release config (never the secrets); used by scripts/ci/test-release-config.sh.
tasks.register("printReleaseConfig") {
    val code = android.defaultConfig.versionCode
    val name = android.defaultConfig.versionName
    val signed = releaseSigning != null
    doLast { println("RELEASE_CONFIG versionCode=$code versionName=$name signed=$signed") }
}

android {
    namespace = "app.chesstier"
    compileSdk = 36

    defaultConfig {
        applicationId = "chesstier.app"
        minSdk = 26
        targetSdk = 36
        // CI sets these (see scripts/ci/play-version.sh); local builds keep the defaults.
        versionCode = System.getenv("ANDROID_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("ANDROID_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "0.1.0"
        // Os motores embutidos são só arm64 (praticamente todos os celulares atuais).
        ndk { abiFilters += "arm64-v8a" }
        // Base URL of the coach voice pack (public R2 host, same as KtorAssetSource.MANIFEST_URL; no trailing slash).
        // Default = the public host, so no -P is needed. -PvoiceBaseUrl=... / VOICE_BASE_URL override it; an explicit
        // empty value turns the voice off (text only). Nothing secret goes here.
        val voiceBaseUrl = (project.findProperty("voiceBaseUrl") as String? ?: System.getenv("VOICE_BASE_URL") ?: "https://pub-5c1f24bd7127460f93ad539d4927bad2.r2.dev").trim().trimEnd('/')
        require(voiceBaseUrl.isEmpty() || Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?(/[A-Za-z0-9._~/-]*)?").matches(voiceBaseUrl)) { "voiceBaseUrl must be an https URL" }
        buildConfigField("String", "VOICE_BASE_URL", "\"$voiceBaseUrl\"")
    }
    buildFeatures { buildConfig = true }
    if (releaseSigning != null) {
        signingConfigs.create("release") {
            storeFile = releaseSigning.storeFile
            storePassword = releaseSigning.storePassword
            keyAlias = releaseSigning.keyAlias
            keyPassword = releaseSigning.keyPassword
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // Exigido pelo Remote Config (GitLive firebase-config).
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    "coreLibraryDesugaring"("com.android.tools:desugar_jdk_libs:2.1.3")
}

// Heap limitado: o container e o runner do CI têm pouca memória e o Skia dos prints usa memória nativa à parte.
// Screen tests (screenshots, app tour, heavy simulator scenarios) are told apart by a stable naming convention:
//   *ScreenshotTest, *TourTest, *HeavyTest (cold loads of the big packs), package app.chesstier.sim,
//   plus the legacy classes listed below.
// New screen tests must follow the convention (see CLAUDE.md, "Build e testes").
// -PscreenTests=exclude  per-PR CI: logic tests only (default is "all", so a bare run keeps everything)
// -PscreenTests=only     regression workflow: screen tests only
val screenTestPatterns = listOf(
    "*ScreenshotTest", "*TourTest", "*HeavyTest", "app.chesstier.sim.*",
    "app.chesstier.MapScreenTest", "app.chesstier.ThemeTokensTest",
    "app.chesstier.kit.KitGalleryTest", "app.chesstier.match.CoachBubbleTest",
    "app.chesstier.intro.IntroRestoredStateTest",
)

val printsGallery = tasks.register<Exec>("printsGallery") {
    description = "Builds build/reports/prints/index.html from the print gate results."
    onlyIf { layout.buildDirectory.dir("reports/prints/data").get().asFile.isDirectory }
    isIgnoreExitValue = true
    commandLine("python3", "-I", rootProject.file("scripts/qa/prints-gallery.py").path, layout.buildDirectory.dir("reports/prints").get().asFile.path)
}

tasks.matching { it.name == "desktopTest" }.configureEach {
    val test = this as Test
    test.maxHeapSize = "1g"
    // Print gate (app.chesstier.gate): -PupdateGoldens regrava as goldens de propósito, -PbaselineKnown regrava os defeitos aceitos.
    test.systemProperty("prints.update", providers.gradleProperty("updateGoldens").isPresent.toString())
    test.systemProperty("prints.baseline", providers.gradleProperty("baselineKnown").isPresent.toString())
    // O gate lê PRINTS_ONLY/PRINTS_VP do ambiente: sem declarar como input, mudar o filtro deixava a task UP-TO-DATE/FROM-CACHE
    // e o "verde" era de outra rodada (#682). As goldens também são input. E como a galeria (build/reports/prints) não é output
    // declarado, uma rodada que inclui o gate nunca é reaproveitada: sempre renderiza de verdade.
    test.inputs.property("prints.only", providers.environmentVariable("PRINTS_ONLY").orElse(""))
    test.inputs.property("prints.vp", providers.environmentVariable("PRINTS_VP").orElse(""))
    test.inputs.dir("src/desktopTest/goldens").withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("printGoldens")
    if (providers.gradleProperty("screenTests").getOrElse("all") != "exclude") {
        test.outputs.cacheIf { false }
        test.outputs.upToDateWhen { false }
    }
    // The gallery (build/reports/prints/index.html) is built from what the gate wrote, pass or fail.
    test.finalizedBy(printsGallery)
    // The CI log shows why a test failed (message and cause), not only the exception class.
    test.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    when (val mode = providers.gradleProperty("screenTests").getOrElse("all")) {
        "exclude" -> screenTestPatterns.forEach { test.filter.excludeTestsMatching(it) }
        "only" -> screenTestPatterns.forEach { test.filter.includeTestsMatching(it) }
        "all" -> Unit
        else -> error("screenTests must be all|only|exclude, got '$mode'")
    }
    // A shard of the suite: -PshardIndex=0 -PshardCount=3 (regression workflow), split by test class file.
    val shardCount = providers.gradleProperty("shardCount").map(String::toInt).getOrElse(1)
    val shardIndex = providers.gradleProperty("shardIndex").map(String::toInt).getOrElse(0)
    if (shardCount > 1) {
        test.filter.isFailOnNoMatchingTests = false
        test.exclude { details ->
            !details.isDirectory && Math.floorMod(details.path.hashCode(), shardCount) != shardIndex
        }
    }
}
