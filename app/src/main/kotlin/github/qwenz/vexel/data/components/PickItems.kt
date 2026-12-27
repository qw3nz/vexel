package github.qwenz.vexel.data

/**
 * Правка пунктов у компонентов-выборов (таб-бар, сегменты): добавить или убрать пункт, пункты перераскладываются поровну.
 * Пункт - слои с ролью 'pick:i<номер>/...'; контейнер - самый широкий слой группы без роли; индикатор - роль 'pick:ind...'.
 */
object PickItems {
    private fun idx(n: Node): Int = if (n.widget.startsWith("pick:i") && !n.widget.startsWith("pick:ind"))
        n.widget.substringAfter("pick:i").substringBefore('/').toIntOrNull() ?: -1 else -1

    fun count(all: List<Node>, group: String): Int =
        all.filter { it.group == group }.map { idx(it) }.filter { it >= 0 }.distinct().size

    fun canEdit(all: List<Node>, group: String): Boolean = group.isNotEmpty() && count(all, group) >= 1

    private fun relayout(all: List<Node>, group: String): List<Node> {
        val g = all.filter { it.group == group }
        val container = g.filter { it.widget.isEmpty() }.maxByOrNull { it.w } ?: return all
        val items = g.filter { idx(it) >= 0 }.groupBy { idx(it) }.toSortedMap()
        if (items.isEmpty()) return all
        val pad = 4f
        val step = (container.w - 2 * pad) / items.size
        val moved = HashMap<String, Node>()
        var k = 0
        for ((_, list) in items) {
            val b = boundsOf(list) ?: continue
            val dx = container.x + pad + step * (k + 0.5f) - b.cx
            for (n in list) moved[n.id] = n.copy(x = n.x + dx)
            k++
        }
        for (n in g) if (n.widget.startsWith("pick:ind")) moved[n.id] = n.copy(w = step, x = container.x + pad)
        return all.map { moved[it.id] ?: it }
    }

    fun add(all: List<Node>, group: String): List<Node> {
        val g = all.filter { it.group == group }
        val items = g.filter { idx(it) >= 0 }.groupBy { idx(it) }.toSortedMap()
        val last = items.entries.lastOrNull() ?: return all
        val next = last.key + 1
        val copies = last.value.map { n ->
            val w = "pick:i$next" + n.widget.substringAfter("pick:i${last.key}")
            val title = if (n.kind == NodeKind.TEXT) n.copy(text = github.qwenz.vexel.i18n.tr("tab_item", next + 1), name = github.qwenz.vexel.i18n.tr("tab_item", next + 1)) else n
            title.copy(id = newId(), widget = w)
        }
        val at = all.indexOfLast { it.id == last.value.last().id } + 1
        return relayout(all.toMutableList().also { it.addAll(at, copies) }, group)
    }

    fun remove(all: List<Node>, group: String): List<Node> {
        val g = all.filter { it.group == group }
        val items = g.filter { idx(it) >= 0 }.groupBy { idx(it) }.toSortedMap()
        if (items.size <= 2) return all
        val ids = items.entries.last().value.map { it.id }.toSet()
        return relayout(all.filter { it.id !in ids }, group)
    }

    /** Приводит число пунктов к [target] (2..8): добавляет или убирает пункты с конца. */
    fun setCount(all: List<Node>, group: String, target: Int): List<Node> {
        var l = all
        var c = count(l, group)
        val want = target.coerceIn(2, 8)
        var guard = 12
        while (c != want && guard-- > 0) {
            val next = if (c < want) add(l, group) else remove(l, group)
            val nc = count(next, group)
            if (nc == c) break
            l = next; c = nc
        }
        return l
    }

    private fun container(all: List<Node>, group: String): Node? =
        all.filter { it.group == group && it.widget.isEmpty() }.maxByOrNull { it.w }

    /** Размеры контейнера (ширина, высота); null - это не компонент-выбор. */
    fun size(all: List<Node>, group: String): Pair<Float, Float>? = container(all, group)?.let { it.w to it.h }

