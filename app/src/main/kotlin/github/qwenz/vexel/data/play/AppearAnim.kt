package github.qwenz.vexel.data

import kotlin.math.min
import kotlin.math.sqrt

/**
 * Появление и исчезновение слоя в режиме 'Играть' (когда действие 'показать/скрыть' меняет его видимость).
 * Движение - пружина: 0 - плавная без отскока, 1..3 - пружины Material 3 Expressive для перемещений
 * (быстрая 0.6/800, обычная 0.8/380, медленная 0.8/200: у них есть лёгкий отскок).
 */
object AppearAnim {
    const val NONE = 0; const val FADE = 1; const val SCALE = 2; const val UP = 3; const val DOWN = 4; const val LEFT = 5; const val RIGHT = 6; const val POP = 7
    val TYPES = listOf(NONE, FADE, SCALE, UP, DOWN, LEFT, RIGHT, POP)

    /** (коэффициент затухания, жёсткость) пружин по номеру. */
    private val SPRINGS = listOf(1.0f to 500f, 0.6f to 800f, 0.8f to 380f, 0.8f to 200f)
    private const val SLIDE = 48f

    /** Один шаг пружины: s[0] - значение (0 скрыт, 1 показан; может выходить за 1 при отскоке), s[1] - скорость. */
    fun step(s: FloatArray, target: Float, spring: Int, dt: Float) {
        val (zeta, k) = SPRINGS[spring.coerceIn(0, SPRINGS.lastIndex)]
        val c = 2f * zeta * sqrt(k)
        var x = s[0]; var v = s[1]
        var left = dt.coerceIn(0f, 1f / 15f)
        val h = 1f / 240f
        while (left > 1e-5f) {
            val d = min(h, left)
            v += (-k * (x - target) - c * v) * d
            x += v * d
            left -= d
        }
        s[0] = x; s[1] = v
    }

    private fun scaled(n: Node, s: Float): Node {
        val r = n.copy(x = n.cx - n.w * s / 2f, y = n.cy - n.h * s / 2f, w = n.w * s, h = n.h * s)
        return if (n.kind == NodeKind.TEXT) r.copy(fontSize = n.fontSize * s) else r
    }

    /** Слой [n] на стадии появления [p]. */
    fun apply(n: Node, p: Float): Node {
        val a = p.coerceIn(0f, 1f)
        val vis = p > 0.003f
        // текст не масштабируется (иначе кегль и переносы скачут): вместо масштаба - появление с лёгким подъёмом
        if (n.kind == NodeKind.TEXT && (n.appear == SCALE || n.appear == POP))
            return n.copy(visible = vis, y = n.y + (1f - p) * 12f, opacity = n.opacity * a)
        return when (n.appear) {
            FADE -> n.copy(visible = vis, opacity = n.opacity * a)
            SCALE -> scaled(n, 0.5f + 0.5f * p).copy(visible = vis, opacity = n.opacity * a)
            POP -> scaled(n, (0.3f + 0.7f * p).coerceAtLeast(0.01f)).copy(visible = vis, opacity = n.opacity * min(1f, a * 2f))
            UP -> n.copy(visible = vis, y = n.y + (1f - p) * SLIDE, opacity = n.opacity * a)
            DOWN -> n.copy(visible = vis, y = n.y - (1f - p) * SLIDE, opacity = n.opacity * a)
            LEFT -> n.copy(visible = vis, x = n.x + (1f - p) * SLIDE, opacity = n.opacity * a)
            RIGHT -> n.copy(visible = vis, x = n.x - (1f - p) * SLIDE, opacity = n.opacity * a)
            else -> n.copy(visible = vis)
        }
    }
}
