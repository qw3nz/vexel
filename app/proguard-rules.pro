# JNI: Rust-библиотека ищет методы по имени класса github.qwenz.vexel.render.NativeExport - не переименовываем и не вырезаем
-keepclasseswithmembernames class * { native <methods>; }
-keep class github.qwenz.vexel.render.NativeExport { *; }
# вендоренные библиотеки и AGSL-шейдеры
-keep class com.kyant.backdrop.** { *; }
-dontwarn **
