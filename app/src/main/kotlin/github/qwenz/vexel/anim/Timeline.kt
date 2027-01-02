package github.qwenz.vexel.anim

import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.boundsOf
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.data.rotate
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Анимируемое свойство слоя. Смещение, поворот и множители считаются от исходного состояния слоя из Vexel. */
enum class Prop(val id: String, val numeric: Boolean) {
    X("x", true),         // смещение по X, ед. документа
    Y("y", true),         // смещение по Y
    SCALE("sc", true),    // общий масштаб (1 = как есть)
    SCALE_X("sx", true),
    SCALE_Y("sy", true),
    ROTATION("rot", true), // добавочный поворот, градусы
    ROT_X("rx", true),     // 3D: наклон вокруг горизонтальной оси, градусы
    ROT_Y("ry", true),     // 3D: наклон вокруг вертикальной оси, градусы
    OPACITY("op", true),   // множитель прозрачности 0..1
    CORNER("cr", true),    // скругление прямоугольника (абсолютное)
    BLUR("bl", true),      // размытие самого слоя (абсолютное)
    THICKEN("tk", true),   // толщина фигуры или значка (абсолютная)
    SHADOW("shb", true),   // размытие тени/свечения слоя (абсолютное)
    WIDTH("w", true),      // ширина слоя (абсолютная), левый край остаётся на месте
    HEIGHT("h", true),     // высота слоя (абсолютная), верхний край остаётся на месте
    FILL("fill", false),   // цвет заливки (абсолютный)
    SHAPE("shape", false); // фигура из библиотеки: морфинг между ключами

    companion object {
        fun byId(id: String): Prop? = values().firstOrNull { it.id == id }
    }
}

/** Что анимируем: один слой или группа слоёв (компонент Vexel собран в группу). [ref] - id слоя или имя группы. */
data class Target(val group: Boolean, val ref: String) {
    val key: String get() = (if (group) "g:" else "n:") + ref
}

/**
 * Ключевой кадр. [t] - миллисекунды. Число лежит в [v], цвет в [argb], фигура в [shape].
 * [curve] задаёт скорость на отрезке от этого ключа до следующего.
 */
data class Key(
    val t: Int,
    val v: Float = 0f,
    val argb: Int = 0,
    val shape: String = "",
    val curve: Curve = CurvePresets.Standard,
    /** Слот, из которого пришёл ключ (заполняется при сборке дорожек из слотов). */
    val blk: String = "",
)

data class Track(val id: String, val target: Target, val prop: Prop, val keys: List<Key>) {
    fun keyAt(tMs: Int, tolerance: Int = 1): Int = keys.indexOfFirst { abs(it.t - tMs) <= tolerance }
}

