package github.qwenz.vexel.render

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.GZIPInputStream

/**
 * Иконки Material Symbols лежат в APK одним сжатым потоком assets/icons/materialsymbols.pak (≈1,7 МБ):
 * gzip из записей [u16 длина имени][u32 длина файла][имя "стиль/имя.svg"][байты SVG].
 * Расширение не .gz намеренно: такие ассеты сборщик Android разжимает сам.
 *
 * При первом запуске поток разжимается в ОДИН файл filesDir/iconpack/icons.bin (≈14 МБ). Тысячи мелких файлов
 * заняли бы на телефоне около 90 МБ из-за размера блока, поэтому иконки читаются из общего файла по смещению.
 */
object IconUnpack {
    private const val ASSET = "icons/materialsymbols.pak"

    /** Идёт распаковка (галерея показывает «готовим иконки»). */
    var running by mutableStateOf(false)
        private set

    /** В сборке нет архива иконок (его не закоммитили или не положили в assets/icons). */
    var missing by mutableStateOf(false)
        private set

    private class Span(val offset: Long, val size: Int)

    @Volatile private var started = false
    @Volatile private var bin: File? = null
    @Volatile private var index: Map<String, Span>? = null

    private fun dir(context: Context): File = File(context.filesDir, "iconpack")

    /** Запускает подготовку в фоне. [onDone] вызывается в фоновом потоке, когда список иконок готов. */
    fun ensure(context: Context, onDone: () -> Unit) {
        val app = context.applicationContext
        val file = File(dir(app), "icons.bin")
        bin = file
        if (started) return
        if (!file.isFile && runCatching { app.assets.open(ASSET).close() }.isFailure) { missing = true; return }
        started = true
        running = !file.isFile
        Thread({
            val ok = runCatching {
                if (!file.isFile) unpack(app, file)
                load()
            }.isSuccess
            running = false
            if (!ok) { file.delete(); started = false }
            onDone()
            // остатки прошлой распаковки (по файлу на иконку)
            if (ok) runCatching {
                for (old in listOf("outlined", "rounded", "sharp")) File(dir(app), old).deleteRecursively()
                File(dir(app), ".unpacked-v1").delete()
            }
        }, "icons-unpack").start()
    }

    private fun unpack(app: Context, file: File) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        GZIPInputStream(app.assets.open(ASSET), 64 * 1024).use { i -> tmp.outputStream().use { o -> i.copyTo(o, 256 * 1024) } }
        check(tmp.renameTo(file))
    }

    /** Оглавление icons.bin: читается один раз. Пока файла нет, возвращает пустое. */
    @Synchronized
    private fun load(): Map<String, Span> {
        index?.let { return it }
        val file = bin?.takeIf { it.isFile } ?: return emptyMap()
        val map = HashMap<String, Span>(32768)
        DataInputStream(file.inputStream().buffered(256 * 1024)).use { input ->
            var pos = 0L
            while (true) {
                val nameLen = try { input.readUnsignedShort() } catch (_: EOFException) { break }
                val size = input.readInt()
                val name = ByteArray(nameLen).also { input.readFully(it) }.toString(Charsets.UTF_8)
                pos += 6 + nameLen
                map[name] = Span(pos, size)
                var left = size
                while (left > 0) {
                    val skipped = input.skipBytes(left)
                    if (skipped <= 0) throw EOFException()
                    left -= skipped
                }
                pos += size
            }
        }
        index = map
        return map
    }

    /** Имена файлов .svg одного стиля. */
    fun names(style: String): List<String> {
        val prefix = "$style/"
        return runCatching { load().keys.filter { it.startsWith(prefix) }.map { it.substring(prefix.length) } }.getOrDefault(emptyList())
    }

    /** Содержимое "стиль/имя.svg" или null. */
    fun read(path: String): ByteArray? {
        return try {
            val span = load()[path]
            val file = bin
            if (span == null || file == null) null else RandomAccessFile(file, "r").use { f ->
                f.seek(span.offset)
                ByteArray(span.size).also { f.readFully(it) }
            }
        } catch (_: Exception) {
            null
        }
    }
}
