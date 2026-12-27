package github.qwenz.vexel.data

import kotlin.math.max
import kotlin.math.min

/**
 * Цвета частей текста внутри одного слоя. Хранятся строкой "начало,конец,цвет;..." (индексы символов текста, цвет ARGB),
 * без пересечений и по возрастанию. Пустая строка - у текста один цвет.
 */
object TextSpans {
    class Span(val s: Int, val e: Int, val color: Int)

    fun parse(src: String): List<Span> {
        if (src.isEmpty()) return emptyList()
        val out = ArrayList<Span>()
        for (part in src.split(';')) {
            val p = part.split(',')
            if (p.size != 3) continue
            val s = p[0].toIntOrNull() ?: continue
            val e = p[1].toIntOrNull() ?: continue
            val c = p[2].toLongOrNull()?.toInt() ?: continue
            if (e > s && s >= 0) out += Span(s, e, c)
        }
        return out.sortedBy { it.s }
    }

    fun format(list: List<Span>): String =
        list.filter { it.e > it.s }.joinToString(";") { "${it.s},${it.e},${it.color.toLong() and 0xFFFFFFFFL}" }

    /** Цвет каждого символа текста длиной [len]: 0 - основной цвет слоя. */
    fun colors(src: String, len: Int): IntArray {
        val out = IntArray(len)
        for (sp in parse(src)) for (i in sp.s until min(sp.e, len)) out[i] = sp.color or (0xFF shl 24)
        return out
    }

    /** Красит символы [s, e) в [color]; цвет 0 снимает окраску. */
    fun paint(src: String, s: Int, e: Int, color: Int, len: Int): String {
        if (e <= s) return src
        val out = ArrayList<Span>()
        for (sp in parse(src)) {
            if (sp.e <= s || sp.s >= e) { out += sp; continue }
            if (sp.s < s) out += Span(sp.s, s, sp.color)
            if (sp.e > e) out += Span(e, sp.e, sp.color)
        }
        if (color != 0) out += Span(max(s, 0), min(e, len), color)
        return format(merge(out.sortedBy { it.s }))
    }

    private fun merge(l: List<Span>): List<Span> {
        val out = ArrayList<Span>()
        for (sp in l) {
            val last = out.lastOrNull()
            if (last != null && last.e == sp.s && last.color == sp.color) out[out.size - 1] = Span(last.s, sp.e, sp.color)
            else out += sp
        }
        return out
    }

    /** Подгоняет окраску под изменённый текст: общее начало и конец остаются на месте, середина сдвигается. */
    fun edit(src: String, old: String, new: String): String {
        if (src.isEmpty() || old == new) return src
        var pre = 0
        while (pre < old.length && pre < new.length && old[pre] == new[pre]) pre++
        var suf = 0
        while (suf < old.length - pre && suf < new.length - pre && old[old.length - 1 - suf] == new[new.length - 1 - suf]) suf++
        val oldEnd = old.length - suf
        val delta = new.length - old.length
        val out = ArrayList<Span>()
        for (sp in parse(src)) {
            val s = when { sp.s >= oldEnd -> sp.s + delta; sp.s > pre -> pre; else -> sp.s }
            val e = when { sp.e >= oldEnd -> sp.e + delta; sp.e > pre -> pre; else -> sp.e }
            if (e > s) out += Span(s, min(e, new.length), sp.color)
        }
        return format(merge(out))
    }
}
