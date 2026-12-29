package github.qwenz.vexel.render

import android.content.Context
import java.io.File

/** Свои значки пользователя: обычные SVG в папке icons/my, в галерее это отдельный набор. */
object MyIcons {
    const val STYLE = "my"

    private fun dir(context: Context) = File(context.filesDir, "icons/$STYLE").apply { mkdirs() }

    private fun clean(name: String) = name.trim().lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(48)

    /** Записывает значок и возвращает его имя; одинаковые имена получают номер. */
    fun save(context: Context, name: String, svg: String): String {
        val base = clean(name).removeSuffix("-fill").ifEmpty { "icon" }
        var free = base
        var i = 2
        while (File(dir(context), "$free.svg").exists()) free = "${base}_${i++}"
        File(dir(context), "$free.svg").writeText(svg)
        IconLibrary.reload()
        return free
    }

    fun delete(context: Context, name: String) {
        File(dir(context), "$name.svg").delete()
        IconLibrary.reload()
    }
}
