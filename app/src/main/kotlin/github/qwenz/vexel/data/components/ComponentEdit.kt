package github.qwenz.vexel.data

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Настройка готового компонента (любой группы слоёв): подписи, цвета, размер, скругление, части, значки,
 * состояние (вкл/выкл, положение ползунка, выбранный пункт) и данные диаграмм, рейтинга, календаря.
 * Все функции чистые: получают слои листа и возвращают новые. Компонент - слои с одной [Node.group].
 */
object ComponentEdit {
    fun members(all: List<Node>, group: String): List<Node> = all.filter { it.group == group }

    /** Id заготовки, из которой вставлена группа ("" - обычная группа). */
    fun defId(group: String): String = group.substringAfter(ComponentDef.TAG, "")

    /** Настраивать можно вставленный компонент и любую группу хотя бы из двух слоёв. */
    fun canEdit(all: List<Node>, group: String): Boolean {
        if (group.isEmpty()) return false
        val n = all.count { it.group == group }
        return n >= 2 || (n == 1 && defId(group).isNotEmpty())
    }

    private fun mapGroup(all: List<Node>, group: String, f: (Node) -> Node): List<Node> = all.map { if (it.group == group) f(it) else it }

    // ------------------------------------------------------------------ подписи

    /** Подписи компонента сверху вниз и слева направо (у клавиатуры и календаря их слишком много - только первые). */
    fun texts(all: List<Node>, group: String): List<Node> =
        members(all, group).filter { it.kind == NodeKind.TEXT }.sortedWith(compareBy({ (it.cy / 8f).roundToInt() }, { it.x }))

    /** Самый маленький слой-подложка под подписью. */
    private fun host(g: List<Node>, t: Node): Node? = g.filter {
        it.kind != NodeKind.TEXT && it.id != t.id && !it.widget.startsWith("pick:") &&
            t.cx >= it.x && t.cx <= it.x + it.w && t.cy >= it.y && t.cy <= it.y + it.h && it.h >= t.h * 0.8f
    }.minByOrNull { it.w * it.h }

    /**
     * Новый текст подписи. Выравнивание сохраняется (по центру, слева или справа), а если подпись перестала помещаться
     * в свою кнопку или пузырь, подложка расширяется.
     */
    fun setText(all: List<Node>, group: String, id: String, value: String): List<Node> {
        val g = members(all, group)
        val t = g.firstOrNull { it.id == id } ?: return all
        val made = t.copy(text = value, name = if (t.name == t.text) value else t.name, spans = if (value == t.text) t.spans else "").withTextSize()
        if (t.fixW || t.fixH) return all.map { if (it.id == id) made else it }
        val h = host(g, t)
        val eps = t.fontSize * 0.2f
        val centered = h != null && abs(t.cx - (h.x + h.w / 2f)) <= maxOf(eps, h.w * 0.02f)
        val right = !centered && h != null && (h.x + h.w) - (t.x + t.w) < t.x - h.x && (h.x + h.w) - (t.x + t.w) < h.w * 0.15f
        val x = when {
            centered -> t.cx - made.w / 2f
            right -> t.x + t.w - made.w
            else -> t.x
        }
        val res = made.copy(x = x, y = t.cy - made.h / 2f)
        var grown: Node? = null
        // расширяем только подложку с одной подписью в строке: кнопка, чип, пузырь сообщения
        if (h != null && g.none { it.id != id && it.kind == NodeKind.TEXT && host(g, it)?.id == h.id && abs(it.cy - t.cy) < t.h / 2f }) {
            if (centered) {
                val pad = maxOf(0f, minOf((h.w - t.w) / 2f, t.fontSize))
                val need = res.w + 2 * pad
                if (need > h.w) grown = h.copy(x = h.x - (need - h.w) / 2f, w = need)
            } else if (!right && h.kind == NodeKind.RECT) {
                val pad = maxOf(0f, minOf(t.x - h.x, (h.x + h.w) - (t.x + t.w)))
                val need = res.x + res.w + pad - h.x
                if (need > h.w) grown = h.copy(w = need)
            }
        }
        return all.map { if (it.id == id) res else if (grown != null && it.id == grown.id) grown else it }
    }

