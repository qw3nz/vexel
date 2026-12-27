package github.qwenz.vexel.data.project.cimport

import github.qwenz.vexel.data.levels
import github.qwenz.vexel.data.LayMar
import github.qwenz.vexel.data.LaySpec
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.TextLayout
import github.qwenz.vexel.data.TextMetrics
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.data.withTextSize
import kotlin.math.max
import kotlin.math.min

internal const val K_COL = 0
internal const val K_ROW = 1
internal const val K_BOX = 2
internal const val K_TEXT = 3
internal const val K_ICON = 4
internal const val K_LEAF = 5

/** Элемент дерева интерфейса: то, что осталось от Compose-вызова после раскрытия компонентов. */
internal class El(val kind: Int, val name: String) {
    var mods: List<ModEl> = emptyList()
    var weight = 0f
    var weightFill = true
    var selfAl = Al()
    var matchParent = false
    var scroll = false
    val kids = ArrayList<El>()

    var spacing = 0f
    var main = 0
    var cross = 0
    var boxAl = 0

    var text = ""
    var fs = 14f
    var fw = 400
    var lineH = 0f
    var color: Paint? = null
    var ta = 0
    var maxLines = 0

    var icon: String? = null
    var leafW = 0f
    var leafH = 0f

    /** Всегда делать группой слоёв (компонент), даже если внутри один слой. */
    var group = false
    /** Роль слоёв в режиме 'Играть' (switch:track и т. п.). */
    var role = ""
    /** id заготовки Vexel (switch, nav-bar, top-bar...): группа получает тег ~id, как у вставленных компонентов. */
    var comp = ""

    // результат расчёта
    var w = 0f
    var h = 0f
    var lines: List<String> = emptyList()
    var textW = 0f

    fun withMods(m: ModSet): El { mods = m.chain.toList(); weight = m.weight; weightFill = m.weightFill; selfAl = m.al; matchParent = m.matchParent; scroll = m.scroll; return this }
    fun lh(): Float = if (lineH > 0f) lineH else fs * 1.25f
}

internal class C(val minW: Float, val maxW: Float, val minH: Float, val maxH: Float) {
    companion object {
        val INF = Float.POSITIVE_INFINITY
        fun tight(w: Float, h: Float) = C(w, w, h, h)
    }
}

internal object CmpLayout {
    private val INF = Float.POSITIVE_INFINITY

    private fun sub(a: Float, b: Float) = if (a == INF) INF else max(0f, a - b)
    private fun cl(v: Float, lo: Float, hi: Float) = max(lo, min(v, hi))

    fun measure(el: El, c: C) {
        val (w, h) = chain(el, 0, c)
        el.w = w
        el.h = h
    }

    private fun chain(el: El, idx: Int, c: C): Pair<Float, Float> {
        if (idx >= el.mods.size) return content(el, c)
        return when (val m = el.mods[idx]) {
            is MPad -> {
                val hz = m.l + m.r
                val vt = m.t + m.b
                val s = chain(el, idx + 1, C(max(0f, c.minW - hz), sub(c.maxW, hz), max(0f, c.minH - vt), sub(c.maxH, vt)))
                (s.first + hz) to (s.second + vt)
            }
            is MSize -> {
                val fw = m.w?.let { cl(it, c.minW, c.maxW) }
                val fh = m.h?.let { cl(it, c.minH, c.maxH) }
                chain(el, idx + 1, C(fw ?: c.minW, fw ?: c.maxW, fh ?: c.minH, fh ?: c.maxH))
            }
            is MFill -> {
                val fw = m.fw?.takeIf { c.maxW != INF }?.let { cl(c.maxW * it, c.minW, c.maxW) }
                val fh = m.fh?.takeIf { c.maxH != INF }?.let { cl(c.maxH * it, c.minH, c.maxH) }
                chain(el, idx + 1, C(fw ?: c.minW, fw ?: c.maxW, fh ?: c.minH, fh ?: c.maxH))
            }
            is MBound -> chain(el, idx + 1, C(
                max(c.minW, m.minW ?: 0f), min(c.maxW, m.maxW ?: INF).let { max(it, max(c.minW, m.minW ?: 0f)) },
                max(c.minH, m.minH ?: 0f), min(c.maxH, m.maxH ?: INF).let { max(it, max(c.minH, m.minH ?: 0f)) },
            ))
            is MAspect -> {
                val s = chain(el, idx + 1, c)
                val w0: Float = when {
                    c.minW == c.maxW && c.maxW != INF -> c.maxW
                    c.minH == c.maxH && c.maxH != INF -> c.maxH * m.r
                    else -> s.first
                }
                chain(el, idx + 1, C.tight(w0, w0 / m.r))
            }
            else -> chain(el, idx + 1, c)
        }
    }

