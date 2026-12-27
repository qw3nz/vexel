package github.qwenz.vexel.anim

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Кривая скорости (easing): превращает прогресс отрезка 0..1 в прогресс значения.
 * Значение может выходить за 0..1 (перелёт пружины, Back, Elastic): так и задумано.
 * Чистый Kotlin, без Android: ядро проверяется обычными тестами на JVM.
 */
sealed class Curve {
    abstract fun at(t: Float): Float

    /** Строка для хранения в проекте: короткий код и числа. */
    abstract fun encode(): String

    /** Скорость изменения значения (производная по прогрессу), для графика скорости. */
    fun speed(t: Float): Float {
        val h = 1f / 400f
        val a = max(0f, t - h)
        val b = min(1f, t + h)
        return (at(b) - at(a)) / (b - a)
    }

    object Linear : Curve() {
        override fun at(t: Float) = t.coerceIn(0f, 1f)
        override fun encode() = "lin"
    }

    /** Кубическая кривая Безье как в CSS и Compose [CubicBezierEasing]: (0,0), (x1,y1), (x2,y2), (1,1). */
    data class Bezier(val x1: Float, val y1: Float, val x2: Float, val y2: Float) : Curve() {
        override fun at(t: Float): Float {
            if (t <= 0f) return 0f
            if (t >= 1f) return 1f
            val s = solveBezierX(0f, x1, x2, 1f, t)
            return bez(0f, y1, y2, 1f, s)
        }
        override fun encode() = "bz:" + nums(x1, y1, x2, y2)
    }

    /**
     * Цепочка кубических кривых (составной путь), например Emphasized из Material 3.
     * [segs]: по 6 чисел на сегмент - c1x, c1y, c2x, c2y, конец x, конец y. Начало - (0,0).
     */
    data class Chain(val segs: List<Float>) : Curve() {
        override fun at(t: Float): Float {
            if (t <= 0f) return 0f
            if (t >= 1f) return 1f
            var px = 0f
            var py = 0f
            var i = 0
            while (i + 5 < segs.size) {
                val c1x = segs[i]; val c1y = segs[i + 1]; val c2x = segs[i + 2]; val c2y = segs[i + 3]
                val ex = segs[i + 4]; val ey = segs[i + 5]
                if (t <= ex || i + 6 >= segs.size) {
                    val s = solveBezierX(px, c1x, c2x, ex, t)
                    return bez(py, c1y, c2y, ey, s)
                }
                px = ex; py = ey
                i += 6
            }
            return t
        }
        override fun encode() = "ch:" + nums(*segs.toFloatArray())
    }

    /**
     * Пружина, та же физика, что у spring() в Compose: масса 1, жёсткость [stiffness], коэффициент затухания [damping].
     * Время растягивается на отрезок между ключами: [settleSeconds] - сколько пружина успокаивается сама.
     */
    data class Spring(val stiffness: Float, val damping: Float) : Curve() {
        private val k = stiffness.coerceIn(1f, 20000f)
        private val z = damping.coerceIn(0.02f, 5f)

        /** Время, за которое пружина входит в допуск 0.2% и остаётся там, секунды. */
        val settleSeconds: Float by lazy {
            val step = 1f / 240f
            var last = 0f
            var t = 0f
            while (t < 12f) {
                if (abs(1f - response(t)) > 0.002f) last = t
                t += step
            }
            (last + step).coerceIn(0.05f, 12f)
        }

        val settleMs: Int get() = (settleSeconds * 1000f).roundToInt()

        /** Реальный отклик пружины на ступеньку 0 -> 1 в момент [sec] секунд. */
        fun response(sec: Float): Float {
            val w0 = sqrt(k)
            return when {
                z < 0.9999f -> {
                    val wd = w0 * sqrt(1f - z * z)
                    val e = exp(-z * w0 * sec)
                    1f - e * (cos(wd * sec) + z * w0 / wd * sin(wd * sec))
                }
                z <= 1.0001f -> 1f - exp(-w0 * sec) * (1f + w0 * sec)
                else -> {
                    val r = w0 * sqrt(z * z - 1f)
                    val r1 = -z * w0 + r
                    val r2 = -z * w0 - r
                    1f + (-r2 / (r2 - r1)) * exp(r1 * sec) + (r1 / (r2 - r1)) * exp(r2 * sec)
                }
            }
        }