    // ------------------------------------------------------------------ цвета

    fun colors(all: List<Node>, group: String): List<Int> = ProjectColors.used(members(all, group).filter { it.visible }).map { it.first }

    fun recolor(all: List<Node>, group: String, from: Int, to: Int): List<Node> {
        val done = ProjectColors.replace(members(all, group), from, to).associateBy { it.id }
        return all.map { done[it.id] ?: it }
    }

    // ------------------------------------------------------------------ размер

    fun bounds(all: List<Node>, group: String): Box? = boundsOf(members(all, group))

    /** Увеличить или уменьшить компонент целиком, центр остаётся на месте. */
    fun scale(all: List<Node>, group: String, k: Float): List<Node> {
        val b = bounds(all, group) ?: return all
        if (k <= 0f || abs(k - 1f) < 1e-4f) return all
        val done = members(all, group).scaledBy(k, b.cx, b.cy).associateBy { it.id }
        return all.map { done[it.id] ?: it }
    }

    /** Главная подложка: самый большой прямоугольник, занимающий почти всю ширину компонента. */
    fun container(all: List<Node>, group: String): Node? {
        val g = members(all, group)
        val b = boundsOf(g) ?: return null
        return g.filter { it.kind == NodeKind.RECT && it.w >= b.w * 0.8f && it.h >= b.h * 0.5f }.maxByOrNull { it.w * it.h }
    }

    /**
     * Сделать компонент шире или уже без растягивания значков и текста: подложки во всю ширину тянутся,
     * то, что стояло справа, едет за правым краем, то, что по центру, остаётся по центру.
     */
    fun stretch(all: List<Node>, group: String, width: Float): List<Node> {
        if (PickItems.canEdit(all, group) && PickItems.size(all, group) != null) return PickItems.setWidth(all, group, width)
        val g = members(all, group)
        val b = boundsOf(g) ?: return all
        val w = width.coerceAtLeast(24f)
        val d = w - b.w
        if (abs(d) < 0.01f || b.w <= 0f) return all
        val left = b.cx - w / 2f
        return mapGroup(all, group) { n ->
            val from = n.x - b.l
            val mid = (n.cx - b.l) / b.w
            when {
                n.kind != NodeKind.TEXT && n.w >= b.w * 0.6f -> n.copy(x = left + from, w = (n.w + d).coerceAtLeast(1f))
                mid > 0.6f -> n.copy(x = left + from + d)
                mid >= 0.4f -> n.copy(x = left + from + d / 2f)
                else -> n.copy(x = left + from)
            }
        }
    }

    // ------------------------------------------------------------------ скругление

    /** Слой, у которого настраивается скругление: самый большой прямоугольник. */
    private fun rounded(all: List<Node>, group: String): Node? =
        members(all, group).filter { it.kind == NodeKind.RECT && it.visible && minOf(it.w, it.h) >= 8f }.maxByOrNull { it.w * it.h }

    /** Скругление подложки 0..1 (1 - полностью круглые края), null - скруглять нечего. */
    fun roundness(all: List<Node>, group: String): Float? {
        val n = rounded(all, group) ?: return null
        return (n.corner / (minOf(n.w, n.h) / 2f)).coerceIn(0f, 1f)
    }

    fun setRoundness(all: List<Node>, group: String, value: Float): List<Node> {
        val main = rounded(all, group) ?: return all
        val v = value.coerceIn(0f, 1f)
        fun half(n: Node) = minOf(n.w, n.h) / 2f
        val was = minOf(main.corner, half(main))
        // вместе с подложкой меняются прямоугольники с таким же скруглением (вторая кнопка, выделение)
        return mapGroup(all, group) { n ->
            if (n.id == main.id || (n.kind == NodeKind.RECT && minOf(n.w, n.h) >= 8f && abs(minOf(n.corner, half(n)) - was) < 0.5f))
                n.copy(corner = half(n) * v, cornerTok = 0f)
            else n
        }
    }

    // ------------------------------------------------------------------ части

