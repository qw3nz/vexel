// Отдельная сборка для iPhone. Android- и компьютерную сборки не затрагивает.
pluginManagement {
    repositories { gradlePluginPortal(); google(); mavenCentral() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "vexel-ios"
