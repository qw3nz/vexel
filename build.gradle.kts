// AGP 9 содержит встроенный Kotlin, плагин kotlin-android не нужен.
// Прежние обходы (форс compose 1.9.4, отключение проверки AAR) убраны: Glasmio требует Compose 1.12.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
