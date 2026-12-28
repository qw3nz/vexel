package android.content

import android.content.res.AssetManager
import android.net.Uri
import java.io.File

/** Замена Android-контекста на компьютере: папка данных и файлы из assets, упакованные в ресурсы. */
class Context(val filesDir: File) {
    val applicationContext: Context get() = this
    val assets = AssetManager()
    val contentResolver = ContentResolver()
}

class ContentResolver {
    fun openInputStream(uri: Uri): java.io.InputStream? = uri.file.inputStream()
    fun query(uri: Uri, projection: Array<String>, selection: String?, args: Array<String>?, order: String?): Cursor? =
        Cursor(uri.file.name)
}

class Cursor(private val name: String) : java.io.Closeable {
    fun moveToFirst() = true
    fun getString(column: Int): String? = name
    override fun close() {}
}
