package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Интерактивное «назад» iOS: потянул от левого края - страница едет за пальцем 1:1, под ней виден предыдущий экран
 * с затемнением; на отпускании решает проекция скорости (как в UINavigationController). Вне стиля iOS не делает ничего.
 */
@Composable
fun IosEdgeSwipeBack(onBack: () -> Unit, content: @Composable () -> Unit) {
    if (!UiStyle.ios) { content(); return }
    val x = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var w by remember { mutableFloatStateOf(1f) }
    val drag = rememberDraggableState { dx -> scope.launch { x.snapTo((x.value + dx).coerceIn(0f, w)) } }
    Box(
        Modifier.fillMaxSize().onSizeChanged { w = it.width.toFloat().coerceAtLeast(1f) }
            .background(Color.Black.copy(alpha = 0.22f * (1f - x.value / w))),
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationX = x.value
                shadowElevation = if (x.value > 0f) 40f else 0f
                shape = RectangleShape
                clip = false
            },
        ) { content() }
        // краевая зона жеста
        Box(
            Modifier.align(Alignment.CenterStart).width(20.dp).fillMaxHeight().draggable(
                state = drag, orientation = Orientation.Horizontal,
                onDragStopped = { v ->
                    val projected = x.value + v * 0.2f
                    if (projected > w * 0.5f) {
                        scope.launch { x.animateTo(w, spring(1f, 500f), v); onBack(); x.snapTo(0f) }
                    } else scope.launch { x.animateTo(0f, spring(0.85f, 450f), v) }
                },
            ),
        )
    }
}
