package github.qwenz.vexel.data

import kotlin.math.abs
import kotlin.math.min

/**
 * Перенос слоёв между экранами и проектами: копия получает новые id (а ссылки внутри неё - действия и раскладки -
 * переезжают вместе с ними) и подгоняется под размер и тон листа, куда её вставляют.
 */
object Clip {

    /**
     * Копия слоёв с новыми id слоёв и групп. [pages] - новые id экранов для действий "goto:". Действие, ведущее
     * к слою или экрану, которого нет ни в копии, ни в [known], снимается.
     */
    fun reid(nodes: List<Node>, pages: Map<String, String> = emptyMap(), known: Set<String> = emptySet()): List<Node> {
        if (nodes.isEmpty()) return nodes
        val ids = HashMap<String, String>()
        for (n in nodes) ids[n.id] = newId()
        for (n in nodes) for (g in n.levels) if (g !in ids) ids[g] = newGroup(g)

        fun ref(s: String): String {
            // привязка Relative вида "R:id"
            val i = s.indexOf(':')
            return if (i < 0) s else s.substring(0, i + 1) + (ids[s.substring(i + 1)] ?: s.substring(i + 1))
        }
        fun rekey(s: String, value: (String) -> String): String =
            if (s.isEmpty()) s else s.split('|').joinToString("|") { e ->
                val i = e.indexOf('=')
                if (i <= 0) e else e.substring(0, i).let { ids[it] ?: it } + "=" + value(e.substring(i + 1))
            }

        return nodes.map { n ->
            val action = when {
                n.action.startsWith("toggle:") -> n.action.substringAfter(':').let { t ->
                    ids[t]?.let { "toggle:$it" } ?: if (t in known) n.action else ""
                }
                n.action.startsWith("goto:") -> n.action.substringAfter(':').let { t ->
                    pages[t]?.let { "goto:$it" } ?: if (t in known) n.action else ""
                }
                else -> n.action
            }
            n.copy(
                id = ids.getValue(n.id),
                group = ids[n.group] ?: n.group,
                outer = if (n.outer.isEmpty()) "" else n.outer.split('/').joinToString("/") { ids[it] ?: it },
                lay = rekey(n.lay) { it },
                mar = rekey(n.mar) { enc ->
                    val m = LayMar.decode(enc)
                    if (m.rh.isEmpty() && m.rv.isEmpty()) enc else m.copy(rh = ref(m.rh), rv = ref(m.rv)).encode()
                },
                action = action,
            )
        }
    }

    /** Новый id группы с тем же хвостом "~компонент". */
    private fun newGroup(old: String): String =
        newId() + if (old.contains(ComponentDef.TAG)) ComponentDef.TAG + old.substringAfter(ComponentDef.TAG) else ""

    private fun List<Node>.moved(dx: Float, dy: Float) =
        if (dx == 0f && dy == 0f) this else map { it.copy(x = it.x + dx, y = it.y + dy) }

    /**
     * Слои из листа [srcW] x [srcH] для вставки в лист [dstW] x [dstH] поверх [present]. Размер в dp сохраняется,
     * место на листе - относительно его центра; точную копию поверх оригинала сдвигает в сторону.
     * [pages] - экраны проекта назначения: переходы на них сохраняются.
     */
    fun paste(nodes: List<Node>, srcW: Float, srcH: Float, dstW: Float, dstH: Float, tone: Tone, present: List<Node>,
              pages: Set<String> = emptySet()): List<Node> {
        if (nodes.isEmpty()) return nodes
        val known = present.mapTo(HashSet()) { it.id } + pages
        var out = reid(nodes, known = known)
        val before = boundsOf(out) ?: return out
        var k = typeScaleFactor(dstW, dstH) / typeScaleFactor(srcW, srcH)
        // большой блок не должен вылезти за лист только из-за вставки
        if (before.w <= srcW && before.w * k > dstW) k = dstW / before.w
        if (before.h <= srcH && before.h * k > dstH) k = min(k, dstH / before.h)
        if (abs(k - 1f) > 0.001f) out = out.scaledBy(k, before.l, before.t)
        val b = boundsOf(out) ?: return out
        var x = before.cx / srcW * dstW - b.w / 2f
        var y = before.cy / srcH * dstH - b.h / 2f
        if (b.w <= dstW) x = x.coerceIn(0f, dstW - b.w)
        if (b.h <= dstH) y = y.coerceIn(0f, dstH - b.h)
        val step = 16f * typeScaleFactor(dstW, dstH)
        var tries = 0
        while (tries++ < 20 && present.any { p -> out.any { abs(p.x - (it.x + x - b.l)) < 0.5f && abs(p.y - (it.y + y - b.t)) < 0.5f && p.kind == it.kind && abs(p.w - it.w) < 0.5f } }) {
            x += step; y += step
        }
        return out.moved(x - b.l, y - b.t).withTone(tone)
    }