    private fun content(el: El, c: C): Pair<Float, Float> = when (el.kind) {
        K_TEXT -> text(el, c)
        K_ICON, K_LEAF -> cl(el.leafW, c.minW, c.maxW) to cl(el.leafH, c.minH, c.maxH)
        K_BOX -> box(el, c)
        K_COL -> linear(el, c, true)
        else -> linear(el, c, false)
    }

    private fun ellipsize(s: String, size: Float, weight: Int, maxW: Float): String {
        if (TextMetrics.widthOf(s, size, weight, "") <= maxW) return s
        var n = s.length
        while (n > 1 && TextMetrics.widthOf(s.substring(0, n) + "…", size, weight, "") > maxW) n--
        return s.substring(0, n).trimEnd() + "…"
    }

    private fun text(el: El, c: C): Pair<Float, Float> {
        val raw = el.text.split('\n')
        val natural = raw.maxOf { TextMetrics.widthOf(it, el.fs, el.fw, "") }
        var lines: List<String> = raw
        if (c.maxW != INF && natural > c.maxW + 0.5f) {
            lines = if (el.maxLines == 1) listOf(ellipsize(el.text.replace('\n', ' '), el.fs, el.fw, c.maxW))
            else TextLayout.wrap(el.text, el.fs, el.fw, "", c.maxW)
        }
        if (el.maxLines > 0 && lines.size > el.maxLines) {
            lines = lines.take(el.maxLines).toMutableList().also { it[it.size - 1] = ellipsize(it.last() + " …", el.fs, el.fw, if (c.maxW == INF) 1e9f else c.maxW) }
        }
        el.lines = lines
        el.textW = lines.maxOf { TextMetrics.widthOf(it, el.fs, el.fw, "") }
        val h = lines.size * el.lh()
        return cl(el.textW, c.minW, c.maxW) to cl(h, c.minH, c.maxH)
    }

    private fun box(el: El, c: C): Pair<Float, Float> {
        var mw = 0f
        var mh = 0f
        val loose = C(0f, c.maxW, 0f, c.maxH)
        for (k in el.kids) if (!k.matchParent) { measure(k, loose); mw = max(mw, k.w); mh = max(mh, k.h) }
        val w = cl(mw, c.minW, c.maxW)
        val h = cl(mh, c.minH, c.maxH)
        for (k in el.kids) if (k.matchParent) measure(k, C.tight(w, h))
        return w to h
    }

    private fun linear(el: El, c: C, v: Boolean): Pair<Float, Float> {
        val kids = el.kids
        val maxMain = if (v) c.maxH else c.maxW
        val maxCross = if (v) c.maxW else c.maxH
        val minMain = if (v) c.minH else c.minW
        val minCross = if (v) c.minW else c.minH
        val n = kids.size
        val gaps = el.spacing * max(0, n - 1)
        val useWeights = maxMain != INF && !el.scroll
        var used = 0f
        var cross = 0f
        var wsum = 0f
        fun mk(mainMax: Float, mainMin: Float): C =
            if (v) C(0f, maxCross, mainMin, mainMax) else C(mainMin, mainMax, 0f, maxCross)
        for (k in kids) {
            if (useWeights && k.weight > 0f) { wsum += k.weight; continue }
            measure(k, mk(if (maxMain == INF || el.scroll) INF else max(0f, maxMain - used - gaps), 0f))
            used += if (v) k.h else k.w
            cross = max(cross, if (v) k.w else k.h)
        }
        val remaining = if (wsum > 0f) max(0f, maxMain - used - gaps) else 0f
        for (k in kids) if (useWeights && k.weight > 0f) {
            val share = remaining * k.weight / wsum
            measure(k, mk(share, if (k.weightFill) share else 0f))
            used += if (v) k.h else k.w
            cross = max(cross, if (v) k.w else k.h)
        }
        var mainSize = used + gaps
        if (wsum > 0f) mainSize = maxMain
        mainSize = cl(mainSize, minMain, maxMain)
        val crossSize = cl(cross, minCross, maxCross)
        return if (v) crossSize to mainSize else mainSize to crossSize
    }

    // ------------------------------------------------------------------ расстановка