        override fun at(t: Float): Float {
            if (t <= 0f) return 0f
            if (t >= 1f) return 1f
            return response(t * settleSeconds)
        }
        override fun encode() = "sp:" + nums(stiffness, damping)
    }

    /** Мячик: падает на конечное значение и подпрыгивает [bounces] раз, каждый отскок ниже ([restitution] 0..1). */
    data class Bounce(val bounces: Int, val restitution: Float) : Curve() {
        private val n = bounces.coerceIn(1, 8)
        private val e = restitution.coerceIn(0.1f, 0.9f)
        private val total: Float by lazy {
            var s = 1f
            for (i in 1..n) s += 2f * e.pow(i)
            s
        }

        override fun at(t: Float): Float {
            if (t <= 0f) return 0f
            if (t >= 1f) return 1f
            var tau = t * total
            if (tau <= 1f) return tau * tau
            tau -= 1f
            for (i in 1..n) {
                val dur = 2f * e.pow(i)
                if (tau <= dur) {
                    val h = e.pow(2 * i)
                    val d = tau - dur / 2f
                    return 1f - (h - d * d)
                }
                tau -= dur
            }
            return 1f
        }
        override fun encode() = "bn:" + nums(bounces.toFloat(), restitution)
    }

    /** Резинка: колеблется около конечного значения и затухает. [cycles] - число колебаний, [decay] - скорость затухания. */
    data class Elastic(val cycles: Float, val decay: Float) : Curve() {
        override fun at(t: Float): Float {
            if (t <= 0f) return 0f
            if (t >= 1f) return 1f
            val c = cycles.coerceIn(0.5f, 10f)
            val d = decay.coerceIn(2f, 20f)
            return (2.0.pow((-d * t).toDouble()) * sin((2.0 * PI * c * t - PI / 2.0))).toFloat() + 1f
        }
        override fun encode() = "el:" + nums(cycles, decay)
    }

    /** Ступени: значение меняется скачками. [jumpEnd] - скачок в конце ступени, иначе в начале. */
    data class Steps(val count: Int, val jumpEnd: Boolean = true) : Curve() {
        override fun at(t: Float): Float {
            val n = count.coerceIn(1, 64)
            if (t <= 0f) return if (jumpEnd) 0f else 1f / n
            if (t >= 1f) return 1f
            val i = if (jumpEnd) kotlin.math.floor(t * n) else kotlin.math.floor(t * n) + 1f
            return (i / n).coerceIn(0f, 1f)
        }
        override fun encode() = "st:$count," + (if (jumpEnd) 1 else 0)
    }