    data class Part(val key: String, val name: String, val kind: NodeKind, val visible: Boolean, val ids: List<String>)

    /** Части компонента для показа и скрытия: слои с одинаковым названием идут одной частью. */
    fun parts(all: List<Node>, group: String): List<Part> {
        val map = LinkedHashMap<String, MutableList<Node>>()
        for (n in members(all, group)) {
            val key = when {
                n.kind == NodeKind.TEXT -> "t:" + n.id
                n.name.isNotBlank() -> "n:" + n.name
                else -> "k:" + n.kind.name
            }
            map.getOrPut(key) { mutableListOf() }.add(n)
        }
        return map.map { (key, l) ->
            val f = l.first()
            Part(key, if (f.kind == NodeKind.TEXT) f.text else f.name, f.kind, l.any { it.visible }, l.map { it.id })
        }
    }

    /** Показать или скрыть часть; последнюю видимую часть скрыть нельзя. */
    fun setVisible(all: List<Node>, group: String, part: Part, visible: Boolean): List<Node> {
        val ids = part.ids.toSet()
        if (!visible && members(all, group).none { it.visible && it.id !in ids }) return all
        return all.map { if (it.id in ids) it.copy(visible = visible) else it }
    }

    // ------------------------------------------------------------------ значки

    private fun isIcon(n: Node, iconName: String) = n.name == iconName && (n.kind == NodeKind.PATH || n.kind == NodeKind.ELLIPSE || n.kind == NodeKind.RECT)

    /** Значки компонента: пересекающиеся слои с названием 'значок' собраны в один. Пункты вкладок настраиваются отдельно. */
    fun icons(all: List<Node>, group: String, iconName: String): List<List<String>> {
        val list = members(all, group).filter { isIcon(it, iconName) && !it.widget.startsWith("pick:") }
        val clusters = ArrayList<Pair<Box, MutableList<Node>>>()
        for (n in list) {
            var box = n.bounds()
            val mine = mutableListOf(n)
            val it = clusters.iterator()
            while (it.hasNext()) {
                val (b, l) = it.next()
                if (b.l <= box.r + 1f && box.l <= b.r + 1f && b.t <= box.b + 1f && box.t <= b.b + 1f) {
                    box = box.union(b); mine.addAll(l); it.remove()
                }
            }
            clusters.add(box to mine)
        }
        return clusters.sortedWith(compareBy({ it.first.t }, { it.first.l })).map { c -> c.second.map { it.id } }
    }

    /** Заменить значок (слои [ids]) на значок [name] из набора: размер и цвет остаются прежними. */
    fun swapIcon(all: List<Node>, tone: Tone, ids: List<String>, style: String, name: String, fill: Boolean): List<Node>? {
        val set = ids.toSet()
        val old = all.filter { it.id in set }
        if (old.isEmpty()) return null
        val b = boundsOf(old) ?: return null
        val first = old.first()
        val made = IconNodes.make(tone, name, first.group, b.cx, b.cy, 100f, 0, fill, style) ?: return null
        val nb = boundsOf(made) ?: return null
        if (nb.w <= 0f || nb.h <= 0f) return null
        val k = minOf(b.w / nb.w, b.h / nb.h)
        // цвет берём из заливки, а у контурных значков - из обводки
        val filled = (first.fill ushr 24) != 0
        val color = if (filled) first.fill else first.stroke
        val token = if (filled) first.fillToken else first.strokeToken
        val repl = made.map { n ->
            val ncx = b.cx + (n.cx - nb.cx) * k
            val ncy = b.cy + (n.cy - nb.cy) * k
            val nw = n.w * k; val nh = n.h * k
            val stroked = (n.fill ushr 24) == 0
            n.copy(x = ncx - nw / 2f, y = ncy - nh / 2f, w = nw, h = nh, widget = first.widget, outer = first.outer,
                fill = if (stroked) 0 else color, fillToken = if (stroked) -1 else token,
                stroke = if (stroked) color else 0, strokeToken = if (stroked) token else -1,
                opacity = first.opacity, group = first.group, strokeWidth = n.strokeWidth * k, name = first.name)
        }
        val at = all.indexOfFirst { it.id == first.id }
        val res = ArrayList<Node>(all.size + repl.size)
        for ((i, n) in all.withIndex()) {
            if (i == at) res.addAll(repl)
            if (n.id !in set) res.add(n)
        }
        return res
    }

