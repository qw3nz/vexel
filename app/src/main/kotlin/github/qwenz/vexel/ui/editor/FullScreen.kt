package github.qwenz.vexel.ui.editor

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.GlasmioOver
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.common.WithoutBackdrop
import github.qwenz.vexel.ui.common.recordGlasmio
import github.qwenz.vexel.ui.common.rememberGlasmioCanvas
import github.qwenz.vexel.ui.theme.IosMotion
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** true, когда полный экран доехал до места: тяжёлое содержимое можно строить, переход уже не дёрнется. */
val LocalScreenSettled = compositionLocalOf { true }

/**
 * Отдельный полноэкранный раздел редактора: плавно выезжает справа, под ним темнеет холст.
 * Назад - кнопкой, системным жестом (экран едет за пальцем) или от левого края.
 */
@Composable
fun FullScreen(
    visible: Boolean,
    onClose: () -> Unit,
    title: String,
    flash: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 0 - за правым краем, 1 - на месте
    val shown = remember { Animatable(0f) }
    val present by remember { derivedStateOf { shown.value > 0.001f } }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            // первый кадр тратится на построение экрана, ехать начинаем после него
            withFrameNanos { }
            shown.animateTo(1f, tween(420, easing = IosMotion.ease))
            settled = true
        } else {
            shown.animateTo(0f, tween(340, easing = IosMotion.ease))
            settled = false
        }
    }
    if (!visible && !present) return

    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = visible) { progress ->
        try {
            progress.collect { shown.snapTo(1f - it.progress * 0.4f) }
            onClose()
        } catch (e: CancellationException) {
            scope.launch { shown.animateTo(1f, tween(220, easing = IosMotion.ease)) }
            throw e
        }
    }

    var width by remember { mutableFloatStateOf(1f) }
    val drag = rememberDraggableState { dx -> scope.launch { shown.snapTo((shown.value - dx / width).coerceIn(0f, 1f)) } }
    val ground = MaterialTheme.colorScheme.surface
    // стекло кнопок на этом экране берёт картинку от его фона, а не от холста редактора под ним
    val glasmio = UiStyle.glasmioOn
    val canvas = rememberGlasmioCanvas(ground)

    Box(Modifier.fillMaxSize().onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.background(Color.Black.copy(alpha = 0.32f))
                .pointerInput(Unit) { detectTapGestures { } },
        )
        Box(Modifier.fillMaxSize().graphicsLayer {
            translationX = (1f - shown.value) * size.width
            // пока не начали ехать, экран не виден
            alpha = if (shown.value <= 0f) 0f else 1f
        }) {
            WithoutBackdrop {
                Surface(Modifier.fillMaxSize(), color = ground) {
                    Box(Modifier.fillMaxSize()) {
                        if (glasmio) Box(Modifier.fillMaxSize().recordGlasmio(canvas, true).background(ground))
                        GlasmioOver(canvas, glasmio) {
                            CompositionLocalProvider(LocalScreenSettled provides settled) {
                                Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        QIconButton(Ico.Back, onClose, label = tr("back"))
                                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        actions()
                                    }
                                    Column(Modifier.fillMaxWidth().weight(1f)) { content() }
                                    if (footer != null) Column(
                                        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        content = footer,
                                    )
                                }
                            }
                        }
                        // подсказки «скопировано/вставлено»: те, что на холсте, этим экраном закрыты
                        if (flash != null) Surface(
                            shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface,
                            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp),
                        ) { Text(flash, Modifier.padding(horizontal = 18.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.inverseOnSurface) }
                    }
                }
            }
        }
        // краевая зона жеста «назад»
        Box(
            Modifier.align(Alignment.CenterStart).width(18.dp).fillMaxHeight().draggable(
                state = drag, orientation = Orientation.Horizontal,
                onDragStopped = { velocity ->
                    val projected = shown.value - velocity * 0.2f / width
                    if (projected < 0.55f) onClose() else scope.launch { shown.animateTo(1f, tween(220, easing = IosMotion.ease)) }
                },
            ),
        )
    }
}
