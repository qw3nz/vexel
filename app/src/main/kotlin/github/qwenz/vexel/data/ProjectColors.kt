package github.qwenz.vexel.data

/** Цвета и шрифт всего проекта: что используется и замена сразу везде. Прозрачность каждого слоя сохраняется. */
object ProjectColors {
    private fun rgb(c: Int) = c and 0xFFFFFF
    private fun visible(c: Int) = (c ushr 24) != 0

    private fun usesFill(n: Node) = n.kind != NodeKind.IMAGE && visible(n.fill)
    private fun usesStroke(n: Node) = n.kind != NodeKind.IMAGE && visible(n.stroke) && n.strokeWidth > 0f

    /** Непрозрачный цвет -> сколько раз использован, частые первыми. */
    fun used(nodes: List<Node>): List<Pair<Int, Int>> {
        val count = LinkedHashMap<Int, Int>()
        for (n in nodes) {
            if (usesFill(n)) count.merge(rgb(n.fill), 1, Int::plus)
            if (usesStroke(n)) count.merge(rgb(n.stroke), 1, Int::plus)
            if (usesFill(n) && n.gradKind != 0 && visible(n.fill2)) count.merge(rgb(n.fill2), 1, Int::plus)
        }
        return count.entries.sortedByDescending { it.value }.map { (it.key or 0xFF000000.toInt()) to it.value }
    }

    fun replace(nodes: List<Node>, from: Int, to: Int): List<Node> {
        val f = rgb(from)
        fun swap(c: Int) = (c and 0xFF000000.toInt()) or rgb(to)
        return nodes.map { n ->
            var r = n
            if (usesFill(n) && rgb(n.fill) == f) r = r.copy(fill = swap(n.fill), fillToken = -1)
            if (usesStroke(n) && rgb(n.stroke) == f) r = r.copy(stroke = swap(n.stroke), strokeToken = -1)
            if (n.gradKind != 0 && visible(n.fill2) && rgb(n.fill2) == f) r = r.copy(fill2 = swap(n.fill2))
            r
        }
    }

    /** Один шрифт всем текстовым слоям; надписи остаются на своих центрах. */
    fun withFont(nodes: List<Node>, font: String): List<Node> = nodes.map { n ->
        if (n.kind != NodeKind.TEXT || n.font == font) n else {
            val t = n.copy(font = font).withTextSize()
            if (n.fixW || n.fixH) t else t.copy(
                x = if (n.textAlign == 2) n.x + n.w - t.w else if (n.textAlign == 1) n.cx - t.w / 2f else n.x,
                y = n.cy - t.h / 2f,
            )
        }
    }
}