    // ------------------------------------------------------------------ состояние (как в режиме 'Играть')

    /** Интерактивная часть компонента: переключатель, ползунок, прогресс, выбор пункта, счётчик. */
    fun widget(all: List<Node>, group: String): PlayMode.Widget? =
        PlayMode.widgets(members(all, group)).firstOrNull { it.kind != "press" && it.kind != "spin" }

    fun setState(all: List<Node>, tone: Tone, group: String, value: Float): List<Node> =
        PlayMode.apply(all, mapOf(group to value), tone)

    // ------------------------------------------------------------------ данные

    sealed class Data {
        data class Donut(val values: List<Int>) : Data()
        data class Bars(val values: List<Int>, val highlight: Int, val labels: List<String>) : Data()
        data class Rating(val count: Int, val value: Int) : Data()
        data class Calendar(val year: Int, val month: Int, val day: Int) : Data()
        data class Skeleton(val lines: Int) : Data()
        data class Steps(val count: Int, val current: Int, val names: List<String>) : Data()
        data class Keyboard(val lang: String) : Data()
    }

    private const val ARC_UNIT = 72f

    /** Угол точки контура на окружности, доля оборота от верха по часовой. */
    private fun turn(x: Float, y: Float): Float {
        val a = atan2((y - 0.5f).toDouble(), (x - 0.5f).toDouble()) / (2 * Math.PI) + 0.25
        return ((a + 1.0) % 1.0).toFloat()
    }

    private fun arcShare(n: Node): Float {
        val nums = n.path.split(' ').mapNotNull { it.toFloatOrNull() }
        if (nums.size < 4) return 0f
        val from = turn(nums[0], nums[1])
        val to = turn(nums[nums.size - 2], nums[nums.size - 1])
        var share = (to - from + 1f) % 1f
        val segments = nums.size / 2 - 1
        // почти полный круг: начало и конец совпадают
        if (segments > ARC_UNIT / 2 && share < 0.01f) share = 1f
        return share
    }

    private fun texts0(g: List<Node>) = g.filter { it.kind == NodeKind.TEXT }

    fun data(all: List<Node>, group: String): Data? {
        val g = members(all, group)
        if (g.isEmpty()) return null
        return when (defId(group)) {
            "kit-donut" -> {
                val arcs = g.filter { it.kind == NodeKind.PATH }
                val track = arcs.size > 1 && arcShare(arcs[0]) > 0.99f
                val parts = if (track) arcs.drop(1) else arcs
                if (parts.isEmpty()) null else Data.Donut(parts.map { (arcShare(it) * 100f).roundToInt() })
            }
            "kit-bar-chart" -> {
                val bars = barNodes(g)
                val card = g.firstOrNull { it.kind == NodeKind.RECT } ?: return null
                if (bars.isEmpty()) return null
                val k = card.w / 328f
                val values = bars.map { (it.h / k / DesignKit.BAR_MAX * 100f).roundToInt().coerceIn(0, 100) }
                // выделенный - тот, чей цвет отличается от большинства
                val common = bars.groupingBy { it.fill }.eachCount().maxByOrNull { it.value }?.key
                val hi = if (bars.size < 2) 0 else bars.indexOfFirst { it.fill != common }
                val labels = bars.map { b ->
                    texts0(g).filter { it.cy > b.y + b.h && abs(it.cx - b.cx) < b.w }.minByOrNull { it.cy }?.text ?: ""
                }
                Data.Bars(values, hi, labels)
            }
            "kit-rating" -> {
                val stars = g.filter { it.kind == NodeKind.PATH }.sortedBy { it.x }
                if (stars.isEmpty()) return null
                val on = stars.first().fill
                val value = if (stars.all { it.fill == on } && stars.first().fillToken == Tok.OUTLINE_VARIANT) 0
                else stars.count { it.fill == on }
                Data.Rating(stars.size, value)
            }
            "kit-calendar" -> {
                val head = texts0(g).firstOrNull { it.text.substringBefore(' ') in DesignKit.months } ?: return null
                val month = DesignKit.months.indexOf(head.text.substringBefore(' '))
                val year = head.text.substringAfter(' ').trim().toIntOrNull() ?: return null
                val dot = g.firstOrNull { it.kind == NodeKind.ELLIPSE && it.visible }
                val day = dot?.let { d -> texts0(g).firstOrNull { abs(it.cx - d.cx) < d.w / 2f && abs(it.cy - d.cy) < d.h / 2f }?.text?.toIntOrNull() } ?: 0
                Data.Calendar(year, month, day)
            }
            "kit-skeleton" -> Data.Skeleton(g.count { it.kind == NodeKind.RECT })
            "stepper" -> {
                val circles = g.filter { it.kind == NodeKind.ELLIPSE }.sortedBy { it.x }
                if (circles.isEmpty()) return null
                val ring = circles.indexOfFirst { (it.fill ushr 24) == 0 }
                // кольцо - текущий шаг; без кольца всё пройдено
                val current = if (ring >= 0) ring else circles.size
                val names = circles.map { c -> texts0(g).filter { it.cy > c.y + c.h && abs(it.cx - c.cx) < c.w * 1.5f }.minByOrNull { abs(it.cx - c.cx) }?.text ?: "" }
                Data.Steps(circles.size, current, names)
            }
            "kit-keyboard" -> Data.Keyboard(if (texts0(g).any { it.text == "й" }) "ru" else "en")
            else -> null
        }
    }

