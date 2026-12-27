package github.qwenz.vexel.data

import kotlin.math.max

/**
 * Раскладки групп в духе Android: linear (по вертикали или горизонтали) и frame.
 * Раскладка хранится у слоёв группы в [Node.lay] ("id группы=параметры", несколько через '|'), а отступы и вес каждого
 * элемента раскладки - в [Node.mar] ("id элемента=параметры"). Элемент раскладки - слой или вложенная группа.
 */
data class LaySpec(
    /** 'v' - Linear по вертикали, 'h' - Linear по горизонтали, 'f' - Frame (положение по gravity), 'r' - Relative (привязки к родителю и соседям). */
    val dir: Char = 'v',
    val gap: Float = 8f,
    val pl: Float = 0f, val pt: Float = 0f, val pr: Float = 0f, val pb: Float = 0f,
    /** Поперёк: 0 - к началу, 1 - по центру, 2 - к концу, 3 - растянуть. */
    val align: Int = 0,
    /** Вдоль, когда размер контейнера задан: 0 - к началу, 1 - по центру, 2 - к концу, 3 - space-between. */
    val just: Int = 0,
    /** Размер контейнера; 0 - по содержимому (wrap_content). */
    val w: Float = 0f, val h: Float = 0f,
    /** Левый верхний угол контейнера и угол охвата слоёв после последней раскладки (NaN - ещё не считалась). По сдвигу охвата видно, что группу перетащили. */
    val ax: Float = Float.NaN, val ay: Float = Float.NaN, val bx: Float = Float.NaN, val by: Float = Float.NaN,
) {
    fun encode(): String = "$dir;${f(gap)};${f(pl)};${f(pt)};${f(pr)};${f(pb)};$align;$just;${f(w)};${f(h)};${g(ax)};${g(ay)};${g(bx)};${g(by)}"

    companion object {
        fun decode(s: String): LaySpec? {
            val p = s.split(';')
            if (p.size < 10 || p[0].isEmpty()) return null
            val d = p[0][0]
            if (d != 'v' && d != 'h' && d != 'f' && d != 'r') return null
            fun n(i: Int) = p[i].toFloatOrNull() ?: 0f
            fun q(i: Int) = p.getOrNull(i)?.toFloatOrNull() ?: Float.NaN
            return LaySpec(d, n(1), n(2), n(3), n(4), n(5), p[6].toIntOrNull() ?: 0, p[7].toIntOrNull() ?: 0, n(8), n(9), q(10), q(11), q(12), q(13))
        }
    }
}

/** Отступы (margin), вес (weight) и положение в Frame (gravity: 0..8 по сетке 3x3, строка * 3 + столбец) одного элемента раскладки. */
data class LayMar(
    val l: Float = 0f, val t: Float = 0f, val r: Float = 0f, val b: Float = 0f,
    val weight: Float = 0f, val gravity: Int = 0,
    /** Фон: не участвует в раскладке, а растягивается на весь контейнер (как match_parent). */
    val free: Boolean = false,
    /**
     * Relative: привязка по горизонтали [rh] и вертикали [rv]. Пусто - к началу родителя. Горизонталь: "pS" - левый край родителя,
     * "pE" - правый, "pC" - по центру, "R:id" - справа от элемента, "L:id" - слева, "aL:id" и "aR:id" - по левому и правому краю
     * элемента, "cH:id" - по его центру. Вертикаль: "pS" "pE" "pC", "B:id" - под элементом, "A:id" - над ним,
     * "aT:id" и "aB:id" - по верхнему и нижнему краю, "cV:id" - по центру.
     */
    val rh: String = "", val rv: String = "",
) {
    val isDefault get() = l == 0f && t == 0f && r == 0f && b == 0f && weight == 0f && gravity == 0 && !free && rh.isEmpty() && rv.isEmpty()
    fun encode(): String = "${f(l)};${f(t)};${f(r)};${f(b)};${f(weight)};$gravity;${if (free) 1 else 0};$rh;$rv"

    companion object {
        fun decode(s: String): LayMar {
            val p = s.split(';')
            fun n(i: Int) = p.getOrNull(i)?.toFloatOrNull() ?: 0f
            return LayMar(n(0), n(1), n(2), n(3), n(4), p.getOrNull(5)?.toIntOrNull()?.coerceIn(0, 8) ?: 0, p.getOrNull(6) == "1", p.getOrNull(7).orEmpty(), p.getOrNull(8).orEmpty())
        }
    }
}

