import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.concurrent.atomic.AtomicReference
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
                implementation(libs.kotlinx.coroutines.test)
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
// Stockfish sem NNUE embutida (-DNNUE_EMBEDDING_OFF) exige o NDK. Padrão (AC-REL-11, peso-do-app.md): ligado quando há NDK, para a rede
// de 65 MB ficar no R2 e não no APK; -PengineNetsOnDemand=false força o binário oficial completo, =true exige o NDK.
val ndkDir: File? = (System.getenv("ANDROID_NDK_HOME") ?: System.getenv("ANDROID_NDK_ROOT"))?.let(::File)?.takeIf { it.isDirectory }
    ?: File(System.getenv("ANDROID_HOME") ?: "", "ndk").listFiles()?.maxOrNull()
val engineNetsOnDemand = providers.gradleProperty("engineNetsOnDemand").orNull?.let { it == "true" } ?: (ndkDir != null)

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
    // Sem isto a task fica UP-TO-DATE ao trocar a flag e o AAB sairia com o Stockfish do build anterior.
    inputs.property("engineNetsOnDemand", engineNetsOnDemand)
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

// ---------------------------------------------------------------------------
// Pacote inicial de voz dentro do APK (assets/voz-inicial): as falas das primeiras telas (famílias em voice-seed-families.txt)
// nunca dependem de rede. Baixadas da R2 uma vez no build (cache em ~/.gradle/chesstier-voice-seed, por hash do clipe) e conferidas
// contra o tamanho do manifest; sem rede no build, usa o cache. O MP3 não entra no Git (como os motores). Sem voiceBaseUrl, sem pacote.
// ---------------------------------------------------------------------------
// Base URL of the coach voice pack (public R2 host, same as KtorAssetSource.MANIFEST_URL; no trailing slash).
// Default = the public host, so no -P is needed. -PvoiceBaseUrl=... / VOICE_BASE_URL override it; an explicit
// empty value turns the voice off (text only). Nothing secret goes here.
val voiceBaseUrl = (project.findProperty("voiceBaseUrl") as String? ?: System.getenv("VOICE_BASE_URL") ?: "https://pub-8c0c94397695464aaca3878ae54a5c04.r2.dev").trim().trimEnd('/')
require(voiceBaseUrl.isEmpty() || Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?(/[A-Za-z0-9._~/-]*)?").matches(voiceBaseUrl)) { "voiceBaseUrl must be an https URL" }
val voiceSeedCoach = "sarah"
val voiceSeedVersion = 2 // = SARAH_VOICE_VERSION (shared/.../VoicePack.kt); SarahVoiceVersionTest confere
val voiceSeedCache = File(gradle.gradleUserHomeDir, "chesstier-voice-seed")
val voiceSeedOut = layout.buildDirectory.dir("voice-seed")
val voiceSeedFamilies = file("voice-seed-families.txt").readLines().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.toSet()

val prepareVoiceSeed by tasks.registering {
    description = "Baixa o pacote inicial de voz (famílias de voice-seed-families.txt) para assets/voz-inicial."
    val out = voiceSeedOut
    val base = voiceBaseUrl
    val families = voiceSeedFamilies
    inputs.property("voiceBaseUrl", base)
    inputs.property("families", families.sorted())
    inputs.file("voice-seed-families.txt")
    outputs.dir(out)
    doLast {
        val target = File(out.get().asFile, "assets/voz-inicial/$voiceSeedCoach/$voiceSeedVersion")
        target.deleteRecursively()
        if (base.isEmpty()) return@doLast // build sem voz: sem pacote inicial
        target.mkdirs()
        val cache = File(voiceSeedCache, "$voiceSeedCoach/$voiceSeedVersion").apply { mkdirs() }
        val url = "$base/$voiceSeedCoach/$voiceSeedVersion"
        val manifestCache = File(cache, "manifest.json")
        val fresh = runCatching { uri("$url/manifest.json").toURL().readText() }.getOrNull()
        if (fresh != null) manifestCache.writeText(fresh)
        else if (!manifestCache.exists()) throw GradleException("Sem rede e sem cache do manifest de voz em $manifestCache: o APK precisa do pacote inicial (ou use -PvoiceBaseUrl= para um build sem voz).")
        @Suppress("UNCHECKED_CAST")
        val lines = (groovy.json.JsonSlurper().parseText(manifestCache.readText()) as Map<String, Any?>)["lines"] as Map<String, Map<String, Any?>>
        // Manifest enxuto: todas as falas e só os campos que o app lê; as que não vêm no APK seguem "a caminho" e baixam sob demanda.
        val slim = lines.toSortedMap().mapValues { (_, e) -> e.filterKeys { it in setOf("id", "pack", "durationMs", "alignment", "bytes") } }
        File(target, "manifest.json").writeText(groovy.json.JsonOutput.toJson(mapOf("schema" to 1, "coachId" to voiceSeedCoach, "voiceVersion" to voiceSeedVersion, "lines" to slim)))
        var n = 0
        var total = 0L
        for ((hash, e) in lines.toSortedMap()) {
            if ((e["id"] as String).substringBefore('.') !in families) continue
            val files = listOfNotNull("$hash.mp3", e["alignment"] as String?)
            for (name in files) {
                val cached = File(cache, name)
                if (!cached.exists() || cached.length() == 0L) download("$url/$name", cached)
                if (name.endsWith(".mp3")) {
                    val expected = (e["bytes"] as Number?)?.toLong() ?: 0L
                    if (expected > 0 && cached.length() != expected) { cached.delete(); throw GradleException("Clipe de voz ${e["id"]}: ${cached.length()} bytes, o manifest diz $expected") }
                    n++
                }
                total += cached.length()
                cached.copyTo(File(target, name), overwrite = true)
            }
        }
        logger.lifecycle("Pacote inicial de voz: $n falas, ${"%.2f".format(total / 1e6)} MB (mp3 + alinhamento) em assets/voz-inicial")
    }
}

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }.configureEach { dependsOn(prepareVoiceSeed) }
tasks.matching { it.name.startsWith("generate") && it.name.endsWith("Assets") }.configureEach { dependsOn(prepareVoiceSeed) }
tasks.matching { it.name.startsWith("lint") || it.name.contains("Lint") }.configureEach { dependsOn(prepareVoiceSeed) }

