package github.qwenz.vexel.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.i18n.tr

/**
 * Заметки об обновлении лежат в файлах языка: ключи news_<версия>_added / _changed / _fixed,
 * версия пишется с подчёркиваниями (1.1 -> news_1_1_added). Каждый ключ - список строк через перевод строки.
 * Для новой версии достаточно добавить эти ключи в ru.json и en.json и поднять versionName/versionCode в app/build.gradle.kts.
 */
object News {
    private val sections = listOf("added" to "news_added", "changed" to "news_changed", "fixed" to "news_fixed")

    private fun key(version: String, part: String) = "news_${version.replace('.', '_')}_$part"

    fun items(version: String, part: String): List<String> =
        trOr(key(version, part), "").split('\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun has(version: String): Boolean = sections.any { items(version, it.first).isNotEmpty() }

    /** Версия с заметками: сама [version], а если для неё заметок нет (своя версия в SettingsRow.json) - самая новая из имеющихся. */
    fun resolve(version: String): String {
        if (has(version)) return version
        val re = Regex("news_(\\d+(?:_\\d+)*)_(?:added|changed|fixed)")
        val all = github.qwenz.vexel.i18n.I18n.keys().mapNotNull { re.matchEntire(it)?.groupValues?.get(1) }.distinct()
        fun parts(v: String) = v.split('_').map { it.toIntOrNull() ?: 0 }
        val best = all.maxWithOrNull { a, b ->
            val x = parts(a); val y = parts(b)
            var r = 0
            for (i in 0 until maxOf(x.size, y.size)) { r = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 }); if (r != 0) break }
            r
        }
        return best?.replace('_', '.') ?: version
    }

    fun sectionTitles(): List<Pair<String, String>> = sections
}

/** «Что нового» на весь экран. Строка, начинающаяся с «# », открывает новую тематическую группу. */
@Composable
fun NewsScreen(controller: AppController) {
    val version = remember { News.resolve(controller.newsVersion) }
    github.qwenz.vexel.ui.editor.FullScreen(controller.showNews, { controller.dismissNews() }, tr("news_entry")) {
        val sections = remember(version) {
            News.sectionTitles().mapNotNull { (part, titleKey) ->
                val groups = mutableListOf<Pair<String?, MutableList<String>>>()
                for (line in News.items(version, part)) {
                    if (line.startsWith("# ")) groups += line.removePrefix("# ") to mutableListOf<String>()
                    else {
                        if (groups.isEmpty()) groups += (null as String?) to mutableListOf<String>()
                        groups.last().second += line
                    }
                }
                if (groups.isEmpty()) null else titleKey to groups.toList()
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Text(tr("news_title", version), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.headlineSmall) }
            if (sections.isEmpty()) item { Text(tr("news_empty"), Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            for ((titleKey, groups) in sections) {
                item { Text(tr(titleKey), Modifier.padding(start = 16.dp, top = 8.dp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
                for ((header, lines) in groups) item {
                    SettingsGroup(header) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (line in lines) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}