private fun f(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else String.format(java.util.Locale.US, "%.2f", v)
private fun g(v: Float): String = if (v.isNaN()) "" else String.format(java.util.Locale.US, "%.2f", v)

private fun entries(s: String): List<Pair<String, String>> =
    if (s.isEmpty()) emptyList() else s.split('|').mapNotNull { e -> e.indexOf('=').takeIf { it > 0 }?.let { e.substring(0, it) to e.substring(it + 1) } }

private fun join(l: List<Pair<String, String>>): String = l.joinToString("|") { "${it.first}=${it.second}" }

object Layouts {
    fun spec(n: Node, gid: String): LaySpec? = entries(n.lay).firstOrNull { it.first == gid }?.let { LaySpec.decode(it.second) }
    fun mar(n: Node, uid: String): LayMar = entries(n.mar).firstOrNull { it.first == uid }?.let { LayMar.decode(it.second) } ?: LayMar()

    /** Раскладки, увеличенные в [k] раз относительно точки (ox, oy): отступы, размеры и сохранённые углы. */
    fun scaleSpecs(lay: String, k: Float, ox: Float, oy: Float): String {
        if (lay.isEmpty() || k == 1f) return lay
        fun px(v: Float) = if (v.isNaN()) v else ox + (v - ox) * k
        fun py(v: Float) = if (v.isNaN()) v else oy + (v - oy) * k
        return join(entries(lay).map { (gid, enc) ->
            val s = LaySpec.decode(enc) ?: return@map gid to enc
            gid to s.copy(gap = s.gap * k, pl = s.pl * k, pt = s.pt * k, pr = s.pr * k, pb = s.pb * k, w = s.w * k, h = s.h * k,
                ax = px(s.ax), ay = py(s.ay), bx = px(s.bx), by = py(s.by)).encode()
        })
    }

    fun scaleMars(mar: String, k: Float): String {
        if (mar.isEmpty() || k == 1f) return mar
        return join(entries(mar).map { (id, enc) -> val m = LayMar.decode(enc); id to m.copy(l = m.l * k, t = m.t * k, r = m.r * k, b = m.b * k).encode() })
    }

    /** Копия элемента [key] раскладки [gid] (слой или вложенная группа со всем содержимым) сверху; все id группы и слоёв новые. */
    fun duplicateUnit(nodes: List<Node>, gid: String, key: String): List<Node> {
        val src = nodes.filter { unitKey(it, gid) == key }
        if (src.isEmpty()) return nodes
        val idMap = HashMap<String, String>()
        for (n in src) {
            idMap[n.id] = newId()
            val lv = n.levels
            for (g in lv.drop(lv.indexOf(gid) + 1)) if (g !in idMap) idMap[g] = newId()
        }
        fun rekey(s: String) = join(entries(s).map { (k, v) -> (idMap[k] ?: k) to v })
        val copies = src.map { n ->
            n.copy(
                id = idMap[n.id]!!,
                group = idMap[n.group] ?: n.group,
                outer = n.outer.split('/').joinToString("/") { idMap[it] ?: it },
                lay = rekey(n.lay), mar = rekey(n.mar),
            )
        }
        return nodes + copies
    }

    /** Группа с раскладкой: первая найденная в группах слоя (от внутренней). */
    fun hasAny(nodes: List<Node>) = nodes.any { it.lay.isNotEmpty() }

    /** Ключ элемента раскладки группы [gid] для слоя: вложенная группа или сам слой. */
    fun unitKey(n: Node, gid: String): String? {
        val lv = n.levels
        val i = lv.indexOf(gid)
        if (i < 0) return null
        return lv.getOrNull(i + 1) ?: n.id
    }

    /** Ставит (или снимает, если [spec] == null) раскладку группы [gid] всем её слоям. */
    fun setSpec(nodes: List<Node>, gid: String, spec: LaySpec?): List<Node> = nodes.map { n ->
        if (gid !in n.levels) n
        else {
            val rest = entries(n.lay).filter { it.first != gid }
            n.copy(lay = join(if (spec == null) rest else rest + (gid to spec.encode())))
        }
    }

    /** Отступы и вес элемента [uid] (слой или вложенная группа) в раскладке группы [gid]. */
    fun setMar(nodes: List<Node>, uid: String, m: LayMar): List<Node> = nodes.map { n ->
        if (n.id != uid && uid !in n.levels) n
        else {
            val rest = entries(n.mar).filter { it.first != uid }
            n.copy(mar = join(if (m.isDefault) rest else rest + (uid to m.encode())))
        }
    }

    /** Самая глубокая группа, общая для всех [sel], или null. */
    fun commonGroup(sel: List<Node>): String? {
        if (sel.isEmpty()) return null
        var common = sel[0].levels
        for (n in sel.drop(1)) {
            val lv = n.levels
            var k = 0
            while (k < common.size && k < lv.size && common[k] == lv[k]) k++
            common = common.take(k)
        }
        return common.lastOrNull()
    }

    private class Unit(val key: String, val nodes: List<Node>, val m: LayMar) {
        val x = nodes.minOf { it.x }; val y = nodes.minOf { it.y }
        val w = nodes.maxOf { it.x + it.w } - x; val h = nodes.maxOf { it.y + it.h } - y
        val single = nodes.size == 1 && nodes[0].kind != NodeKind.TEXT
    }

    /** Применяет все раскладки: сначала самые вложенные, чтобы внешняя видела уже готовые размеры. */
    fun relayoutAll(nodes: List<Node>): List<Node> {
        if (!hasAny(nodes)) return nodes
        val gids = LinkedHashMap<String, Int>()
        for (n in nodes) for ((gid, _) in entries(n.lay)) { val d = n.levels.indexOf(gid); if (d >= 0) gids[gid] = max(gids[gid] ?: 0, d) }
        var out = nodes
        for (gid in gids.entries.sortedByDescending { it.value }.map { it.key }) out = relayout(out, gid)
        return out
    }

    fun relayout(nodes: List<Node>, gid: String): List<Node> {
        val members = nodes.filter { gid in it.levels }
        if (members.isEmpty()) return nodes
        val spec = members.firstNotNullOfOrNull { spec(it, gid) } ?: return nodes
        val order = ArrayList<String>()
        val byKey = LinkedHashMap<String, MutableList<Node>>()
        for (n in members) { val k = unitKey(n, gid) ?: continue; if (k !in byKey) order.add(k); byKey.getOrPut(k) { ArrayList() }.add(n) }
        val all = order.map { k -> Unit(k, byKey[k]!!, mar(byKey[k]!![0], k)) }
        val units = all.filter { !it.m.free }
        val bgs = all.filter { it.m.free }
        if (units.isEmpty()) return nodes
        // угол контейнера: хранится в раскладке и сдвигается вместе с охватом слоёв, когда группу перетаскивают
        val bbx = all.minOf { it.x }; val bby = all.minOf { it.y }
        val ox = if (spec.ax.isNaN() || spec.bx.isNaN()) bbx else spec.ax + (bbx - spec.bx)
        val oy = if (spec.ay.isNaN() || spec.by.isNaN()) bby else spec.ay + (bby - spec.by)
        var contW = 0f; var contH = 0f

        // новая позиция и размер каждого элемента: ключ -> (x, y, w, h)
        val place = HashMap<String, FloatArray>()
        if (spec.dir == 'r') {
            val cw = if (spec.w > 0f) spec.w else units.maxOf { it.w + it.m.l + it.m.r } + spec.pl + spec.pr
            val ch = if (spec.h > 0f) spec.h else units.maxOf { it.h + it.m.t + it.m.b } + spec.pt + spec.pb
            val byId = units.associateBy { it.key }
            val px = HashMap<String, Float>(); val py = HashMap<String, Float>()
            // порядок разрешения: привязка выполняется, когда готов сосед; при цикле остаётся значение по умолчанию
            fun solve(horizontal: Boolean, pos: HashMap<String, Float>, other: HashMap<String, Float>) {
                val todo = ArrayList(units)
                var guard = units.size + 1
                while (todo.isNotEmpty() && guard-- > 0) {
                    val it2 = todo.iterator()
                    while (it2.hasNext()) {
                        val u = it2.next()
                        val rule = if (horizontal) u.m.rh else u.m.rv
                        val kind = rule.substringBefore(':'); val ref = byId[rule.substringAfter(':', "")]
                        val needsRef = ref != null && kind !in setOf("pS", "pE", "pC")
                        if (needsRef && ref!!.key !in pos && guard > 0) continue
                        val size = if (horizontal) u.w else u.h
                        val ms = if (horizontal) u.m.l else u.m.t; val me = if (horizontal) u.m.r else u.m.b
                        val padS = if (horizontal) spec.pl else spec.pt; val padE = if (horizontal) spec.pr else spec.pb
                        val box = if (horizontal) cw else ch; val origin = if (horizontal) ox else oy
                        val rp = if (needsRef) pos[ref!!.key] ?: (if (horizontal) ref.x else ref.y) else 0f
                        val rs = if (needsRef) (if (horizontal) ref!!.w else ref!!.h) else 0f
                        val rms = if (needsRef) (if (horizontal) ref!!.m.l else ref!!.m.t) else 0f
                        val rme = if (needsRef) (if (horizontal) ref!!.m.r else ref!!.m.b) else 0f
                        pos[u.key] = when (kind) {
                            "pE" -> origin + box - padE - me - size
                            "pC" -> origin + padS + ms + (box - padS - padE - ms - me - size) / 2f
                            "R", "B" -> rp + rs + rme + spec.gap + ms
                            "L", "A" -> rp - rms - spec.gap - me - size
                            "aL", "aT" -> rp
                            "aR", "aB" -> rp + rs - size
                            "cH", "cV" -> rp + (rs - size) / 2f
                            else -> origin + padS + ms
                        }
                        it2.remove()
                    }
                }
            }
            solve(true, px, py); solve(false, py, px)
            for (u in units) place[u.key] = floatArrayOf(px[u.key] ?: (ox + spec.pl + u.m.l), py[u.key] ?: (oy + spec.pt + u.m.t), u.w, u.h)
            contW = cw; contH = ch
        } else if (spec.dir == 'f') {
            val cw = if (spec.w > 0f) spec.w else units.maxOf { it.w + it.m.l + it.m.r } + spec.pl + spec.pr
            val ch = if (spec.h > 0f) spec.h else units.maxOf { it.h + it.m.t + it.m.b } + spec.pt + spec.pb
            for (u in units) {
                val col = u.m.gravity % 3; val row = u.m.gravity / 3
                val fx = col / 2f; val fy = row / 2f
                val ix = cw - spec.pl - spec.pr - u.m.l - u.m.r - u.w
                val iy = ch - spec.pt - spec.pb - u.m.t - u.m.b - u.h
                place[u.key] = floatArrayOf(ox + spec.pl + u.m.l + ix * fx, oy + spec.pt + u.m.t + iy * fy, u.w, u.h)
            }
            contW = cw; contH = ch
        } else {
            val v = spec.dir == 'v'
            val sorted = units.sortedWith(compareBy({ if (v) it.y else it.x }, { if (v) it.x else it.y }))
            fun main(u: Unit) = if (v) u.h else u.w
            fun cross(u: Unit) = if (v) u.w else u.h
            fun ms(u: Unit) = if (v) u.m.t else u.m.l          // отступ в начале вдоль
            fun me(u: Unit) = if (v) u.m.b else u.m.r
            fun cs(u: Unit) = if (v) u.m.l else u.m.t          // отступ в начале поперёк
            fun ce(u: Unit) = if (v) u.m.r else u.m.b
            val padMs = if (v) spec.pt else spec.pl; val padMe = if (v) spec.pb else spec.pr
            val padCs = if (v) spec.pl else spec.pt; val padCe = if (v) spec.pr else spec.pb
            val fixedMain = if (v) spec.h else spec.w
            val fixedCross = if (v) spec.w else spec.h
            val n = sorted.size
            val total = sorted.sumOf { (main(it) + ms(it) + me(it)).toDouble() }.toFloat() + spec.gap * (n - 1)
            val containerMain = if (fixedMain > 0f) fixedMain else total + padMs + padMe
            val containerCross = if (fixedCross > 0f) fixedCross else sorted.maxOf { cross(it) + cs(it) + ce(it) } + padCs + padCe
            if (v) { contW = containerCross; contH = containerMain } else { contW = containerMain; contH = containerCross }
            val free = containerMain - padMs - padMe - total
            val sumW = sorted.sumOf { it.m.weight.toDouble() }.toFloat()
            var gap = spec.gap
            var cursor = (if (v) oy else ox) + padMs
            if (fixedMain > 0f && free > 0f && sumW <= 0f) when (spec.just) {
                1 -> cursor += free / 2f
                2 -> cursor += free
                3 -> if (n > 1) gap += free / (n - 1)
            }
            for (u in sorted) {
                var size = main(u)
                if (fixedMain > 0f && free > 0f && sumW > 0f && u.m.weight > 0f && u.single) size += free * u.m.weight / sumW
                var crossSize = cross(u)
                val innerCross = containerCross - padCs - padCe - cs(u) - ce(u)
                val crossBase = (if (v) ox else oy) + padCs + cs(u)
                val crossPos = when (spec.align) {
                    1 -> crossBase + (innerCross - crossSize) / 2f
                    2 -> crossBase + (innerCross - crossSize)
                    else -> crossBase
                }
                if (spec.align == 3 && u.single) crossSize = innerCross
                val mainPos = cursor + ms(u)
                place[u.key] = if (v) floatArrayOf(if (spec.align == 3 && u.single) crossBase else crossPos, mainPos, crossSize, size)
                else floatArrayOf(mainPos, if (spec.align == 3 && u.single) crossBase else crossPos, size, crossSize)
                cursor += ms(u) + size + me(u) + gap
            }
        }
        for (b in bgs) place[b.key] = floatArrayOf(ox, oy, contW, contH)
        val moved = HashMap<String, Node>()
        for (u in all) {
            val p = place[u.key] ?: continue
            if (u.single) { val n = u.nodes[0]; moved[n.id] = n.copy(x = p[0], y = p[1], w = p[2], h = p[3]) }
            else { val dx = p[0] - u.x; val dy = p[1] - u.y; for (n in u.nodes) moved[n.id] = n.copy(x = n.x + dx, y = n.y + dy) }
        }
        val laid = nodes.map { moved[it.id] ?: it }
        // запоминаем угол контейнера и охват слоёв, чтобы следующая раскладка встала на то же место
        val now = laid.filter { gid in it.levels }
        return setSpec(laid, gid, spec.copy(ax = ox, ay = oy, bx = now.minOf { it.x }, by = now.minOf { it.y }))
    }
}