    companion object {
        fun decode(s: String): Curve = runCatching {
            val kind = s.substringBefore(':')
            val a = if (s.contains(':')) s.substringAfter(':').split(',').map { it.trim().toFloat() } else emptyList()
            when (kind) {
                "bz" -> Bezier(a[0], a[1], a[2], a[3])
                "ch" -> Chain(a)
                "sp" -> Spring(a[0], a[1])
                "bn" -> Bounce(a[0].toInt(), a[1])
                "el" -> Elastic(a[0], a[1])
                "st" -> Steps(a[0].toInt(), a.getOrElse(1) { 1f } != 0f)
                else -> Linear
            }
        }.getOrDefault(Linear)

        internal fun nums(vararg v: Float): String = v.joinToString(",") { fmt(it) }
        internal fun fmt(v: Float): String =
            String.format(Locale.US, "%.6f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }
    }
}

private fun bez(a: Float, b: Float, c: Float, d: Float, s: Float): Float {
    val u = 1f - s
    return u * u * u * a + 3f * u * u * s * b + 3f * u * s * s * c + s * s * s * d
}

private fun bezDx(a: Float, b: Float, c: Float, d: Float, s: Float): Float {
    val u = 1f - s
    return 3f * u * u * (b - a) + 6f * u * s * (c - b) + 3f * s * s * (d - c)
}

/** Находит параметр s, при котором x(s) = [x]: сначала Ньютон, при плохой сходимости - деление пополам. */
private fun solveBezierX(a: Float, b: Float, c: Float, d: Float, x: Float): Float {
    var s = if (d - a > 1e-6f) ((x - a) / (d - a)).coerceIn(0f, 1f) else x
    for (i in 0 until 8) {
        val err = bez(a, b, c, d, s) - x
        if (abs(err) < 1e-5f) return s
        val dx = bezDx(a, b, c, d, s)
        if (abs(dx) < 1e-5f) break
        s = (s - err / dx).coerceIn(0f, 1f)
    }
    var lo = 0f
    var hi = 1f
    s = x.coerceIn(0f, 1f)
    for (i in 0 until 40) {
        val v = bez(a, b, c, d, s)
        if (abs(v - x) < 1e-5f) break
        if (v < x) lo = s else hi = s
        s = (lo + hi) / 2f
    }
    return s
}

/** Готовая кривая из каталога: [id] - ключ перевода "curve.<id>", [name] - английское имя по умолчанию. */
class CurvePreset(val id: String, val name: String, val curve: Curve)

class CurveGroup(val id: String, val name: String, val presets: List<CurvePreset>)

/** Каталог шаблонов кривых: токены Material 3, пружины Expressive, перелёты, отскоки, ступени. */
object CurvePresets {
    private fun bz(id: String, name: String, a: Float, b: Float, c: Float, d: Float) = CurvePreset(id, name, Curve.Bezier(a, b, c, d))
    private fun sp(id: String, name: String, k: Float, z: Float) = CurvePreset(id, name, Curve.Spring(k, z))

    /** Emphasized из Material 3 - составной путь из двух кубических кривых. */
    val Emphasized = Curve.Chain(listOf(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f, 0.208333f, 0.82f, 0.25f, 1f, 1f, 1f))

