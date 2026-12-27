package github.qwenz.vexel.anim

import github.qwenz.vexel.data.newId
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** Настройки орбиты: время одного круга, число кругов, наклон эллипса (0 - плоская линия, 1 - круг), направление. */
class OrbitSpec(
    val durationMs: Int = 4000,
    val revolutions: Float = 1f,
    val tilt: Float = 0.45f,
    val reverse: Boolean = false,
)

/**
 * Орбита: один слой (центр) стоит на месте, остальные летают вокруг него по наклонному эллипсу.
 * Ближняя к зрителю часть круга крупнее и ярче, дальняя мельче и прозрачнее - получается объём без настоящей 3D.
 */
object Orbit {
    private class Item(val target: Target, val cx: Float, val cy: Float, val size: Float)

    /** Дорожки орбиты для слоёв [ids] или null, если слоёв меньше двух. Центр - слой ближе всего к середине (при двух - первый). */
    fun tracks(doc: MotionDoc, ids: List<String>, start: Int, spec: OrbitSpec = OrbitSpec()): List<Track>? {
        val seen = HashSet<String>()
        val units = ArrayList<Item>()
        for (id in ids) {
            val n = doc.nodes.firstOrNull { it.id == id } ?: continue
            val t = doc.targetFor(n, true)
            if (!seen.add(t.key)) continue
            val members = doc.membersOf(t)
            val minX = members.minOf { it.x }; val maxX = members.maxOf { it.x + it.w }
            val minY = members.minOf { it.y }; val maxY = members.maxOf { it.y + it.h }
            units += Item(t, (minX + maxX) / 2f, (minY + maxY) / 2f, max(maxX - minX, maxY - minY))
        }
        if (units.size < 2) return null
        val hub = if (units.size == 2) units[0] else {
            val mx = units.map { it.cx }.average().toFloat(); val my = units.map { it.cy }.average().toFloat()
            units.minByOrNull { hypot(it.cx - mx, it.cy - my) } ?: units[0]
        }
        val sats = units.filter { it !== hub }
        val avg = sats.map { hypot(it.cx - hub.cx, it.cy - hub.cy) }.average().toFloat()
        val r = max(avg, hub.size * 0.5f + sats.maxOf { it.size } * 0.5f + 40f)
        val ry = r * spec.tilt.coerceIn(0.05f, 1f)
        val dir = if (spec.reverse) -1f else 1f
        val lead = 500
        val steps = (24 * spec.revolutions).toInt().coerceAtLeast(8)
        val out = ArrayList<Track>()
        for ((i, u) in sats.withIndex()) {
            // фазы разнесены поровну; первой спутник стартует снизу (ближе к зрителю)
            val phase = (PI / 2.0).toFloat() + 2f * PI.toFloat() * i / sats.size
            val kx = ArrayList<Key>(); val ky = ArrayList<Key>(); val ks = ArrayList<Key>(); val ko = ArrayList<Key>()
            kx += Key(start, 0f, curve = CurvePresets.EmphasizedDecelerate)
            ky += Key(start, 0f, curve = CurvePresets.EmphasizedDecelerate)
            ks += Key(start, 1f, curve = CurvePresets.EmphasizedDecelerate)
            ko += Key(start, 1f, curve = CurvePresets.EmphasizedDecelerate)
            for (s in 0..steps) {
                val a = phase + dir * 2f * PI.toFloat() * spec.revolutions * s / steps
                val z = (sin(a) + 1f) / 2f // 1 - ближе к зрителю
                val t = start + lead + (spec.durationMs * spec.revolutions * s / steps).toInt()
                val px = hub.cx + r * cos(a)
                val py = hub.cy + ry * sin(a)
                kx += Key(t, px - u.cx, curve = Curve.Linear)
                ky += Key(t, py - u.cy, curve = Curve.Linear)
                ks += Key(t, 0.7f + 0.5f * z, curve = Curve.Linear)
                ko += Key(t, 0.6f + 0.4f * z, curve = Curve.Linear)
            }
            out += Track(newId(), u.target, Prop.X, kx)
            out += Track(newId(), u.target, Prop.Y, ky)
            out += Track(newId(), u.target, Prop.SCALE, ks)
            out += Track(newId(), u.target, Prop.OPACITY, ko)
        }
        return out
    }
}