/** Проект анимации: исходный документ Vexel и дорожки поверх него. */
data class MotionDoc(
    val id: String,
    val name: String,
    val project: Project,
    val durationMs: Int = 3000,
    val fps: Int = 60,
    val loop: Boolean = true,
    val tracks: List<Track> = emptyList(),
    val created: Long = 0L,
    val updated: Long = 0L,
) {
    val nodes: List<Node> get() = project.nodes

    fun trackOf(target: Target, prop: Prop): Track? = tracks.firstOrNull { it.target == target && it.prop == prop }

    fun tracksOf(target: Target): List<Track> = tracks.filter { it.target == target }

    /** Цели, которые существуют в документе: группы и слои. */
    fun hasTarget(t: Target): Boolean =
        if (t.group) nodes.any { it.group == t.ref } else nodes.any { it.id == t.ref }

    /** Понятное имя цели: имя слоя, название компонента или первый слой группы (а не служебный id). */
    fun targetName(t: Target): String {
        if (!t.group) return nodes.firstOrNull { it.id == t.ref }?.name?.ifBlank { null } ?: "-"
        val comp = t.ref.substringAfter('~', "").takeIf { it.isNotEmpty() }?.let { github.qwenz.vexel.data.Components.nameOf(it) }
        if (comp != null) return comp
        val m = nodes.filter { it.group == t.ref }
        val first = m.firstOrNull()?.name?.ifBlank { null } ?: return "-"
        return if (m.size > 1) "$first +${m.size - 1}" else first
    }

    fun nodeOf(t: Target): Node? = if (t.group) null else nodes.firstOrNull { it.id == t.ref }

    /** Все слои цели (для группы - все члены). */
    fun membersOf(t: Target): List<Node> =
        if (t.group) nodes.filter { it.group == t.ref } else nodes.filter { it.id == t.ref }

    /** Цель для слоя: сначала группа (компонент целиком), если [preferGroup]. */
    fun targetFor(n: Node, preferGroup: Boolean): Target =
        if (preferGroup && n.group.isNotEmpty()) Target(true, n.group) else Target(false, n.id)

    /** Свойства, которые имеют смысл для цели. */
    fun propsFor(t: Target): List<Prop> {
        val base = listOf(Prop.X, Prop.Y, Prop.SCALE, Prop.SCALE_X, Prop.SCALE_Y, Prop.ROTATION, Prop.ROT_X, Prop.ROT_Y, Prop.OPACITY)
        if (t.group) return base
        val n = nodeOf(t) ?: return base
        val extra = ArrayList<Prop>()
        if (n.kind == NodeKind.RECT) extra += Prop.CORNER
        if (n.kind == NodeKind.SHAPE) extra += Prop.SHAPE
        if (n.kind != NodeKind.TEXT) { extra += Prop.WIDTH; extra += Prop.HEIGHT }
        if (n.kind != NodeKind.IMAGE) extra += Prop.FILL
        extra += Prop.BLUR
        if (n.kind != NodeKind.TEXT) extra += Prop.THICKEN
        extra += Prop.SHADOW
        return base + extra
    }

    /** Убирает дорожки к слоям, которых больше нет (после замены исходника из Vexel). */
    fun pruned(): MotionDoc = copy(tracks = tracks.filter { hasTarget(it.target) && it.keys.isNotEmpty() })

    // ------------------------------------------------------------------ правки (всё неизменяемое, для undo)

    private fun replaceTrack(tr: Track): MotionDoc {
        val i = tracks.indexOfFirst { it.id == tr.id }
        return when {
            tr.keys.isEmpty() -> copy(tracks = tracks.filter { it.id != tr.id })
            i >= 0 -> copy(tracks = tracks.toMutableList().also { it[i] = tr })
            else -> copy(tracks = tracks + tr)
        }
    }

    /** Ставит ключ на дорожку цели (создаёт дорожку, если её нет). Ключ в той же миллисекунде заменяется. */
    fun withKey(target: Target, prop: Prop, key: Key): MotionDoc {
        val tr = trackOf(target, prop) ?: Track(newId(), target, prop, emptyList())
        val keys = tr.keys.filter { abs(it.t - key.t) > 1 } + key
        return replaceTrack(tr.copy(keys = keys.sortedBy { it.t }))
    }

    fun withoutKey(trackId: String, index: Int): MotionDoc {
        val tr = tracks.firstOrNull { it.id == trackId } ?: return this
        if (index !in tr.keys.indices) return this
        return replaceTrack(tr.copy(keys = tr.keys.filterIndexed { i, _ -> i != index }))
    }

    fun withoutTrack(trackId: String): MotionDoc = copy(tracks = tracks.filter { it.id != trackId })

    fun withKeyChanged(trackId: String, index: Int, f: (Key) -> Key): MotionDoc {
        val tr = tracks.firstOrNull { it.id == trackId } ?: return this
        if (index !in tr.keys.indices) return this
        val keys = tr.keys.toMutableList()
        keys[index] = f(keys[index])
        return replaceTrack(tr.copy(keys = keys.sortedBy { it.t }))
    }

    /** Переносит ключ во времени; возвращает новый документ и новый индекс ключа. */
    fun withKeyMoved(trackId: String, index: Int, newT: Int): Pair<MotionDoc, Int> {
        val tr = tracks.firstOrNull { it.id == trackId } ?: return this to index
        if (index !in tr.keys.indices) return this to index
        val t = newT.coerceIn(0, durationMs)
        val moved = tr.keys[index].copy(t = t)
        val rest = tr.keys.filterIndexed { i, k -> i != index && abs(k.t - t) > 1 }
        val keys = (rest + moved).sortedBy { it.t }
        return replaceTrack(tr.copy(keys = keys)) to keys.indexOfFirst { it.t == t }
    }

    /** Добавляет дорожки (шаблон анимации); дорожка с той же целью и свойством заменяется. */
    fun withTracks(add: List<Track>): MotionDoc {
        var d = this
        for (a in add) {
            val old = d.trackOf(a.target, a.prop)
            val merged = if (old == null) a else old.copy(keys = (old.keys.filter { k -> a.keys.none { abs(it.t - k.t) <= 1 } } + a.keys).sortedBy { it.t })
            d = d.replaceTrack(merged)
        }
        return d
    }

    /** Самая поздняя метка времени среди ключей. */
    fun lastKeyTime(): Int = tracks.maxOfOrNull { tr -> tr.keys.maxOfOrNull { it.t } ?: 0 } ?: 0
}

