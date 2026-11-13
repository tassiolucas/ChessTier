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

android {
    sourceSets["main"].jniLibs.srcDir(engineOut.map { it.dir("jniLibs") })
    sourceSets["main"].assets.srcDir(engineOut.map { it.dir("assets") })
    packaging {
        // Extrai as "libs" para nativeLibraryDir, onde a execução é permitida.
        jniLibs.useLegacyPackaging = true
    }
}

android {
    namespace = "app.chesstier"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.chesstier"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        // Os motores embutidos são só arm64 (praticamente todos os celulares atuais).
        ndk { abiFilters += "arm64-v8a" }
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
tasks.matching { it.name == "desktopTest" }.configureEach {
    (this as Test).maxHeapSize = "1g"
}
