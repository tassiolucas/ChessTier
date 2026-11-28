import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.kover)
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

    iosArm64()
    iosSimulatorArm64()

    jvm {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_11)
                }
            }
        }
        testRuns["test"].executionTask.configure {
            useJUnitPlatform()
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.firebase.app)
            implementation(libs.firebase.auth)
            implementation(libs.firebase.firestore)
            implementation(libs.firebase.config)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.firebase.app)
            implementation(libs.firebase.auth)
            implementation(libs.firebase.firestore)
        }
        // FileAssetDisk is plain java.io: one copy compiled into both JVM-based targets.
        androidMain { kotlin.srcDir("src/javaMain/kotlin") }
        jvmMain { kotlin.srcDir("src/javaMain/kotlin") }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
    }
}

android {
    namespace = "app.chesstier.shared"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Informative quality gates (CRAP, duplication, mutation): ./gradlew :shared:qualityGates
apply(from = rootProject.file("gradle/quality-gates.gradle.kts"))

// Coverage for the quality gates comes from the JVM target only (the Android unit-test variant needs a device stub setup).
kover {
    currentProject {
        createVariant("jvmOnly") { add("jvm") }
    }
}

// Shipped-content tests read these files through File("../composeApp/..."), outside the module: declare them as inputs
// so a text-only change to a pack invalidates the (remote) build cache instead of replaying a stale test result.
tasks.named<Test>("jvmTest") {
    val res = rootProject.file("composeApp/src/commonMain/composeResources")
    inputs.dir(res.resolve("files/training")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("trainingPacks")
    inputs.dir(res.resolve("files/coach")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("tutorLines")
    inputs.file(res.resolve("values/tutor_lines.xml")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("tutorLinesXml")
    inputs.file(rootProject.file("docs/specs/368-moradores.md")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("moradoresSpec")
    inputs.dir(rootProject.file("docs/aceite")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("acceptanceBook")
}
