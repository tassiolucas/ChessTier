import java.nio.ByteBuffer
import java.nio.ByteOrder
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
// Motores embutidos no APK (Stockfish e Lc0). As redes (Maia 1100–1900 e NNUE do Stockfish) NÃO vão no pacote:
// baixam do R2 sob demanda (#509, engines/ no assets.json); enquanto isso o app joga com o motor leve embutido.
// Baixados uma vez no build (cache em ~/.gradle/chesstier-engines) e empacotados como
// bibliotecas nativas: o Android só permite executar binários a partir da pasta de libs do app.
// ---------------------------------------------------------------------------
val engineCache = File(gradle.gradleUserHomeDir, "chesstier-engines")
val engineOut = layout.buildDirectory.dir("engines")
// Stockfish sem NNUE embutida (-DNNUE_EMBEDDING_OFF) exige o NDK; sem -PengineNetsOnDemand fica o binário oficial completo.
val engineNetsOnDemand = providers.gradleProperty("engineNetsOnDemand").orNull == "true"
val ndkDir: File? = (System.getenv("ANDROID_NDK_HOME") ?: System.getenv("ANDROID_NDK_ROOT"))?.let(::File)
    ?: File(System.getenv("ANDROID_HOME") ?: "", "ndk").listFiles()?.maxOrNull()

/** End of the ELF (section header table). liblc0.so ships its default 18 MB net gzipped after it; we always pass --weights. */
fun elfEnd(f: File): Long {
    val h = ByteBuffer.wrap(f.inputStream().use { it.readNBytes(64) }).order(ByteOrder.LITTLE_ENDIAN)
    return h.getLong(0x28) + h.getShort(0x3A).toLong() * h.getShort(0x3C).toLong()
}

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
        val lc0Full = File(root, "lc0-full.so")
        copy {
            from(zipTree(lc0Apk)) { include("lib/arm64-v8a/liblc0.so") }
            eachFile { path = lc0Full.name }
            includeEmptyDirs = false
            into(root)
        }
        val lc0Out = File(libs, "liblc0.so")
        val end = elfEnd(lc0Full)
        val trailingGzip = lc0Full.length() > end && lc0Full.inputStream().use { it.skip(end); it.read() == 0x1f && it.read() == 0x8b }
        if (trailingGzip) lc0Full.inputStream().use { i -> lc0Out.outputStream().use { o -> i.readNBytes(end.toInt()).let(o::write) } }
        else lc0Full.copyTo(lc0Out, overwrite = true)
        lc0Full.delete()
        File(root, "assets/maia").deleteRecursively() // Maia nets no longer ship in the package
        File(root, "assets/engines").apply { deleteRecursively(); mkdirs() }
        if (engineNetsOnDemand) {
            val ndk = checkNotNull(ndkDir) { "-PengineNetsOnDemand=true needs the Android NDK (ANDROID_NDK_HOME)" }
            val srcDir = File(engineCache, "stockfish-16.1-src").apply { deleteRecursively() }
            copy { from(tarTree(sfTar)) { include("stockfish/src/**") }; into(srcDir) }
            val bin = File(ndk, "toolchains/llvm/prebuilt/linux-x86_64/bin")
            exec {
                workingDir = File(srcDir, "stockfish/src")
                environment("PATH", "$bin${File.pathSeparator}${System.getenv("PATH")}")
                commandLine("make", "-j4", "all", "ARCH=armv8", "COMP=ndk", "EXTRACXXFLAGS=-DNNUE_EMBEDDING_OFF")
            }
            File(srcDir, "stockfish/src/stockfish").copyTo(File(libs, "libstockfish.so"), overwrite = true)
            File(root, "assets/engines/lean-stockfish").writeText("libstockfish.so built with -DNNUE_EMBEDDING_OFF; nets come from engines/stockfish in assets.json\n")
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
    }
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
//   *ScreenshotTest, *TourTest, package app.chesstier.sim, plus the legacy classes listed below.
// New screen tests must follow the convention (see CLAUDE.md, "Build e testes").
// -PscreenTests=exclude  per-PR CI: logic tests only (default is "all", so a bare run keeps everything)
// -PscreenTests=only     regression workflow: screen tests only
val screenTestPatterns = listOf(
    "*ScreenshotTest", "*TourTest", "app.chesstier.sim.*",
    "app.chesstier.MapScreenTest", "app.chesstier.ThemeTokensTest",
    "app.chesstier.kit.KitGalleryTest", "app.chesstier.match.CoachBubbleTest",
    "app.chesstier.intro.IntroRestoredStateTest",
)

tasks.matching { it.name == "desktopTest" }.configureEach {
    val test = this as Test
    test.maxHeapSize = "1g"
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
