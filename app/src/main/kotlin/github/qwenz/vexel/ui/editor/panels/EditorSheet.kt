package github.qwenz.vexel.ui.editor

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.draggable
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.iosEdgeFade
import github.qwenz.vexel.ui.theme.Motion

/**
 * Нижняя панель редактора (слои, стиль, вставка, выравнивание). Одно устройство для всех четырёх:
 *  - ручка сверху: потяни вверх - панель выше (две высоты: низкая и высокая), вниз - ниже, а с низкой - закрыть;
 *  - компактная шапка: название слева, крестик справа, без огромных заголовков;
 *  - содержимое прокручивается под шапкой и у нижнего края с мягким затуханием, а не обрезается линией.
 * Высоты считаются от высоты экрана, а не фиксированными 340 dp.
 */
@Composable
internal fun EditorSheet(title: String, onClose: () -> Unit, swipeClose: Boolean = true, content: @Composable () -> Unit) {
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val density = androidx.compose.ui.platform.LocalDensity.current
    val lowPx = with(density) { (screenH * 0.32f).coerceAtLeast(230.dp).toPx() }
    val highPx = with(density) { (screenH * 0.62f).toPx() }
    // высота содержимого в px: тянется за пальцем 1:1, после отпускания доезжает пружиной с учётом скорости
    val h = remember { androidx.compose.animation.core.Animatable(lowPx) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val expanded = h.value > (lowPx + highPx) / 2f
    val maxH = with(density) { h.value.coerceAtLeast(0f).toDp() }
    fun settle(velocity: Float) {
        // проекция: куда пришла бы панель, если бы продолжила движение (velocity: px/с, вверх < 0 для высоты)
        val projected = h.value - velocity * 0.18f
        val closeAt = lowPx * 0.55f
        val target = when {
            swipeClose && projected < closeAt -> 0f
            projected < (lowPx + highPx) / 2f -> lowPx
            else -> highPx
        }
        scope.launch {
            if (target == 0f) {
                h.animateTo(0f, androidx.compose.animation.core.spring(1f, 500f), -velocity)
                onClose()
            } else h.animateTo(target, androidx.compose.animation.core.spring(0.9f, 450f), -velocity)
        }
    }
    val drag = androidx.compose.foundation.gestures.rememberDraggableState { dy ->
        // dy > 0 - палец вниз: панель ниже; с сопротивлением выше максимума
        val next = h.value - dy
        val over = if (next > highPx) 0.35f else 1f
        scope.launch { h.snapTo((h.value - dy * over).coerceIn(0f, highPx * 1.08f)) }
    }
    val scheme = MaterialTheme.colorScheme
    val ios = github.qwenz.vexel.ui.common.UiStyle.ios
    // Material 3: ручка и заголовок - часть листа, у которого поверхность surfaceContainerLow
    Column(if (github.qwenz.vexel.ui.common.UiStyle.modern) Modifier.fillMaxWidth().background(scheme.surfaceContainerLow) else Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().draggable(
                state = drag, orientation = androidx.compose.foundation.gestures.Orientation.Vertical,
                onDragStopped = { v -> settle(v) },
            ),
        ) {
            // Material 3: зона ручки - не меньше 48dp по высоте, чтобы её было легко нажать пальцем
            val handleTouch = if (github.qwenz.vexel.ui.common.UiStyle.modern) 48.dp else 22.dp
            Box(Modifier.fillMaxWidth().height(handleTouch).clickable(role = androidx.compose.ui.semantics.Role.Button) { scope.launch { h.animateTo(if (expanded) lowPx else highPx, androidx.compose.animation.core.spring(0.9f, 450f)) } }, contentAlignment = Alignment.Center) {
                Box(Modifier.width(if (ios) 36.dp else 32.dp).height(if (ios) 5.dp else 4.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = if (ios) 0.28f else 0.4f)))
            }
            if (ios) Row(
                // iOS: компактная шапка, название 17 pt и маленький крестик в круге
                Modifier.fillMaxWidth().height(44.dp).padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) github.qwenz.vexel.ui.common.QIconButton(Ico.Close, onClose, label = github.qwenz.vexel.i18n.tr("close"), size = 36.dp)
                else Box(
                    Modifier.size(32.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.10f)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { QIcon(Ico.Close, tint = scheme.onSurface, size = 18.dp) }
            } else Row(
                // Material 3 и Vexel: заголовок крупнее, закрытие - обычная иконка-кнопка
                Modifier.fillMaxWidth().height(if (github.qwenz.vexel.ui.common.UiStyle.modern) 56.dp else 52.dp).padding(start = 24.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                github.qwenz.vexel.ui.common.QIconButton(Ico.Close, onClose, label = github.qwenz.vexel.i18n.tr("close"), plain = true)
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(max = maxH).iosEdgeFade(top = 0.dp, bottom = 0.dp, ramp = 14.dp)) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) { github.qwenz.vexel.ui.common.PanelScale { content() } }
        }
    }
}
