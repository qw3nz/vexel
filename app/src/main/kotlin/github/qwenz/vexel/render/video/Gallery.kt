package github.qwenz.vexel.render

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Сохранение экспорта в общую папку Pictures/Qwel (видна в галерее). */
object Gallery {
    const val FOLDER = "Vexel"
    const val SHOWN = "Pictures/Vexel"
    const val SHOWN_VIDEO = "Movies/Vexel"

    fun safeName(name: String, ext: String): String {
        val base = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "Vexel" }
        return "$base.$ext"
    }

    /** Причина последней неудачи (для сообщения пользователю). */
    @Volatile var lastError: String = ""

    /** Возвращает Uri сохранённого файла или null. Не вызывать на главном потоке. */
    fun save(context: Context, displayName: String, mime: String, bytes: ByteArray): Uri? = runCatching {
        lastError = ""
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val table = if (mime.startsWith("video/")) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val folder = "${if (mime.startsWith("video/")) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES}/$FOLDER"
            val stem = displayName.substringBeforeLast('.'); val ext = displayName.substringAfterLast('.', "")
            // MediaProvider сам дописывает (1), (2)..., но сдаётся ("Failed to build unique file"), если такое имя уже занято
            // чужим владельцем (после переустановки) или копий слишком много. Тогда пробуем имя со временем, потом со случайным кодом.
            val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
            val names = listOf(displayName, "$stem $stamp.$ext", "$stem $stamp-${(1000..9999).random()}.$ext")
            var uri: Uri? = null
            for (nm in names) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, nm)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                }
                uri = runCatching { resolver.insert(table, values) }.onFailure { lastError = it.message ?: it.javaClass.simpleName }.getOrNull()
                if (uri != null) break
            }
            if (uri == null) { if (lastError.isEmpty()) lastError = "insert"; return@runCatching null }
            lastError = ""
            try {
                resolver.openOutputStream(uri!!)?.use { it.write(bytes); it.flush() } ?: error("stream")
            } catch (t: Throwable) {
                // не оставляем скрытый недописанный файл (IS_PENDING)
                runCatching { resolver.delete(uri!!, null, null) }
                lastError = t.message ?: t.javaClass.simpleName
                return@runCatching null
            }
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(if (mime.startsWith("video/")) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES), FOLDER)
            dir.mkdirs()
            var f = File(dir, displayName)
            var i = 1
            val stem = displayName.substringBeforeLast('.'); val ext = displayName.substringAfterLast('.', "")
            while (f.exists()) { f = File(dir, "$stem ($i).$ext"); i++ }
            f.writeBytes(bytes)
            MediaScannerConnection.scanFile(context, arrayOf(f.path), arrayOf(mime), null)
            Uri.fromFile(f)
        }
    }.onFailure { lastError = it.message ?: it.javaClass.simpleName }.getOrNull()
}
