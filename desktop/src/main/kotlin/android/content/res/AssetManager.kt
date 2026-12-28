package android.content.res

import java.io.File
import java.util.jar.JarFile

class AssetManager {
    fun open(path: String): java.io.InputStream =
        AssetManager::class.java.getResourceAsStream("/$path") ?: throw java.io.FileNotFoundException(path)

    /** Имена файлов в папке ресурсов: из каталога при запуске из исходников или из jar в установленной программе. */
    fun list(path: String): Array<String> {
        val url = AssetManager::class.java.getResource("/$path") ?: return emptyArray()
        if (url.protocol == "file") return File(url.toURI()).list() ?: emptyArray()
        val jar = File(java.net.URI(url.path.substringBefore('!'))) 
        return JarFile(jar).use { j ->
            j.entries().asSequence().map { it.name }.filter { it.startsWith("$path/") }
                .map { it.removePrefix("$path/") }.filter { it.isNotEmpty() && '/' !in it }.toList().toTypedArray()
        }
    }
}