    val Standard = Curve.Bezier(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = Curve.Bezier(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = Curve.Bezier(0.3f, 0f, 0.8f, 0.15f)

    /** Пружины движения Expressive: быстрая, обычная, медленная. */
    val SpatialFast = Curve.Spring(800f, 0.6f)
    val SpatialDefault = Curve.Spring(380f, 0.8f)
    val SpatialSlow = Curve.Spring(200f, 0.8f)
    val EffectsDefault = Curve.Spring(1600f, 1f)

    val groups: List<CurveGroup> = listOf(
        CurveGroup("m3", "Material 3", listOf(
            CurvePreset("m3-emphasized", "Emphasized", Emphasized),
            CurvePreset("m3-standard", "Standard", Standard),
            CurvePreset("m3-emph-decel", "Emphasized decelerate", EmphasizedDecelerate),
            CurvePreset("m3-emph-accel", "Emphasized accelerate", EmphasizedAccelerate),
            bz("m3-std-decel", "Standard decelerate", 0f, 0f, 0f, 1f),
            bz("m3-std-accel", "Standard accelerate", 0.3f, 0f, 1f, 1f),
            bz("m3-legacy", "Legacy", 0.4f, 0f, 0.2f, 1f),
            bz("m3-legacy-decel", "Legacy decelerate", 0f, 0f, 0.2f, 1f),
            bz("m3-legacy-accel", "Legacy accelerate", 0.4f, 0f, 1f, 1f),
            CurvePreset("linear", "Linear", Curve.Linear),
        )),
        CurveGroup("springs-x", "Expressive springs", listOf(
            sp("x-spatial-fast", "Spatial fast", 800f, 0.6f),
            sp("x-spatial-default", "Spatial default", 380f, 0.8f),
            sp("x-spatial-slow", "Spatial slow", 200f, 0.8f),
            sp("x-effects-fast", "Effects fast", 3800f, 1f),
            sp("x-effects-default", "Effects default", 1600f, 1f),
            sp("x-effects-slow", "Effects slow", 800f, 1f),
            sp("s-spatial-fast", "Standard spatial fast", 1400f, 0.9f),
            sp("s-spatial-default", "Standard spatial default", 700f, 0.9f),
            sp("s-spatial-slow", "Standard spatial slow", 300f, 0.9f),
        )),
        CurveGroup("springs", "Springs", listOf(
            sp("spring-snappy", "Snappy", 900f, 0.85f),
            sp("spring-gentle", "Gentle", 120f, 0.9f),
            sp("spring-bouncy", "Bouncy", 300f, 0.35f),
            sp("spring-playful", "Playful", 200f, 0.5f),
            sp("spring-wobbly", "Wobbly", 180f, 0.2f),
            sp("spring-heavy", "Heavy", 100f, 0.7f),
            sp("spring-critical", "Critical", 400f, 1f),
            sp("spring-slow-over", "Slow overdamped", 150f, 1.6f),
        )),
        CurveGroup("overshoot", "Overshoot", listOf(
            bz("out-back", "Out back", 0.34f, 1.56f, 0.64f, 1f),
            bz("in-back", "In back", 0.36f, 0f, 0.66f, -0.56f),
            bz("inout-back", "In-out back", 0.68f, -0.6f, 0.32f, 1.6f),
            bz("anticipate", "Anticipate", 0.6f, -0.4f, 0.7f, 1f),
        )),
        CurveGroup("bounce", "Bounce and elastic", listOf(
            CurvePreset("bounce-2", "Bounce 2", Curve.Bounce(2, 0.5f)),
            CurvePreset("bounce-3", "Bounce 3", Curve.Bounce(3, 0.5f)),
            CurvePreset("bounce-5", "Bounce 5", Curve.Bounce(5, 0.6f)),
            CurvePreset("elastic-soft", "Elastic soft", Curve.Elastic(2.5f, 9f)),
            CurvePreset("elastic-strong", "Elastic strong", Curve.Elastic(3.5f, 6f)),
        )),
        CurveGroup("classic", "Classic", listOf(
            bz("out-expo", "Out expo", 0.16f, 1f, 0.3f, 1f),
            bz("in-expo", "In expo", 0.7f, 0f, 0.84f, 0f),
            bz("out-quint", "Out quint", 0.22f, 1f, 0.36f, 1f),
            bz("inout-cubic", "In-out cubic", 0.65f, 0f, 0.35f, 1f),
            bz("out-circ", "Out circ", 0f, 0.55f, 0.45f, 1f),
            bz("inout-sine", "In-out sine", 0.37f, 0f, 0.63f, 1f),
        )),
        CurveGroup("steps", "Steps", listOf(
            CurvePreset("hold", "Hold", Curve.Steps(1, true)),
            CurvePreset("steps-4", "Steps 4", Curve.Steps(4, true)),
            CurvePreset("steps-8", "Steps 8", Curve.Steps(8, true)),
        )),
    )

    val all: List<CurvePreset> = groups.flatMap { it.presets }

    /** Подходящий шаблон для кривой (по точному совпадению), иначе null. */
    fun find(c: Curve): CurvePreset? = all.firstOrNull { it.curve == c }
}

/** Код Compose для кривой: AnimationSpec, который даёт то же движение. [durationMs] - длина отрезка между ключами. */
fun Curve.composeCode(durationMs: Int): String = when (this) {
    is Curve.Linear -> "tween(durationMillis = $durationMs, easing = LinearEasing)"
    is Curve.Bezier ->
        "tween(durationMillis = $durationMs, easing = CubicBezierEasing(${Curve.fmt(x1)}f, ${Curve.fmt(y1)}f, ${Curve.fmt(x2)}f, ${Curve.fmt(y2)}f))"
    is Curve.Chain -> "tween(durationMillis = $durationMs, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)) // приближение составной кривой Emphasized"
    is Curve.Spring ->
        "spring(dampingRatio = ${Curve.fmt(damping)}f, stiffness = ${Curve.fmt(stiffness)}f) // само успокаивается за ~${settleMs} мс"
    is Curve.Bounce -> "tween(durationMillis = $durationMs, easing = Easing { f -> /* отскок: ${bounces}, упругость ${Curve.fmt(restitution)} */ bounceOut(f) })"
    is Curve.Elastic -> "tween(durationMillis = $durationMs, easing = Easing { f -> elasticOut(f) })"
    is Curve.Steps -> "tween(durationMillis = $durationMs, easing = Easing { f -> (kotlin.math.floor(f * $count) / $count).coerceAtMost(1f) })"
}
