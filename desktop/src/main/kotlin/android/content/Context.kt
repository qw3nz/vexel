package android.content

import java.io.File

/** Замена Android-контекста на компьютере: папка данных и файлы из assets, упакованные в ресурсы. */
class Context(val filesDir: File) {
    val applicationContext: Context get() = this
    val assets = AssetManager()
}

class AssetManager {
    fun open(path: String): java.io.InputStream =
        AssetManager::class.java.getResourceAsStream("/$path") ?: throw java.io.FileNotFoundException(path)

    /** Список файлов в папке ресурсов не нужен: значки перечислены внутри архивов. */
    fun list(path: String): Array<String> = emptyArray()
}
