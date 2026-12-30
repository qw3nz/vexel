package github.qwenz.vexel.anim

import github.qwenz.vexel.data.newId
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Слот анимации: отдельный отрезок времени одного слоя (или группы). Сначала создаётся пустым,
 * потом в него записывают движение. Время ключей внутри считается от начала слота.
 * [kind] - id шаблона, из которого заполнен слот ("" - записан вручную), [name] - своё название.
 */
data class MotionSlot(
    val id: String,
    val target: Target,
    val name: String = "",
    val kind: String = "",
    val start: Int = 0,
    val len: Int = 1000,
    val tracks: List<Track> = emptyList(),
) {
    val end: Int get() = start + len
    val isEmpty: Boolean get() = tracks.none { it.keys.isNotEmpty() }

    /** Новая длина; ключи растягиваются вместе со слотом. */
    fun resized(newLen: Int): MotionSlot {
        val nl = newLen.coerceIn(MIN_LEN, MAX_TIME)
        if (nl == len) return this
        val k = nl.toFloat() / len.coerceAtLeast(1)
        return copy(len = nl, tracks = tracks.map { tr -> tr.copy(keys = tr.keys.map { it.copy(t = (it.t * k).roundToInt()) }) })
    }

    /** Заполняет слот дорожками шаблона или орбиты (их время считается от нуля). */
    fun filled(templateId: String, add: List<Track>): MotionSlot {
        val end = add.maxOfOrNull { tr -> tr.keys.maxOfOrNull { it.t } ?: 0 } ?: 0
        return copy(kind = templateId, len = end.coerceIn(MIN_LEN, MAX_TIME), tracks = add.map { it.copy(target = target) })
    }

    fun copyAs(start: Int): MotionSlot = copy(id = newId(), start = start.coerceIn(0, MAX_TIME), tracks = tracks.map { it.copy(id = newId()) })

    companion object {
        const val MIN_LEN = 100
        const val MAX_TIME = 30000
    }
}

/**
 * Складывает слоты в дорожки на общей шкале. Для одного свойства одного слоя действует тот слот,
 * который начался позже: всё, что заходит из предыдущего за его начало, отрезается.
 */
fun flattenSlots(slots: List<MotionSlot>): List<Track> {
    val groups = LinkedHashMap<Pair<Target, Prop>, MutableList<Pair<MotionSlot, Track>>>()
    for (s in slots.sortedBy { it.start }) for (tr in s.tracks) {
        if (tr.keys.isNotEmpty()) groups.getOrPut(s.target to tr.prop) { ArrayList() }.add(s to tr)
    }
    return groups.map { (id, list) ->
        val (target, prop) = id
        val out = ArrayList<Key>()
        list.forEachIndexed { i, (slot, tr) ->
            val next = list.getOrNull(i + 1)?.first?.start ?: Int.MAX_VALUE
            if (next > slot.start) {
                val keys = tr.keys.map { it.copy(t = slot.start + it.t, blk = slot.id) }
                val fit = keys.filter { it.t < next }
                out += fit
                // слот обрезан следующим: запоминаем значение на границе
                if (fit.size < keys.size && fit.isNotEmpty() && next - 1 > fit.last().t) {
                    val cut = Track("", target, prop, keys)
                    val at = next - 1f
                    out += fit.last().copy(
                        t = next - 1,
                        v = if (prop.numeric) Evaluator.numberAt(cut, at, 0f) else 0f,
                        argb = if (prop == Prop.FILL) Evaluator.colorAt(cut, at, 0) else 0,
                        shape = if (prop == Prop.SHAPE) Evaluator.shapeAt(cut, at, "").let { if (it.progress >= 0.5f) it.to else it.from } else "",
                    )
                }
            }
        }
        Track("${target.key}/${prop.id}", target, prop, out)
    }
}

/**
 * Живая запись: из частых точек пальца оставляет только те, без которых путь заметно изменится
 * (алгоритм Дугласа - Пекера по пути и времени). Возвращает номера оставленных точек.
 */
fun simplifyPath(t: List<Int>, x: List<Float>, y: List<Float>, tolerance: Float): List<Int> {
    if (t.size <= 2) return t.indices.toList()
    val keep = BooleanArray(t.size)
    keep[0] = true; keep[t.size - 1] = true
    val stack = ArrayDeque<Pair<Int, Int>>()
    stack.add(0 to t.size - 1)
    while (stack.isNotEmpty()) {
        val (a, b) = stack.removeLast()
        var worst = -1
        var max = tolerance
        for (i in a + 1 until b) {
            // где точка должна быть в этот момент, если идти по прямой с постоянной скоростью
            val k = (t[i] - t[a]).toFloat() / (t[b] - t[a]).coerceAtLeast(1)
            val d = hypot(x[i] - (x[a] + (x[b] - x[a]) * k), y[i] - (y[a] + (y[b] - y[a]) * k))
            if (abs(d) > max) { max = d; worst = i }
        }
        if (worst >= 0) { keep[worst] = true; stack.add(a to worst); stack.add(worst to b) }
    }
    return t.indices.filter { keep[it] }
}