    /**
     * Экраны [screens] (имя и слои) с листа [srcW] x [srcH] - в проект с листом [dstW] x [dstH]: целиком
     * вписываются и центруются. Переходы между копируемыми экранами продолжают работать.
     */
    fun screens(screens: List<Page>, srcW: Float, srcH: Float, dstW: Float, dstH: Float, tone: Tone,
                known: Set<String> = emptySet()): List<Page> {
        val pageIds = screens.associate { it.id to newId() }
        val k = min(dstW / srcW, dstH / srcH)
        val dx = (dstW - srcW * k) / 2f
        val dy = (dstH - srcH * k) / 2f
        return screens.map { p ->
            var list = reid(p.nodes, pages = pageIds, known = known)
            if (abs(k - 1f) > 0.001f) list = list.scaledBy(k, 0f, 0f)
            p.copy(id = pageIds.getValue(p.id), nodes = list.moved(dx, dy).withTone(tone))
        }
    }

    /** Копируемые слои: группы, выделенные не целиком, снимаются (как при дублировании). */
    fun cut(all: List<Node>, ids: Set<String>): List<Node> {
        val whole = HashSet<String>()
        val partial = HashSet<String>()
        for (n in all) for (g in n.levels) if (n.id in ids) whole.add(g) else partial.add(g)
        whole.removeAll(partial)
        return all.filter { it.id in ids }.map { n ->
            val levels = n.levels.filter { it in whole }
            n.copy(group = levels.lastOrNull().orEmpty(), outer = levels.dropLast(1).joinToString("/"))
        }
    }

    // ------------------------------------------------------------ свои компоненты

    /** Выделенное -> заготовка: в dp, левый верхний угол в нуле. [k] - во сколько раз лист увеличивает компоненты при вставке. */
    fun normalize(nodes: List<Node>, k: Float): List<Node> {
        val b = boundsOf(nodes) ?: return emptyList()
        return nodes.moved(-b.l, -b.t).scaledBy(1f / k, 0f, 0f)
    }

    /**
     * Слои своей заготовки в точке ([ox], [oy]) одной группой [group] (как у встроенных компонентов).
     * Вложенные группы сохраняются; общая для всех слоёв внешняя группа заменяется на [group].
     */
    fun instance(nodes: List<Node>, ox: Float, oy: Float, group: String, tone: Tone): List<Node> {
        val copy = reid(nodes).moved(ox, oy).withTone(tone)
        if (group.isEmpty()) return copy
        val top = copy.firstOrNull()?.topGroup.orEmpty()
        val common = top.isNotEmpty() && copy.all { it.topGroup == top }
        fun swap(s: String) = if (common) s.replace(top, group) else s
        return copy.map { n ->
            val inner = if (common) n.levels.drop(1) else n.levels
            val levels = listOf(group) + inner
            n.copy(group = levels.last(), outer = levels.dropLast(1).joinToString("/"), lay = swap(n.lay), mar = swap(n.mar))
        }
    }
}
