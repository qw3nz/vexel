// Отдельная сборка для компьютера (Windows и Linux). Android-сборку в корне не затрагивает.
pluginManagement {
    repositories { gradlePluginPortal(); google(); mavenCentral() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "vexel-desktop"
