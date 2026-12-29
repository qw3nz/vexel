package github.qwenz.vexel.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Как выглядит слой с зацикленной анимацией в момент [ms] миллисекунд. Сам слой не меняется: это только для показа. */
fun Node.looped(ms: Long): Node {
    if (loop == 0) return this
    val period = loopMs.coerceAtLeast(100)
    val p = (((ms % period).toFloat() / period - loopPhase) % 1f + 1f) % 1f
    return when (loop) {
        1 -> copy(rotation = rotation + 360f * p)
        2 -> scaled(1f + 0.18f * sin(2f * PI.toFloat() * p), 1f + 0.18f * sin(2f * PI.toFloat() * p))
        3 -> copy(y = y - h * 0.8f * sin(PI.toFloat() * (p * 2f).coerceAtMost(1f)))
        4 -> copy(opacity = opacity * (1f - 0.85f * p))
        5 -> scaled(1f, 0.35f + 0.65f * abs(sin(PI.toFloat() * p)))
        else -> this
    }
}

private fun Node.scaled(kx: Float, ky: Float): Node = copy(x = cx - w * kx / 2f, y = cy - h * ky / 2f, w = w * kx, h = h * ky)

fun List<Node>.hasLoops(): Boolean = any { it.loop != 0 && it.visible }
