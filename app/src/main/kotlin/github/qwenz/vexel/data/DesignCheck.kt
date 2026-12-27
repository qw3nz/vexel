package github.qwenz.vexel.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

/**
 * Проверка дизайна: то, что на макете легко пропустить, а на телефоне сразу видно.
 * Контраст по WCAG 2.1, читаемый размер шрифта, зоны касания, слои за краем листа, пустые и наезжающие надписи.
 */
object DesignCheck {
    enum class Kind { CONTRAST, SMALL_TEXT, SMALL_TARGET, OUTSIDE, EMPTY_TEXT, OVERLAP }

    /** [id] - слой с замечанием; [value] - измеренное (контраст, размер в dp); [fixable] - есть исправление в одно касание. */
    data class Issue(val kind: Kind, val id: String, val value: Float = 0f, val fixable: Boolean = true)

    private fun channel(v: Int): Double = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }

    fun luminance(c: Int): Double =
        0.2126 * channel((c ushr 16) and 0xFF) + 0.7152 * channel((c ushr 8) and 0xFF) + 0.0722 * channel(c and 0xFF)

    fun ratio(a: Int, b: Int): Float {
        val x = luminance(a)
        val y = luminance(b)
        return ((max(x, y) + 0.05) / (min(x, y) + 0.05)).toFloat()
    }

    /** Цвет [top] с прозрачностью [alpha] поверх непрозрачного [under]. */
    private fun over(top: Int, alpha: Float, under: Int): Int {
        fun mix(shift: Int): Int {
            val a = (top ushr shift) and 0xFF
            val b = (under ushr shift) and 0xFF
            return round(a * alpha + b * (1 - alpha)).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private fun alphaOf(c: Int, opacity: Float) = ((c ushr 24) / 255f) * opacity

    /** Цвет под центром надписи [index]; null - там картинка, градиент или стекло и посчитать нельзя. */
    private fun under(nodes: List<Node>, index: Int, background: Int): Int? {
        val t = nodes[index]
        var bg: Int? = over(background, 1f, -1)
        for (i in 0 until index) {
            val n = nodes[i]
            if (!n.visible || n.kind == NodeKind.TEXT || n.kind == NodeKind.PATH || !n.contains(t.cx, t.cy)) continue
            if (n.kind == NodeKind.IMAGE || n.liquid > 0f || n.blur > 0f || n.gradKind != 0) { bg = null; continue }
            val a = alphaOf(n.fill, n.opacity)
            // непрозрачная заливка снова делает цвет известным
            bg = if (a >= 0.98f) over(n.fill, 1f, -1) else bg?.let { over(n.fill, a, it) }
        }
        return bg
    }

    /** Единиц листа в одном dp: листы телефона, планшета и монитора уже в dp, крупнее - макет в пикселях экрана. */
    private fun unitsPerDp(w: Float, h: Float): Float = min(w, h).let { if (it < 900f) 1f else it / 360f }

    private fun need(size: Float, weight: Int) = if (size >= 24f || (size >= 18.5f && weight >= 700)) 3f else 4.5f

    private fun interactiveId(id: String) = id.contains("btn") || id.startsWith("fab") || id == "ext-fab"

    /** Единица нажатия: вся верхняя группа или одиночный слой. */
    private fun unit(nodes: List<Node>, n: Node): List<Node> {
        val top = n.topGroup
        return if (top.isEmpty()) listOf(n) else nodes.filter { it.topGroup == top }
    }

    fun check(nodes: List<Node>, pageW: Float, pageH: Float, background: Int): List<Issue> {
        val k = unitsPerDp(pageW, pageH)
        val out = ArrayList<Issue>()
        val targets = HashSet<String>()
        val outside = HashSet<String>()
        val texts = ArrayList<Node>()
        for ((i, n) in nodes.withIndex()) {
            if (!n.visible) continue
            if (n.kind == NodeKind.TEXT) {
                if (n.text.isBlank()) { out += Issue(Kind.EMPTY_TEXT, n.id); continue }
                val size = n.fontSize / k
                if (size < 9.9f) out += Issue(Kind.SMALL_TEXT, n.id, size)
                if (!n.widget.startsWith("pick:") && alphaOf(n.fill, n.opacity) > 0.05f) {
                    val bg = under(nodes, i, background)
                    if (bg != null) {
                        val r = ratio(over(n.fill, alphaOf(n.fill, n.opacity), bg), bg)
                        if (r < need(size, n.weight) - 0.05f) out += Issue(Kind.CONTRAST, n.id, r)
                    }
                    for (o in texts) {
                        val w = min(n.x + n.w, o.x + o.w) - max(n.x, o.x)
                        // по высоте берём только сами буквы: рамки строк с запасом сверху и снизу могут касаться
                        val h = min(n.y + n.h * 0.875f, o.y + o.h * 0.875f) - max(n.y + n.h * 0.125f, o.y + o.h * 0.125f)
                        if (w > 0f && h > 0f && w * h > 0.3f * min(n.w * n.h, o.w * o.h)) {
                            out += Issue(Kind.OVERLAP, n.id, fixable = false)
                            break
                        }
                    }
                    texts += n
                }
            }
            // зоны касания: слои с действием - не меньше 44dp, уменьшенные кнопки - не меньше 28dp
            val component = n.topGroup.substringAfter(ComponentDef.TAG, "")
            if (n.action.isNotEmpty() || interactiveId(component)) {
                val u = unit(nodes, n)
                val key = n.topGroup.ifEmpty { n.id }
                val b = boundsOf(u) ?: continue
                val side = min(b.w, b.h) / k
                val limit = if (u.any { it.action.isNotEmpty() }) 44f else 28f
                if (side < limit - 0.5f && targets.add(key)) {
                    out += Issue(Kind.SMALL_TARGET, n.id, side, fixable = u.any { it.kind == NodeKind.RECT || it.kind == NodeKind.ELLIPSE })
                }
            }
            val covers = n.x <= 0f && n.y <= 0f && n.x + n.w >= pageW && n.y + n.h >= pageH
            if (!covers && (n.cx < 0f || n.cy < 0f || n.cx > pageW || n.cy > pageH)) {
                if (outside.add(n.topGroup.ifEmpty { n.id })) out += Issue(Kind.OUTSIDE, n.id)
            }
        }
        return out
    }

    /** Подбирает цвет надписи: смещает к чёрному или белому, пока контраста не хватит (оттенок по возможности остаётся). */
    fun readable(color: Int, background: Int, ratioNeeded: Float): Int {
        val target = if (ratio(0xFF000000.toInt(), background) >= ratio(-1, background)) 0xFF000000.toInt() else -1
        var t = 0.1f
        while (t < 1f) {
            val c = over(target, t, over(color, 1f, -1))
            if (ratio(c, background) >= ratioNeeded) return c
            t += 0.1f
        }
        return target
    }

    fun fix(nodes: List<Node>, issue: Issue, pageW: Float, pageH: Float, background: Int): List<Node> {
        val k = unitsPerDp(pageW, pageH)
        val at = nodes.indexOfFirst { it.id == issue.id }
        if (at < 0 || !issue.fixable) return nodes
        val n = nodes[at]
        return when (issue.kind) {
            Kind.EMPTY_TEXT -> nodes.filter { it.id != n.id }
            Kind.CONTRAST -> {
                val bg = under(nodes, at, background) ?: return nodes
                val c = readable(over(n.fill, alphaOf(n.fill, n.opacity), bg), bg, need(n.fontSize / k, n.weight))
                nodes.map { if (it.id == n.id) it.copy(fill = c, fillToken = -1, opacity = 1f) else it }
            }
            Kind.SMALL_TEXT -> nodes.map {
                if (it.id != n.id) it else {
                    val t = it.copy(fontSize = 11f * k, textTok = 0f).withTextSize()
                    if (it.fixW || it.fixH) t else t.copy(x = it.cx - t.w / 2f, y = it.cy - t.h / 2f)
                }
            }
            Kind.SMALL_TARGET -> {
                val u = unit(nodes, n)
                val b = boundsOf(u) ?: return nodes
                val min = (if (u.any { it.action.isNotEmpty() }) 44f else 28f) * k
                // растёт только подложка: надписи и значки остаются как были
                val shapes = u.filter { (it.kind == NodeKind.RECT || it.kind == NodeKind.ELLIPSE) && it.w >= b.w * 0.85f && it.h >= b.h * 0.85f }
                    .mapTo(HashSet()) { it.id }
                nodes.map {
                    if (it.id !in shapes) it else {
                        val w = max(it.w, min)
                        val h = max(it.h, min)
                        it.copy(x = it.cx - w / 2f, y = it.cy - h / 2f, w = w, h = h)
                    }
                }
            }
            Kind.OUTSIDE -> {
                val ids = unit(nodes, n).mapTo(HashSet()) { it.id }
                val b = boundsOf(nodes.filter { it.id in ids }) ?: return nodes
                val x = if (b.w <= pageW) b.l.coerceIn(0f, pageW - b.w) else (pageW - b.w) / 2f
                val y = if (b.h <= pageH) b.t.coerceIn(0f, pageH - b.h) else (pageH - b.h) / 2f
                nodes.map { if (it.id in ids) it.copy(x = it.x + x - b.l, y = it.y + y - b.t) else it }
            }
            Kind.OVERLAP -> nodes
        }
    }

    fun fixAll(nodes: List<Node>, pageW: Float, pageH: Float, background: Int): List<Node> {
        var out = nodes
        // сначала размеры и положение, потом контраст: фон под надписью мог измениться
        for (kind in listOf(Kind.EMPTY_TEXT, Kind.OUTSIDE, Kind.SMALL_TARGET, Kind.SMALL_TEXT, Kind.CONTRAST)) {
            for (issue in check(out, pageW, pageH, background).filter { it.kind == kind && it.fixable }) {
                out = fix(out, issue, pageW, pageH, background)
            }
        }
        return out
    }
}