    /** Внешний отступ элемента для раскладки родителя: паддинги до первого фона (или все, если фона нет). */
    fun margin(el: El): FloatArray {
        val r = floatArrayOf(0f, 0f, 0f, 0f)
        for (m in el.mods) {
            if (m is MBg || m is MBorder) break
            if (m is MPad) { r[0] += m.l; r[1] += m.t; r[2] += m.r; r[3] += m.b }
        }
        if (!isGroup(el) && el.kids.size == 1) { val k = margin(el.kids[0]); for (i in 0..3) r[i] += k[i] }
        return r
    }

    fun isGroup(el: El): Boolean {
        val container = el.kind == K_COL || el.kind == K_ROW || el.kind == K_BOX
        val deco = el.mods.any { it is MBg || it is MBorder }
        return el.group || deco || (container && el.kids.size >= 2) || el.kind == K_ICON
    }

    fun place(el: El, x: Float, y: Float, em: Emit) {
        val grp = isGroup(el)
        val gid = if (grp) em.open(el) else null
        var rx = x; var ry = y; var rw = el.w; var rh = el.h
        var clip: Shp? = null
        var shadowE = 0f
        var alpha = 1f
        var decoSeen = false
        var bgW = -1f; var bgH = -1f
        val pad = floatArrayOf(0f, 0f, 0f, 0f)
        var lastRect = -1
        val savedAlpha = em.alpha
        for (m in el.mods) when (m) {
            is MPad -> {
                rx += m.l; ry += m.t; rw = max(0f, rw - m.l - m.r); rh = max(0f, rh - m.t - m.b)
                if (decoSeen) { pad[0] += m.l; pad[1] += m.t; pad[2] += m.r; pad[3] += m.b }
            }
            is MOffset -> { rx += m.x; ry += m.y }
            is MClip -> clip = m.shape
            is MShadow -> shadowE = m.elev
            is MAlpha -> { alpha *= m.a; em.alpha = savedAlpha * alpha }
            is MBg -> {
                if (!decoSeen) { bgW = rw; bgH = rh }
                decoSeen = true
                lastRect = em.rect(el, rx, ry, rw, rh, m.paint, m.grad, m.shape ?: clip, null, 0f, shadowE)
                shadowE = 0f
            }
            is MBorder -> {
                if (!decoSeen) { bgW = rw; bgH = rh }
                decoSeen = true
                if (lastRect >= 0 && em.sameRect(lastRect, rx, ry, rw, rh)) em.addStroke(lastRect, m.paint, m.w)
                else lastRect = em.rect(el, rx, ry, rw, rh, null, null, m.shape ?: clip, m.paint, m.w, shadowE)
            }
            else -> {}
        }
        if (bgW < 0f) { bgW = rw; bgH = rh }
        when (el.kind) {
            K_TEXT -> em.text(el, rx, ry, rw, rh)
            K_ICON -> em.icon(el, rx, ry, rw, rh)
            K_COL, K_ROW -> placeLinear(el, rx, ry, rw, rh, el.kind == K_COL, gid, em)
            K_BOX -> placeBox(el, rx, ry, rw, rh, gid, em)
        }
        if (gid != null) {
            if (el.kind == K_COL || el.kind == K_ROW || el.kind == K_BOX) em.spec(el, gid, pad, bgW, bgH)
            em.close()
        }
        em.alpha = savedAlpha
    }

    private fun placeChild(k: El, cx: Float, cy: Float, parent: String?, em: Emit, gravity: Int) {
        val start = em.nodes.size
        place(k, cx, cy, em)
        if (parent != null && em.nodes.size > start) em.unit(parent, start, k, margin(k), gravity)
    }

    private fun placeLinear(el: El, rx: Float, ry: Float, rw: Float, rh: Float, v: Boolean, gid: String?, em: Emit) {
        val kids = el.kids
        val n = kids.size
        if (n == 0) return
        val total = kids.sumOf { (if (v) it.h else it.w).toDouble() }.toFloat()
        val box = if (v) rh else rw
        val free = max(0f, box - total - el.spacing * (n - 1))
        var start = 0f
        var extra = 0f
        when (el.main) {
            1 -> start = free / 2f
            2 -> start = free
            3 -> if (n > 1) extra = free / (n - 1)
            4 -> { extra = free / n; start = extra / 2f }
            5 -> { extra = free / (n + 1); start = extra }
        }
        var pos = (if (v) ry else rx) + start
        for (k in kids) {
            val crossBox = if (v) rw else rh
            val ksz = if (v) k.w else k.h
            val a = when {
                v && k.selfAl.col >= 0 -> k.selfAl.col
                !v && k.selfAl.row >= 0 -> k.selfAl.row
                else -> el.cross
            }
            val off = when (a) { 1 -> (crossBox - ksz) / 2f; 2 -> crossBox - ksz; else -> 0f }
            if (v) placeChild(k, rx + off, pos, gid, em, 0) else placeChild(k, pos, ry + off, gid, em, 0)
            pos += (if (v) k.h else k.w) + el.spacing + extra
        }
    }