/** Состояние морфинга фигуры в данный момент. */
class ShapeBlend(val from: String, val to: String, val progress: Float)

/** Итог расчёта: слои в нужный момент и морфинг для SHAPE-слоёв (id слоя -> состояние). */
class Frame(val nodes: List<Node>, val blends: Map<String, ShapeBlend>)

/**
 * Считает кадр анимации. Создаётся один раз на документ и считает любой момент времени.
 */
class Evaluator(private val doc: MotionDoc) {
    private val base = doc.project.nodes
    private val nodeTracks: Map<String, List<Track>> =
        doc.tracks.filter { !it.target.group && it.keys.isNotEmpty() }.groupBy { it.target.ref }
    private val groupTracks: Map<String, List<Track>> =
        doc.tracks.filter { it.target.group && it.keys.isNotEmpty() }.groupBy { it.target.ref }
    private val pivots: Map<String, Pair<Float, Float>> =
        groupTracks.keys.associateWith { g ->
            val box = boundsOf(base.filter { it.group == g })
            (box?.cx ?: 0f) to (box?.cy ?: 0f)
        }

    val hasTracks: Boolean get() = nodeTracks.isNotEmpty() || groupTracks.isNotEmpty()

    fun frame(tMs: Float): Frame {
        if (!hasTracks) return Frame(base, emptyMap())
        val blends = HashMap<String, ShapeBlend>()
        val out = ArrayList<Node>(base.size)
        for (n in base) {
            val own = nodeTracks[n.id]
            val grp = if (n.group.isNotEmpty()) groupTracks[n.group] else null
            if (own == null && grp == null) { out += n; continue }
            out += apply(n, own, grp, tMs, blends)
        }
        return Frame(out, blends)
    }

    private class Xf {
        var dx = 0f; var dy = 0f; var sx = 1f; var sy = 1f; var rot = 0f; var op = 1f; var rx = 0f; var ry = 0f
        var corner: Float? = null; var blur: Float? = null; var fill: Int? = null
        var thicken: Float? = null; var shadow: Float? = null
        var w: Float? = null; var h: Float? = null
    }

    private fun collect(tracks: List<Track>?, n: Node?, t: Float, blends: MutableMap<String, ShapeBlend>): Xf {
        val x = Xf()
        if (tracks == null) return x
        for (tr in tracks) {
            when (tr.prop) {
                Prop.X -> x.dx = numberAt(tr, t, 0f)
                Prop.Y -> x.dy = numberAt(tr, t, 0f)
                Prop.SCALE -> { val s = numberAt(tr, t, 1f); x.sx *= s; x.sy *= s }
                Prop.SCALE_X -> x.sx *= numberAt(tr, t, 1f)
                Prop.SCALE_Y -> x.sy *= numberAt(tr, t, 1f)
                Prop.ROTATION -> x.rot = numberAt(tr, t, 0f)
                Prop.ROT_X -> x.rx = numberAt(tr, t, 0f)
                Prop.ROT_Y -> x.ry = numberAt(tr, t, 0f)
                Prop.OPACITY -> x.op = numberAt(tr, t, 1f).coerceIn(0f, 1f)
                Prop.CORNER -> if (n != null) x.corner = numberAt(tr, t, n.corner).coerceAtLeast(0f)
                Prop.BLUR -> if (n != null) x.blur = numberAt(tr, t, n.softBlur).coerceAtLeast(0f)
                Prop.THICKEN -> if (n != null) x.thicken = numberAt(tr, t, n.thicken)
                Prop.SHADOW -> if (n != null) x.shadow = numberAt(tr, t, n.shadowBlur).coerceAtLeast(0f)
                Prop.WIDTH -> if (n != null) x.w = numberAt(tr, t, n.w).coerceAtLeast(0f)
                Prop.HEIGHT -> if (n != null) x.h = numberAt(tr, t, n.h).coerceAtLeast(0f)
                Prop.FILL -> if (n != null) x.fill = colorAt(tr, t, n.fill)
                Prop.SHAPE -> if (n != null && n.kind == NodeKind.SHAPE) blends[n.id] = shapeAt(tr, t, n.shapeId)
            }
        }
        return x
    }

