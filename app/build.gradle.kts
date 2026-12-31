import com.android.build.api.artifact.SingleArtifact
import groovy.json.JsonSlurper
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "github.qwenz.vexel"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "github.qwenz.vexel"
        minSdk = 31 // минимально требуемый Glasmio
        targetSdk = 36
        versionCode = 103
        versionName = "3.2.0"
    }

    buildFeatures { compose = true }

    // архив иконок лежит в assets как есть: распаковка при первом запуске читает его без лишнего разжатия.
    // sfc (значки Glasmio) уже сжаты внутри, а без внешнего сжатия значок читается сразу по смещению.
    androidResources { noCompress += listOf("zip", "pak", "sfc") }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // Готовые .so от native/qwel_native кладите в app/src/main/jniLibs/<abi>/libqwel_native.so (папка по умолчанию)

    // Подпись релиза: настоящий ключ приходит из секретов GitHub (переменные RELEASE_*), см. vexel-sign.sh.
    // Без них (локальная сборка) берётся debug-ключ, чтобы проект всё равно собирался.
    val releaseKeystore = System.getenv("RELEASE_KEYSTORE")?.takeIf { File(it).exists() }
    signingConfigs {
        if (releaseKeystore != null) create("release") {
            storeFile = File(releaseKeystore)
            storePassword = System.getenv("RELEASE_STORE_PASSWORD")
            keyAlias = System.getenv("RELEASE_KEY_ALIAS")
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            signingConfig = signingConfigs.getByName(if (releaseKeystore != null) "release" else "debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

// Glasmio приносит в assets все значки SF (~70 МБ). Перед упаковкой APK оставляем только нужные.
androidComponents {
    onVariants { variant ->
        val trim = tasks.register<TrimSfSymbols>("trim${variant.name.replaceFirstChar { it.uppercase() }}SfSymbols") {
            keepList.set(layout.projectDirectory.file("sf-symbols.txt"))
            sources.set(layout.projectDirectory.dir("src/main/kotlin"))
        }
        variant.artifacts.use(trim).wiredWithDirectories(TrimSfSymbols::input, TrimSfSymbols::output).toTransform(SingleArtifact.ASSETS)
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
        // вендоренный com.kyant.backdrop написан с context-parameters (Kotlin 2.2)
        freeCompilerArgs.add("-Xcontext-parameters")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.graphics.shapes)
    // Glasmio: настоящий iOS Liquid Glass (Apache-2.0); тянет core, glass, ui, icons транзитивно
    implementation(libs.glasmio.scaffold)
    implementation(libs.glasmio.preference)
}

abstract class TrimSfSymbols : DefaultTask() {
    @get:InputDirectory abstract val input: DirectoryProperty
    @get:OutputDirectory abstract val output: DirectoryProperty
    @get:InputFile abstract val keepList: RegularFileProperty
    @get:InputDirectory abstract val sources: DirectoryProperty

    @TaskAction
    fun run() {
        val from = input.get().asFile
        val to = output.get().asFile
        to.deleteRecursively()
        from.copyRecursively(to)
        val keep = keepList.get().asFile.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toMutableSet()
        val literal = Regex("\"([a-z0-9][a-z0-9.]*)\"")
        sources.get().asFile.walk().filter { it.extension == "kt" }.forEach { f -> literal.findAll(f.readText()).forEach { keep += it.groupValues[1] } }
        trimSfSymbols(File(to, "glasmio/sfcompose"), keep) { logger.lifecycle(it) }
    }

    /**
     * Переписывает набор Glasmio: index.sfc (gzip: "GSFC1", дальше строки путь/осколок/смещение/длина),
     * names.sfc (gzip: имя или имя<TAB>замена) и осколки N.sfc. Остаются только значки из [keep] и их языковые варианты.
     */
    fun trimSfSymbols(dir: File, keep: Set<String>, log: (String) -> Unit) {
        val indexFile = File(dir, "index.sfc")
        if (!indexFile.isFile) return
        fun lines(f: File) = GZIPInputStream(f.inputStream()).bufferedReader().use { it.readLines() }
        fun gzip(f: File, text: String) = GZIPOutputStream(f.outputStream()).use { it.write(text.toByteArray()) }

        val rows = lines(indexFile).drop(1).filter { it.isNotEmpty() }.map { it.split('\t') }
        val nameRows = lines(File(dir, "names.sfc")).filter { it.isNotEmpty() }
        val language = Regex("\\.(ar|he|hi|ja|ko|th|zh|bn|gu|kn|ml|mr|or|pa|ta|te|si|sat|mni|km|my|rtl)$")
        val names = nameRows.filter { row ->
            val name = row.substringBefore('\t')
            name in keep || name.replace(language, "") in keep
        }
        val symbols = names.map { "symbols/" + it.substringAfter('\t') + ".json" }.toSet()

        val shards = HashMap<String, ByteArray>()
        fun payload(row: List<String>): ByteArray {
            val shard = shards.getOrPut(row[1]) { File(dir, row[1] + ".sfc").readBytes() }
            val offset = row[2].toInt()
            return shard.copyOfRange(offset, offset + row[3].toInt())
        }
        fun text(bytes: ByteArray): String =
            if (bytes.size > 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) GZIPInputStream(bytes.inputStream()).readBytes().decodeToString()
            else bytes.decodeToString()

        // варианты начертаний (symbols/variants/<хеш>.json.gz) берём только те, на которые ссылаются оставленные значки
        val variants = rows.filter { it[0].startsWith("symbols/variants/") }
            .associateBy { it[0].substringAfterLast('/').substringBefore('.') }
        val wanted = HashSet<String>()
        val hash = Regex("[0-9a-f]{24}")
        fun collect(s: String) = hash.findAll(s).forEach { if (it.value in variants) wanted += it.value }
        val keptNames = names.flatMap { listOf(it.substringBefore('\t'), it.substringAfter('\t')) }.toSet()
        rows.filter { it[0] in symbols }.forEach { collect(text(payload(it))) }
        rows.firstOrNull { it[0] == "symbols/resource-selection.json.sfgz" }?.let { row ->
            fun walk(node: Any?) {
                when (node) {
                    is Map<*, *> -> node.forEach { (k, v) -> if (k in keptNames) collect(v.toString()) else walk(v) }
                    is List<*> -> node.forEach { walk(it) }
                }
            }
            runCatching { walk(JsonSlurper().parseText(text(payload(row)))) }
        }

        val kept = rows.filter { row ->
            val path = row[0]
            when {
                path.startsWith("symbols/variants/") -> path.substringAfterLast('/').substringBefore('.') in wanted
                path.count { it == '/' } == 1 && path.endsWith(".json") && path != "symbols/index.json" -> path in symbols
                else -> true
            }
        }
        val pack = ByteArrayOutputStream()
        val index = StringBuilder("GSFC1\n")
        for (row in kept) {
            val bytes = payload(row)
            index.append(row[0]).append("\t0\t").append(pack.size()).append('\t').append(bytes.size).append('\n')
            pack.write(bytes)
        }
        dir.listFiles()?.filter { it.name.removeSuffix(".sfc").toIntOrNull() != null }?.forEach { it.delete() }
        File(dir, "0.sfc").writeBytes(pack.toByteArray())
        gzip(indexFile, index.toString())
        gzip(File(dir, "names.sfc"), names.joinToString("\n", postfix = "\n"))
        log("SF Symbols: значков ${symbols.size}, записей ${kept.size} из ${rows.size}, ${pack.size() / 1024} КБ")
    }
}
