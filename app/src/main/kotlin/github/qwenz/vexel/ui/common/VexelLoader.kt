package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Фирменный индикатор загрузки Vexel: четыре слоя-квадрата вращаются и по очереди превращаются в круги. */
@Composable
fun VexelLoader(modifier: Modifier = Modifier.size(32.dp), color: Color = MaterialTheme.colorScheme.primary) {
    val anim = rememberInfiniteTransition(label = "vexel-loader")
    val p by anim.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Canvas(modifier) {
        val s = size.minDimension
        val cell = s * 0.36f
        val off = s * 0.24f
        rotate(p * 360f) {
            for (i in 0 until 4) {
                val wave = 0.5f + 0.5f * sin((p * 2f - i * 0.25f) * 2f * PI.toFloat())
                val d = cell * (0.7f + 0.3f * wave)
                val cx = center.x + if (i == 1 || i == 2) off else -off
                val cy = center.y + if (i >= 2) off else -off
                drawRoundRect(color.copy(alpha = color.alpha * (0.55f + 0.45f * wave)), Offset(cx - d / 2f, cy - d / 2f), Size(d, d), CornerRadius(d * (0.2f + 0.3f * wave)))
            }
        }
    }
}