    private fun barNodes(g: List<Node>): List<Node> = g.filter { it.kind == NodeKind.RECT }.drop(1).sortedBy { it.x }

    /** Заготовка с данными [d] в точке 0,0 в dp; [g] - нынешние слои (из них берутся свои надписи). */
    private fun build(tone: Tone, group: String, d: Data, cur: Data, g: List<Node>): List<Node> = when (d) {
        is Data.Donut -> {
            val texts = texts0(g)
            var label = texts.firstOrNull()?.text ?: ""
            // подпись в центре следует за первой долей, пока в ней проценты
            if (d !== cur && label.matches(Regex("\\d{1,3}%"))) label = "${d.values.firstOrNull() ?: 0}%"
            DesignKit.donut(tone, group, 0f, 0f, d.values.take(5).ifEmpty { listOf(0) }, label, texts.getOrNull(1)?.text ?: "done")
        }
        is Data.Bars -> {
            val n = d.values.size.coerceIn(1, 12)
            val labels = (0 until n).map { d.labels.getOrElse(it) { i -> (i + 1).toString() } }
            val title = texts0(g).minByOrNull { it.y }?.text
            DesignKit.barChart(tone, group, 0f, 0f, d.values.take(n), d.highlight.coerceIn(-1, n - 1), labels).map { m ->
                if (title != null && m.kind == NodeKind.TEXT && m.text == "Weekly activity") m.copy(text = title, name = title).withTextSize() else m
            }
        }
        is Data.Rating -> d.count.coerceIn(1, 10).let { n -> DesignKit.rating(tone, group, 0f, 0f, n, d.value.coerceIn(0, n)) }
        is Data.Calendar -> DesignKit.calendar(tone, group, 0f, 0f, d.year, d.month, d.day.coerceIn(0, DesignKit.monthShape(d.year, d.month).first))
        is Data.Skeleton -> DesignKit.skeleton(tone, group, 0f, 0f, d.lines.coerceIn(1, 8))
        is Data.Steps -> d.count.coerceIn(2, 6).let { n -> MoreComponents.stepper(tone, group, 0f, 0f, n, d.current.coerceIn(0, n), d.names) }
        is Data.Keyboard -> DesignKit.keyboard(tone, group, 0f, 0f, d.lang)
    }

