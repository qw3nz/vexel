package android.content.res

import java.io.File
import java.io.InputStream
import platform.Foundation.NSBundle

/** Файлы из assets лежат внутри пакета приложения. */
class AssetManager {
    private val root = NSBundle.mainBundle.resourcePath + "/assets"

    fun open(path: String): InputStream = InputStream(File("$root/$path").readBytes())
    fun list(path: String): Array<String> = File("$root/$path").list() ?: emptyArray()
}