    private fun placeBox(el: El, rx: Float, ry: Float, rw: Float, rh: Float, gid: String?, em: Emit) {
        for (k in el.kids) {
            if (k.matchParent) { placeChild(k, rx, ry, gid, em, 4); continue }
            val col = if (k.selfAl.col >= 0) k.selfAl.col else el.boxAl % 3
            val row = if (k.selfAl.row >= 0) k.selfAl.row else el.boxAl / 3
            val cx = rx + (rw - k.w) * col / 2f
            val cy = ry + (rh - k.h) * row / 2f
            placeChild(k, cx, cy, gid, em, row * 3 + col)
        }
    }
}

/** Накопитель слоёв: открытые группы, раскладки групп и отступы элементов. */
internal class Emit(
    val tone: Tone,
    private val icons: ((name: String, cx: Float, cy: Float, size: Float, color: Paint) -> List<Node>?)?,
) {
    val nodes = ArrayList<Node>()
    private val stack = ArrayList<String>()
    private val specs = LinkedHashMap<String, LaySpec>()
    private val mars = LinkedHashMap<String, LayMar>()
    var alpha = 1f
    private var roleLeft: String = ""

    fun open(el: El): String {
        val g = newId() + (if (el.comp.isNotEmpty()) "~" + el.comp else "")
        stack.add(g)
        return g
    }

    fun close() { if (stack.isNotEmpty()) stack.removeAt(stack.size - 1) }

    private fun grp() = stack.lastOrNull().orEmpty()
    private fun outer() = if (stack.size > 1) stack.subList(0, stack.size - 1).joinToString("/") else ""

    private fun argb(p: Paint?): Pair<Int, Int> {
        if (p == null) return 0 to -1
        val base = if (p.tok >= 0) tone.color(p.tok, 0xFF888888.toInt()) else p.argb
        if (p.alpha >= 0.999f) return base to p.tok
        val a = (((base ushr 24) and 0xFF) * p.alpha).toInt().coerceIn(0, 255)
        return ((a shl 24) or (base and 0xFFFFFF)) to -1
    }

    fun rect(el: El, x: Float, y: Float, w: Float, h: Float, fill: Paint?, grad: Grad?, shape: Shp?, stroke: Paint?, sw: Float, shadow: Float): Int {
        val (f, ft) = argb(fill ?: grad?.c1)
        val (s, st) = argb(stroke)
        val circle = shape != null && shape.uniform && shape.tl >= 9000f && kotlin.math.abs(w - h) < 0.5f
        val kind = if (circle) NodeKind.ELLIPSE else NodeKind.RECT
        var n = Node(
            newId(), kind, if (stroke != null && fill == null && grad == null) "Border" else el.name.ifEmpty { "Container" },
            x, y, max(1f, w), max(1f, h),
            fill = if (fill == null && grad == null) 0 else f, fillToken = if (grad != null) -1 else ft,
            stroke = s, strokeToken = st, strokeWidth = if (stroke != null) sw else 0f,
            opacity = alpha, group = grp(), outer = outer(), widget = el.role,
        )
        if (!circle && shape != null) {
            n = if (shape.uniform) n.copy(corner = if (shape.tl >= 9000f) 9999f else shape.tl)
            else n.copy(corner = 0f, cTL = shape.tl, cTR = shape.tr, cBR = shape.br, cBL = shape.bl)
        }
        if (grad != null) n = n.copy(gradKind = if (grad.radial) 2 else 1, fill2 = argb(grad.c2).first, gradAngle = grad.angle)
        if (shadow > 0f) n = n.copy(shadowBlur = shadow * 1.6f, shadowDy = shadow * 0.6f)
        nodes.add(n)
        // фон не участвует в раскладке своей группы
        if (stack.isNotEmpty()) mars[n.id] = LayMar(free = true)
        return nodes.size - 1
    }

    fun sameRect(i: Int, x: Float, y: Float, w: Float, h: Float): Boolean {
        val n = nodes[i]
        return kotlin.math.abs(n.x - x) < 0.01f && kotlin.math.abs(n.y - y) < 0.01f && kotlin.math.abs(n.w - w) < 0.01f && kotlin.math.abs(n.h - h) < 0.01f && n.strokeWidth == 0f
    }

    fun addStroke(i: Int, p: Paint?, w: Float) {
        val (s, st) = argb(p)
        nodes[i] = nodes[i].copy(stroke = s, strokeToken = st, strokeWidth = w)
    }

    fun text(el: El, rx: Float, ry: Float, rw: Float, rh: Float) {
        if (el.text.isEmpty()) return
        val (col, tok) = argb(el.color)
        val lines = el.lines.ifEmpty { listOf(el.text) }
        val wrapped = lines.size > 1 && !el.text.contains('\n')
        var n = Node(
            newId(), NodeKind.TEXT, el.text.replace('\n', ' ').take(28), 0f, 0f, 1f, 1f,
            fill = col, fillToken = tok, text = lines.joinToString(if (wrapped) " " else "\n"), fontSize = el.fs, weight = el.fw,
            ratioLock = true, group = grp(), outer = outer(), opacity = alpha, widget = el.role,
            textAlign = el.ta,
        )
        if (wrapped) n = n.copy(text = el.text, fixW = true, w = el.textW + 1f, ratioLock = false)
        n = n.withTextSize()
        val boxH = lines.size * el.lh()
        val ty = ry + (boxH - n.h) / 2f
        val tx = when (el.ta) { 1 -> rx + (rw - n.w) / 2f; 2 -> rx + rw - n.w; else -> rx }
        nodes.add(n.copy(x = tx, y = ty))
    }

    fun icon(el: El, rx: Float, ry: Float, rw: Float, rh: Float) {
        val size = max(4f, min(rw, rh))
        val cx = rx + rw / 2f
        val cy = ry + rh / 2f
        val color = el.color ?: Paint(0, 17)
        val (col, tok) = argb(color)
        val made = el.icon?.let { icons?.invoke(it, cx, cy, size, color) }
        if (made != null && made.isNotEmpty()) {
            for (m in made) nodes.add(m.copy(group = grp(), outer = outer(), opacity = alpha))
        } else {
            nodes.add(Node(
                newId(), NodeKind.ELLIPSE, "icon", cx - size * 0.375f, cy - size * 0.375f, size * 0.75f, size * 0.75f,
                fill = col, fillToken = tok, group = grp(), outer = outer(), opacity = alpha,
            ))
        }
    }

    /** Раскладка группы: Column -> linear v, Row -> linear h, Box -> frame. */
    fun spec(el: El, gid: String, pad: FloatArray, w: Float, h: Float) {
        val sized = el.mods.any { it is MSize || it is MFill || it is MBound || it is MAspect }
        val v = el.kind == K_COL
        val axisFill = el.kids.isNotEmpty() && el.kids.all { k -> k.mods.any { it is MFill && (if (v) it.fw != null else it.fh != null) } }
        val fixed = sized || el.main != 0 || el.kids.any { it.weight > 0f }
        val dir = when (el.kind) { K_COL -> 'v'; K_ROW -> 'h'; else -> 'f' }
        specs[gid] = LaySpec(
            dir = dir, gap = el.spacing, pl = pad[0], pt = pad[1], pr = pad[2], pb = pad[3],
            align = if (axisFill) 3 else el.cross,
            just = when (el.main) { 1 -> 1; 2 -> 2; 3, 4, 5 -> 3; else -> 0 },
            w = if (fixed) w else 0f, h = if (fixed) h else 0f,
        )
    }

    /** Элемент раскладки группы [parent]: слой или вложенная группа, начавшиеся с узла [start]. */
    fun unit(parent: String, start: Int, k: El, m: FloatArray, gravity: Int) {
        val n = nodes[start]
        val key = github.qwenz.vexel.data.Layouts.unitKey(n, parent) ?: return
        val lm = LayMar(m[0], m[1], m[2], m[3], weight = k.weight, gravity = gravity.coerceIn(0, 8))
        if (!lm.isDefault) mars[key] = lm
    }

    /** Записывает раскладки и отступы в слои и возвращает итоговый список. */
    fun finish(): List<Node> {
        if (specs.isEmpty() && mars.isEmpty()) return nodes
        return nodes.map { n ->
            val lv = n.levels
            val lay = lv.filter { it in specs }.joinToString("|") { "$it=${specs[it]!!.encode()}" }
            val keys = (lv + n.id).filter { it in mars }
            val mar = keys.joinToString("|") { "$it=${mars[it]!!.encode()}" }
            if (lay.isEmpty() && mar.isEmpty()) n else n.copy(lay = lay, mar = mar)
        }
    }
}