android {
    sourceSets["main"].assets.srcDir(voiceSeedOut.map { it.dir("assets") })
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

// Dev Mode no teste interno da Play (AC-DEV-04): `-Pchesstier.devMode=true` deixa o gesto de balançar abrir o Dev Mode num build
// NÃO debuggable. Padrão false; só .github/workflows/play-internal.yml liga. O AAB de produção deve ser gerado sem a chave.
val devModeBuild: Boolean = (project.findProperty("chesstier.devMode") as String?)?.trim().let {
    require(it == null || it == "true" || it == "false") { "chesstier.devMode must be true or false, was '$it'" }
    it == "true"
}

// Prints the resolved release config (never the secrets); used by scripts/ci/test-release-config.sh.
tasks.register("printReleaseConfig") {
    val code = android.defaultConfig.versionCode
    val name = android.defaultConfig.versionName
    val signed = releaseSigning != null
    val release = android.buildTypes.getByName("release")
    doLast {
        println("RELEASE_CONFIG versionCode=$code versionName=$name signed=$signed")
        println("RELEASE_R8 minify=${release.isMinifyEnabled} shrinkResources=${release.isShrinkResources}")
    }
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
        buildConfigField("String", "VOICE_BASE_URL", "\"$voiceBaseUrl\"")
        buildConfigField("boolean", "DEV_MODE", "$devModeBuild")
    }
    buildFeatures { buildConfig = true }
    buildTypes {
        // R8 e shrinkResources só no release (#509): o debug segue rápido e legível. Regras em proguard-rules.pro.
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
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

// O gerador de recursos do Compose emite as chamadas `_collectCommonMainString{0,1,2}Resources(map)` numa ordem que muda de uma
// execução para outra (medido: duas execuções limpas, duas ordens). Essa ordem entra na chave de cache de compileKotlinDesktop,
// então cada job recompilava mesmo com o build do SHA restaurado. Ordenar a saída deixa o arquivo (e a chave) determinísticos.
tasks.matching { it.name.startsWith("generateActualResourceCollectorsFor") }.configureEach {
    doLast {
        outputs.files.asFileTree.matching { include("**/*.kt") }.forEach { f ->
            val linhas = f.readLines()
            val saida = ArrayList<String>(linhas.size)
            val grupo = ArrayList<String>()
            fun fecha() { saida.addAll(grupo.sorted()); grupo.clear() }
            for (l in linhas) {
                if (l.trim().startsWith("_collect") && l.trim().endsWith("(map)")) grupo.add(l) else { fecha(); saida.add(l) }
            }
            fecha()
            val novo = saida.joinToString("\n") + "\n"
            if (novo != f.readText()) f.writeText(novo)
        }
    }
}

tasks.matching { it.name == "desktopTest" }.configureEach {
    val test = this as Test
    test.maxHeapSize = "1g"
    // #554: forks da JVM em paralelo (antes: um só, ~10 min sequenciais no CI). Padrão = metade dos núcleos, entre 1 e 4
    // (cada fork tem 1 GB de heap; runner de 2 núcleos continua com 1). -PtestForks=N força; 1 desliga. Os testes que gravam em
    // disco usam nomes de arquivo próprios em build/screenshots e o resto só lê, então forks separados não colidem.
    test.maxParallelForks = providers.gradleProperty("testForks").map(String::toInt)
        .getOrElse((Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)).coerceAtLeast(1)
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
    // Timeout por teste (regressivo rc-20261129c: um teste do shard 2 não terminou em 2 h e o job só caiu no cancelamento).
    // JUnit4 + kotlin.test não tem timeout global, então o build vigia: se UM teste passa de -PperTestTimeoutSec (padrão 1500 s;
    // 0 desliga), imprime o nome dele e um jstack do executor e mata o executor. O Gradle reprova a tarefa nomeando o teste
    // em vez de esperar o limite do job. Os testes que já rodavam inteiros têm folga (o maior, o antigo LandscapeScreenshotTest de ~15 min, agora é uma classe por área com um teste por tela).
    val perTestTimeoutSec = providers.gradleProperty("perTestTimeoutSec").map(String::toLong).getOrElse(1500L)
    test.inputs.property("perTestTimeoutSec", perTestTimeoutSec)
    test.inputs.property("watchdogSelfTest", providers.environmentVariable("WATCHDOG_SELFTEST").orElse(""))
    if (perTestTimeoutSec > 0) {
        val running = AtomicReference<Pair<String, Long>?>(null)
        test.addTestListener(object : TestListener {
            override fun beforeSuite(suite: TestDescriptor) {}
            override fun afterSuite(suite: TestDescriptor, result: TestResult) {}
            override fun beforeTest(testDescriptor: TestDescriptor) { running.set("${testDescriptor.className}.${testDescriptor.name}" to System.nanoTime()) }
            override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) { running.set(null) }
        })
        var watchdog: Thread? = null
        test.doFirst {
            watchdog = Thread {
                try {
                    while (true) {
                        Thread.sleep(5_000)
                        val cur = running.get() ?: continue
                        val name = cur.first; val since = cur.second
                        val secs = (System.nanoTime() - since) / 1_000_000_000L
                        if (secs < perTestTimeoutSec) continue
                        System.err.println("TESTE TRAVADO: $name rodando há ${secs}s (limite ${perTestTimeoutSec}s, -PperTestTimeoutSec). Matando o executor de testes.")
                        ProcessHandle.current().descendants().filter { it.info().commandLine().orElse("").contains("Gradle Test Executor") }.forEach { h ->
                            runCatching { ProcessBuilder("jstack", h.pid().toString()).redirectErrorStream(true).start().inputStream.bufferedReader().readText() }
                                .onSuccess { System.err.println("jstack do executor ${h.pid()}:\n$it") }
                            h.destroyForcibly()
                        }
                        return@Thread
                    }
                } catch (_: InterruptedException) {}
            }.apply { isDaemon = true; name = "per-test-watchdog"; start() }
        }
        test.doLast { watchdog?.interrupt() }
    }
    // A shard of the suite: -PshardIndex=0 -PshardCount=3 (regression workflow), split by test class file, balanced by time.
    val shardCount = providers.gradleProperty("shardCount").map(String::toInt).getOrElse(1)
    val shardIndex = providers.gradleProperty("shardIndex").map(String::toInt).getOrElse(0)
    if (shardCount > 1) {
        test.filter.isFailOnNoMatchingTests = false
        // Por tempo: classes com tempo conhecido (src/desktopTest/shard-tempos.txt) vão para o shard mais vazio, das maiores
        // para as menores (LPT guloso, determinístico: todos os shards chegam ao mesmo mapa). Classe nova, fora da lista,
        // cai no shard por hash do caminho, como antes. Os tempos antigos eram um hash cego: o shard 0 passava de 110 min.
        val temposFile = layout.projectDirectory.file("src/desktopTest/shard-tempos.txt").asFile
        val shardDaClasse = HashMap<String, Int>()
        if (temposFile.exists()) {
            val carga = LongArray(shardCount)
            temposFile.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { it.substringBeforeLast(' ') to it.substringAfterLast(' ').toLong() }
                .sortedWith(compareBy({ -it.second }, { it.first }))
                .forEach { (classe, seg) ->
                    val destino = carga.indices.minBy { carga[it] }
                    carga[destino] += seg
                    shardDaClasse[classe] = destino
                }
        }
        test.exclude { details ->
            if (details.isDirectory) return@exclude false
            val classe = details.path.removeSuffix(".class").replace('/', '.').substringBefore('$')
            val dono = shardDaClasse[classe] ?: Math.floorMod(details.path.hashCode(), shardCount)
            dono != shardIndex
        }
    }
}