    /** Ширина компонента: пункты перераскладываются в новую ширину, сами не растягиваются. Центр остаётся на месте. */
    fun setWidth(all: List<Node>, group: String, width: Float): List<Node> {
        val c = container(all, group) ?: return all
        val w = width.coerceAtLeast(40f)
        val moved = all.map { if (it.id == c.id) it.copy(x = c.x + (c.w - w) / 2f, w = w) else it }
        return relayout(moved, group)
    }

    /** Высота компонента: контейнер, пункты (вместе с иконками и подписями) и индикатор растут пропорционально. */
    fun setHeight(all: List<Node>, group: String, height: Float): List<Node> {
        val c = container(all, group) ?: return all
        val h = height.coerceAtLeast(16f)
        if (kotlin.math.abs(h - c.h) < 0.01f) return all
        val k = h / c.h
        val cy = c.y + c.h / 2f
        val out = all.map { n ->
            if (n.group != group) return@map n
            when {
                n.id == c.id -> n.copy(y = cy - h / 2f, h = h, corner = if (n.corner >= c.h / 2f - 0.5f) h / 2f else n.corner * k)
                n.widget.startsWith("pick:ind") -> {
                    val ncy = cy + (n.y + n.h / 2f - cy) * k
                    val nh = n.h * k
                    n.copy(y = ncy - nh / 2f, h = nh, corner = if (n.corner >= n.h / 2f - 0.5f) nh / 2f else n.corner * k)
                }
                idx(n) >= 0 -> {
                    val ncx = n.x + n.w / 2f
                    val ncy = cy + (n.y + n.h / 2f - cy) * k
                    if (n.kind == NodeKind.TEXT) {
                        val t = n.copy(fontSize = n.fontSize * k, textTok = 0f).withTextSize()
                        t.copy(x = ncx - t.w / 2f, y = ncy - t.h / 2f)
                    } else {
                        val nw = n.w * k; val nh = n.h * k
                        n.copy(x = ncx - nw / 2f, y = ncy - nh / 2f, w = nw, h = nh, corner = n.corner * k, strokeWidth = n.strokeWidth * k)
                    }
                }
                else -> n
            }
        }
        return relayout(out, group)
    }

    private fun isIcon(n: Node) = n.kind == NodeKind.PATH || (n.kind == NodeKind.ELLIPSE && n.name == "icon")

    /** У пункта [item] есть иконка, которую можно заменить. */
    fun hasIcon(all: List<Node>, group: String, item: Int): Boolean = all.any { it.group == group && idx(it) == item && isIcon(it) }

    /** Заменяет иконку пункта [item] на иконку [name] из набора: размер, цвет, роль и порядок слоёв остаются прежними. */
    fun swapIcon(all: List<Node>, tone: Tone, group: String, item: Int, style: String, name: String, fill: Boolean): List<Node>? {
        val old = all.filter { it.group == group && idx(it) == item && isIcon(it) }
        if (old.isEmpty()) return null
        val b = boundsOf(old) ?: return null
        val made = IconNodes.make(tone, name, group, b.cx, b.cy, 100f, 0, fill, style) ?: return null
        val nb = boundsOf(made) ?: return null
        if (nb.w <= 0f || nb.h <= 0f) return null
        val k = kotlin.math.min(b.w / nb.w, b.h / nb.h)
        val first = old.first()
        val repl = made.map { n ->
            val ncx = b.cx + (n.x + n.w / 2f - nb.cx) * k
            val ncy = b.cy + (n.y + n.h / 2f - nb.cy) * k
            val nw = n.w * k; val nh = n.h * k
            n.copy(x = ncx - nw / 2f, y = ncy - nh / 2f, w = nw, h = nh, widget = first.widget, fill = first.fill, fillToken = first.fillToken,
                opacity = first.opacity, group = group, strokeWidth = n.strokeWidth * k)
        }
        val at = all.indexOfFirst { it.id == first.id }
        val ids = old.map { it.id }.toSet()
        val res = ArrayList<Node>(all.size + repl.size)
        for ((i, n) in all.withIndex()) {
            if (i == at) res.addAll(repl)
            if (n.id !in ids) res.add(n)
        }
        return res
    }
}
