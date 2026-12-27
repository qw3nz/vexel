package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Слайдер Material 3 Expressive: толстая дорожка, зазор вокруг вертикального бегунка-планки, точка на конце.
 * Под пальцем планка сужается. Палец ловится сразу, без порога сдвига.
 */
@Composable
internal fun M3eSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier, enabled: Boolean, valueRange: ClosedFloatingPointRange<Float>) {
    val cs = MaterialTheme.colorScheme
    val cb by rememberUpdatedState(onValueChange)
    val lo = valueRange.start
    val span = (valueRange.endInclusive - lo).coerceAtLeast(0.000001f)
    val frac = ((value - lo) / span).coerceIn(0f, 1f)
    var down by remember { mutableStateOf(false) }
    val bar by animateDpAsState(if (down) 2.dp else 4.dp, spring(stiffness = 600f), label = "m3eBar")
    val active = if (enabled) cs.primary else cs.onSurface.copy(alpha = 0.38f)
    val idle = if (enabled) cs.secondaryContainer else cs.onSurface.copy(alpha = 0.12f)
    Canvas(
        modifier.fillMaxWidth().height(44.dp).pointerInput(valueRange, enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val d = awaitFirstDown(requireUnconsumed = false)
                val pad = 2.dp.toPx()
                fun at(x: Float) { cb(lo + span * ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)) }
                down = true
                at(d.position.x); d.consume()
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull { it.id == d.id } ?: break
                    if (!c.pressed) break
                    at(c.position.x); c.consume()
                }
                down = false
            }
        },
    ) {
        val pad = 2.dp.toPx()
        val w = size.width - 2 * pad
        val cy = size.height / 2f
        val th = 16.dp.toPx()
        val x = pad + w * frac
        val half = bar.toPx() / 2f
        val gap = 6.dp.toPx()
        val big = CornerRadius(th / 2f)
        val small = CornerRadius(2.dp.toPx())
        val left = x - half - gap
        if (left > pad + 1f) {
            val p = Path()
            p.addRoundRect(RoundRect(pad, cy - th / 2f, left, cy + th / 2f, big, small, small, big))
            drawPath(p, active)
        }
        val right = x + half + gap
        val end = pad + w
        if (end - right > 1f) {
            val p = Path()
            p.addRoundRect(RoundRect(right, cy - th / 2f, end, cy + th / 2f, small, big, big, small))
            drawPath(p, idle)
            if (end - right > 20.dp.toPx()) drawCircle(active, 2.dp.toPx(), Offset(end - th / 2f, cy))
        }
        drawRoundRect(active, Offset(x - half, cy - 22.dp.toPx() + 2.dp.toPx()), Size(half * 2f, 40.dp.toPx()), CornerRadius(half))
    }
}