    /** Опорный слой (по нему совмещаются старое и новое) и его ширина в заготовке. */
    private fun anchor(d: Data, nodes: List<Node>): Pair<Node, Float>? = when (d) {
        is Data.Donut -> nodes.firstOrNull { it.kind == NodeKind.PATH }?.let { it to 136f }
        is Data.Bars -> nodes.firstOrNull { it.kind == NodeKind.RECT }?.let { it to 328f }
        is Data.Rating -> nodes.filter { it.kind == NodeKind.PATH }.minByOrNull { it.x }?.let { it to 24f }
        is Data.Calendar -> nodes.firstOrNull { it.kind == NodeKind.RECT }?.let { it to 328f }
        is Data.Skeleton -> nodes.firstOrNull { it.kind == NodeKind.ELLIPSE }?.let { it to 56f }
        is Data.Steps -> nodes.filter { it.kind == NodeKind.ELLIPSE }.minByOrNull { it.x }?.let { it to 28f }
        is Data.Keyboard -> nodes.firstOrNull { it.kind == NodeKind.RECT }?.let { it to 360f }
    }

    private fun paintKey(n: Node) = Triple(n.kind, n.fill, n.stroke)

    /**
     * Перерисовать компонент с новыми данными: место, размер, свои цвета, шрифт, тени и скрытые части сохраняются.
     */
    fun setData(all: List<Node>, tone: Tone, group: String, data: Data): List<Node> {
        val g = members(all, group)
        val cur = data(all, group) ?: return all
        if (cur::class != data::class) return all
        val (old, unit) = anchor(cur, g) ?: return all
        val k = old.w / unit
        if (k <= 0f) return all
        val made = build(tone, group, data, cur, g)
        val (fresh, _) = anchor(data, made) ?: return all
        val scaled = made.scaledBy(k, 0f, 0f)
        val at0 = scaled[made.indexOf(fresh)]
        val dx = old.x - at0.x
        val dy = old.y - at0.y
        // как выглядел каждый цвет заготовки в старой группе
        val pool = g.groupBy { it.kind }.mapValues { ArrayDeque(it.value) }
        val look = HashMap<Triple<NodeKind, Int, Int>, Node>()
        for (w in build(tone, group, cur, cur, g)) {
            val o = pool[w.kind]?.removeFirstOrNull() ?: continue
            look.putIfAbsent(paintKey(w), o)
        }
        val hidden = g.filter { !it.visible }.map { it.kind to it.name }.toSet() - g.filter { it.visible }.map { it.kind to it.name }.toSet()
        val ids = g.groupBy { it.kind }.mapValues { e -> ArrayDeque(e.value.map { it.id }) }
        val res = scaled.map { n ->
            val src = look[paintKey(n)]
            var r = if (src == null) n else src.copy(
                name = n.name, x = n.x, y = n.y, w = n.w, h = n.h, path = n.path, text = n.text, fontSize = n.fontSize,
                corner = n.corner, strokeWidth = n.strokeWidth, textTok = 0f, spans = "", widget = n.widget,
            )
            if (r.kind == NodeKind.TEXT && src != null) {
                val t = r.withTextSize()
                r = t.copy(x = n.x + n.w / 2f - t.w / 2f, y = n.y + n.h / 2f - t.h / 2f)
                // подписи, выровненные по левому краю, остаются у своего края
                if (n.x + n.w / 2f < old.w * 0.5f && isLeftLabel(data, n.text)) r = r.copy(x = n.x)
            }
            r.copy(
                x = r.x + dx, y = r.y + dy, id = ids[r.kind]?.removeFirstOrNull() ?: n.id, group = group,
                outer = old.outer, lay = old.lay, mar = old.mar, visible = (r.kind to r.name) !in hidden,
            )
        }
        val at = all.indexOfFirst { it.group == group }
        val out = ArrayList<Node>(all.size + res.size)
        for ((i, n) in all.withIndex()) {
            if (i == at) out.addAll(res)
            if (n.group != group) out.add(n)
        }
        return out
    }

    /** Заголовки диаграммы и календаря стоят у левого края. */
    private fun isLeftLabel(d: Data, text: String): Boolean =
        (d is Data.Bars && text !in d.labels) || (d is Data.Calendar && text.substringBefore(' ') in DesignKit.months)
}
