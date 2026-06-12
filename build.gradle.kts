import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform") version "2.0.21"
}

group = "org.ktilis"
version = "2.0.0-alpha-kmp"

repositories {
    mavenCentral()
}

kotlin {
    jvm {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_17)
                }
            }
        }
    }

    // Future targets (uncomment when ready):
    // androidTarget { ... }
    // iosArm64(); iosSimulatorArm64(); iosX64()
    // linuxX64(); macosX64(); macosArm64()
    // js(IR) { browser(); nodejs() }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
                implementation("io.ktor:ktor-client-core:3.0.1")
                implementation("io.ktor:ktor-client-content-negotiation:3.0.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
            }
        }
        val jvmMain by getting {
            dependencies {
                // Good multiplatform-friendly engine for JVM
                implementation("io.ktor:ktor-client-cio:3.0.1")
                // Keep org.json for JVM users who prefer the old raw JSONObject API
                implementation("org.json:json:20240303")
            }
        }

        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}

tasks.withType<org.gradle.api.tasks.testing.Test> {
    useJUnitPlatform()
}

// For multiplatform the published artifacts are per-target (jvm, etc).
// Manifest can be customized per target if needed.