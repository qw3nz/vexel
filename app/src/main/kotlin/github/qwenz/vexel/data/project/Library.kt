package github.qwenz.vexel.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Общее для всех проектов: буфер обмена (слои и экраны) и свои компоненты. Переживает перезапуск приложения:
 * filesDir/clipboard.json и filesDir/components.json.
 */
object Library {
    /** Скопированные слои вместе с размером листа, с которого их взяли. */
    class Layers(val nodes: List<Node>, val w: Float, val h: Float)
    class Screens(val pages: List<Page>, val w: Float, val h: Float)

    /** Своя заготовка: слои в dp с левым верхним углом в нуле. */
    class Own(val id: String, val name: String, val nodes: List<Node>) {
        fun toDef(): ComponentDef {
            val b = boundsOf(nodes)
            return ComponentDef(id, name, b?.w ?: 1f, b?.h ?: 1f) { ox, oy, g, t -> Clip.instance(nodes, ox, oy, g, t) }
        }
    }

    var layers by mutableStateOf<Layers?>(null)
        private set
    var screens by mutableStateOf<Screens?>(null)
        private set
    val own = mutableStateListOf<Own>()

    private var dir: File? = null
    private var loaded = false

    fun init(context: Context) {
        dir = context.applicationContext.filesDir
        if (loaded) return
        loaded = true
        read("clipboard.json")?.let { o ->
            o.optJSONObject("layers")?.let { j -> runCatching { ProjectStore.decode(j) }.getOrNull()?.let { layers = Layers(it.nodes, it.width, it.height) } }
            o.optJSONObject("screens")?.let { j ->
                runCatching { ProjectStore.decode(j) }.getOrNull()?.let { p ->
                    screens = Screens(p.pages.ifEmpty { listOf(Page(newId(), p.name, p.nodes)) }, p.width, p.height)
                }
            }
        }
        read("components.json")?.optJSONArray("list")?.let { a ->
            for (i in 0 until a.length()) {
                val p = runCatching { ProjectStore.decode(a.getJSONObject(i)) }.getOrNull() ?: continue
                own.add(Own(p.id, p.name, p.nodes))
            }
        }
    }

    private fun read(name: String): JSONObject? = runCatching { File(dir, name).takeIf { it.exists() }?.let { JSONObject(it.readText()) } }.getOrNull()

    private fun write(name: String, o: JSONObject) {
        val d = dir ?: return
        runCatching {
            val tmp = File(d, "$name.tmp")
            tmp.writeText(o.toString())
            tmp.renameTo(File(d, name))
        }
    }

    private fun wrap(id: String, name: String, w: Float, h: Float, nodes: List<Node>, pages: List<Page> = emptyList()) =
        ProjectStore.encode(Project(id, name, w, h, 0, nodes, 0L, 0L, pages = pages))

    private fun saveClipboard() {
        write("clipboard.json", JSONObject().apply {
            layers?.let { put("layers", wrap("clip", "", it.w, it.h, it.nodes)) }
            screens?.let { s ->
                val first = s.pages.first()
                // один экран хранится как обычный проект: имя экрана - имя проекта
                put("screens", wrap("clip", first.name, s.w, s.h, first.nodes, if (s.pages.size > 1) s.pages else emptyList()))
            }
        })
    }

    fun copyLayers(nodes: List<Node>, w: Float, h: Float) {
        if (nodes.isEmpty()) return
        layers = Layers(nodes, w, h); saveClipboard()
    }

    fun copyScreens(pages: List<Page>, w: Float, h: Float) {
        if (pages.isEmpty()) return
        screens = Screens(pages, w, h); saveClipboard()
    }

    private fun saveOwn() {
        write("components.json", JSONObject().put("list", JSONArray().also { a ->
            for (c in own) {
                val b = boundsOf(c.nodes)
                a.put(wrap(c.id, c.name, b?.w ?: 1f, b?.h ?: 1f, c.nodes))
            }
        }))
    }

    /** Новый компонент из [nodes] (уже приведённых к dp, см. [Clip.normalize]). */
    fun addOwn(name: String, nodes: List<Node>) {
        if (nodes.isEmpty()) return
        own.add(0, Own("user-" + newId(), name, nodes)); saveOwn()
    }

    fun renameOwn(id: String, name: String) {
        val i = own.indexOfFirst { it.id == id }
        if (i < 0 || name.isBlank()) return
        own[i] = Own(id, name.trim(), own[i].nodes); saveOwn()
    }

    fun deleteOwn(id: String) {
        own.removeAll { it.id == id }; saveOwn()
    }

    /** Картинки, на которые ссылаются буфер и свои компоненты: их нельзя удалять при чистке. */
    fun assets(): List<String> =
        (layers?.nodes.orEmpty() + screens?.pages.orEmpty().flatMap { it.nodes } + own.flatMap { it.nodes }).map { it.asset }
}