    private fun apply(n: Node, own: List<Track>?, grp: List<Track>?, t: Float, blends: MutableMap<String, ShapeBlend>): Node {
        val a = collect(own, n, t, blends)
        val s = min(a.sx, a.sy)
        val bw = a.w ?: n.w
        val bh = a.h ?: n.h
        var w = bw * a.sx
        var h = bh * a.sy
        // левый и верхний край задаются исходным положением; масштаб идёт от центра
        var cx = n.x + bw / 2f + a.dx
        var cy = n.y + bh / 2f + a.dy
        var rotation = n.rotation + a.rot
        var rotX = n.rotX + a.rx
        var rotY = n.rotY + a.ry
        var opacity = n.opacity * a.op
        var stroke = n.strokeWidth * s
        var fontSize = n.fontSize * s
        var shBlur = n.shadowBlur * s
        var shDx = n.shadowDx * s
        var shDy = n.shadowDy * s
        var corner = a.corner ?: (n.corner * s)
        var blur = a.blur ?: (n.softBlur * s)
        var thicken = a.thicken ?: (n.thicken * s)
        val fill = a.fill ?: n.fill

        if (grp != null) {
            val g = collect(grp, null, t, blends)
            val (px, py) = pivots[n.group] ?: (n.cx to n.cy)
            val vx = (cx - px) * g.sx
            val vy = (cy - py) * g.sy
            val (rx, ry) = rotate(vx, vy, g.rot)
            cx = px + g.dx + rx
            cy = py + g.dy + ry
            w *= g.sx; h *= g.sy
            rotation += g.rot
            rotX += g.rx; rotY += g.ry
            opacity *= g.op
            val gs = min(g.sx, g.sy)
            stroke *= gs; fontSize *= gs; shBlur *= gs; shDx *= gs; shDy *= gs; corner *= gs; blur *= gs; thicken *= gs
        }
        return n.copy(
            x = cx - w / 2f, y = cy - h / 2f, w = w, h = h,
            rotation = rotation, rotX = rotX, rotY = rotY, opacity = opacity.coerceIn(0f, 1f), strokeWidth = stroke, fontSize = fontSize,
            shadowBlur = a.shadow ?: shBlur, shadowDx = shDx, shadowDy = shDy, corner = corner, softBlur = blur, fill = fill, thicken = thicken,
        )
    }

    companion object {
        /** Номер отрезка: i такое, что keys[i].t <= t < keys[i+1].t; -1 - до первого ключа, size-1 - после последнего. */
        private fun segment(keys: List<Key>, t: Float): Int {
            if (t < keys.first().t) return -1
            for (i in 0 until keys.size - 1) if (t < keys[i + 1].t) return i
            return keys.size - 1
        }

        private fun progress(a: Key, b: Key, t: Float): Float {
            // между ключами разных слотов значение держится, а не ползёт к следующему
            if (a.blk != b.blk) return 0f
            val span = (b.t - a.t).toFloat()
            if (span <= 0f) return 1f
            return a.curve.at(((t - a.t) / span).coerceIn(0f, 1f))
        }

        fun numberAt(tr: Track, t: Float, rest: Float): Float {
            val k = tr.keys
            if (k.isEmpty()) return rest
            val i = segment(k, t)
            if (i < 0) return k.first().v
            if (i >= k.size - 1) return k.last().v
            val p = progress(k[i], k[i + 1], t)
            return k[i].v + (k[i + 1].v - k[i].v) * p
        }

        fun colorAt(tr: Track, t: Float, rest: Int): Int {
            val k = tr.keys
            if (k.isEmpty()) return rest
            val i = segment(k, t)
            if (i < 0) return k.first().argb
            if (i >= k.size - 1) return k.last().argb
            return lerpArgb(k[i].argb, k[i + 1].argb, progress(k[i], k[i + 1], t).coerceIn(0f, 1f))
        }

        fun shapeAt(tr: Track, t: Float, rest: String): ShapeBlend {
            val k = tr.keys
            if (k.isEmpty()) return ShapeBlend(rest, rest, 0f)
            val i = segment(k, t)
            if (i < 0) return ShapeBlend(k.first().shape, k.first().shape, 0f)
            if (i >= k.size - 1) return ShapeBlend(k.last().shape, k.last().shape, 0f)
            return ShapeBlend(k[i].shape, k[i + 1].shape, progress(k[i], k[i + 1], t))
        }

        fun lerpArgb(a: Int, b: Int, f: Float): Int {
            fun ch(sh: Int): Int {
                val x = (a ushr sh) and 255
                val y = (b ushr sh) and 255
                return (x + (y - x) * f).roundToInt().coerceIn(0, 255)
            }
            return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }
}
