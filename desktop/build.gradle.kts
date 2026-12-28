import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.12.0"
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("androidx.graphics:graphics-shapes:1.0.1")
    implementation("org.json:json:20240303")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
}

kotlin { jvmToolchain(21) }

// Общий код берётся прямо из Android-приложения, без копий. Список растёт по мере переноса.
sourceSets.main {
    kotlin.srcDir("../app/src/main/kotlin")
    kotlin.include(
        "android/**",
        "github/qwenz/vexel/desktop/**",
        "github/qwenz/vexel/i18n/DesktopI18n.kt",
        "github/qwenz/vexel/data/Model.kt",
        "github/qwenz/vexel/data/TextSpans.kt",
        "github/qwenz/vexel/data/Tone.kt",
        "github/qwenz/vexel/data/layout/**",
        "github/qwenz/vexel/data/project/ProjectStore.kt",
        "github/qwenz/vexel/data/Palette.kt",
        "github/qwenz/vexel/data/components/**",
        "github/qwenz/vexel/data/ProjectColors.kt",
        "github/qwenz/vexel/data/play/**",
        "github/qwenz/vexel/render/svg/IconLibrary.kt",
        "github/qwenz/vexel/render/svg/SvgImport.kt",
        "github/qwenz/vexel/render/IconUnpack.kt",
        "androidx/**",
        // отрисовка документа: тот же код, что на телефоне
        "github/qwenz/vexel/render/DocRenderer.kt",
        "github/qwenz/vexel/render/Resources.kt",
        "github/qwenz/vexel/render/ImageAdjust.kt",
        "github/qwenz/vexel/render/path/PathData.kt",
        "github/qwenz/vexel/render/path/ShapePaths.kt",
        "github/qwenz/vexel/render/glass/Backdrop.kt",
        "github/qwenz/vexel/render/SkiaCanvas.kt",
        "github/qwenz/vexel/render/LiquidGlass.kt",
        "github/qwenz/vexel/data/project/Templates.kt",
        "github/qwenz/vexel/anim/**",
        "github/qwenz/vexel/shapes/**",
    )
    resources.srcDir("../app/src/main/assets")
    resources.include("lang/**", "icons/**", "fonts/**")
}

compose.desktop {
    application {
        mainClass = "github.qwenz.vexel.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Vexel"
            packageVersion = "3.1.0"
            modules("jdk.unsupported")
            windows { menu = true; shortcut = true; perUserInstall = true }
        }
    }
}
