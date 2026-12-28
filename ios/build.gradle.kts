plugins {
    kotlin("multiplatform") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.12.0"
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.executable {
            baseName = "Vexel"
            entryPoint = "github.qwenz.vexel.ios.main"
            linkerOpts("-lz")
        }
    }
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.cinterop.ExperimentalForeignApi",
            "-opt-in=kotlinx.cinterop.BetaInteropApi",
            "-Xexpect-actual-classes",
        )
    }
    sourceSets {
        iosMain {
            // общий код и замены Android: готовит gen.py перед сборкой
            kotlin.srcDir("gen")
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation("androidx.graphics:graphics-shapes:1.0.1")
            }
        }
    }
}
