package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.adaptiveShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.anim.AnimTemplates
import github.qwenz.vexel.anim.Track
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.render.drawNodes
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Text
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
private fun RoundIcon(ico: Ico, active: Boolean = false, onClick: () -> Unit) {
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) { github.qwenz.vexel.ui.common.QIconButton(ico, onClick, selected = active, size = 40.dp); return }
    val s = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(if (active) s.primary.copy(alpha = 0.18f) else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { QIcon(ico, tint = if (active) s.primary else s.onSurfaceVariant, size = 20.dp) }
}

/**
 * Верхняя плашка: правка ключей, видео, каталог, плей, меню "Ещё" и круглая кнопка "+".
 * [mode]: 0 - фазы, 1 - ключи вручную, 2 - морфинг, 3 - переход экрана, 4 - остальное.
 */
@Composable
internal fun MotionToolbar(state: EditorState, mode: Int, onMode: (Int) -> Unit, onVideo: () -> Unit, onCatalog: () -> Unit, onAdd: () -> Unit) {
    val s = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val controls: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            RoundIcon(Ico.Edit, active = mode == 1) { onMode(if (mode == 1) 0 else 1) }
            RoundIcon(Ico.Export) { onVideo() }
            RoundIcon(Ico.Apps) { onCatalog() }
            RoundIcon(if (state.motionPlaying) Ico.Stop else Ico.Play, active = state.motionPlaying) {
                if (!state.motionPlaying && !state.motion.loop && state.motionTime >= state.motion.durationMs) state.motionSeek(0f)
                state.motionPlaying = !state.motionPlaying
            }
                github.qwenz.vexel.ui.common.VexelMenu(menu, { menu = it }, anchor = { toggle -> RoundIcon(Ico.More, active = mode >= 2, onClick = toggle) }) {
                    for ((m, label) in listOf(
                        0 to trOr("motion_tab_blocks", "Анимации"), 2 to trOr("motion_tab_morph", "Морфинг"),
                        3 to trOr("motion_tab_fx", "Переход экрана"), 4 to trOr("motion_tab_more", "Ещё"),
                    )) item(label, onClick = { menu = false; onMode(m) }, checked = mode == m)
                }
        }
        if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) Box(Modifier.weight(1f)) {
            io.github.neoruaa.glasmio.glass.GlasmioToolbarActionGroup(content = controls)
        } else Row(
            Modifier.weight(1f).clip(adaptiveShape(26.dp)).background(s.surfaceContainerHighest).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            content = controls,
        )
        if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) github.qwenz.vexel.ui.common.QIconButton(Ico.Add, onAdd, selected = true, size = 44.dp)
        else Box(
            Modifier.size(44.dp).clip(adaptiveShape(13.dp)).background(s.primaryContainer).clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) { QIcon(Ico.Add, tint = s.onPrimaryContainer, size = 22.dp) }
    }
}

/** Ручка по краю выбранного блока: тянем влево-вправо, [onDrag] получает накопленный сдвиг в пикселях и признак "жест закончен". */
@Composable
private fun Handle(color: Color, onDrag: (Float, Boolean) -> Unit) {
    val cur by rememberUpdatedState(onDrag)
    Box(
        Modifier.width(14.dp).height(34.dp).pointerInput(Unit) {
            var acc = 0f
            detectDragGestures(
                onDragStart = { acc = 0f },
                onDragEnd = { cur(acc, true) }, onDragCancel = { cur(acc, true) },
            ) { ch, d -> ch.consume(); acc += d.x; cur(acc, false) }
        },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.width(4.dp).height(26.dp).clip(adaptiveShape(2.dp)).background(color)) }
}

private class Placed(val b: MBlock, val lane: Int, val xDp: Float, val wDp: Float)

private val CHIP_H = 30.dp
private val LANE_GAP = 8.dp

/**
 * Таймлайн слоя: слева превью слоя, справа блоки-шаблоны по времени, в несколько рядов (накладываются друг на друга).
 * Блок двигается пальцем, у выбранного ручки по краям меняют начало и конец. Шаблоны из каталога встают в место курсора.
 */
@Composable
internal fun TimelinePanel(state: EditorState, selKey: String?, onSelect: (String?) -> Unit, openCatalog: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val target = state.motionTarget
    if (target == null) { Text(trOr("motion_pick", "Выберите слой"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant); return }
    val node = state.motionDoc().nodeOf(target)
    val blocks = blocksFor(state, target)
    val dur = state.motion.durationMs.coerceAtLeast(1)
    var base by remember { mutableStateOf<List<Track>?>(null) }
    var start0 by remember { mutableStateOf(0) }
    var len0 by remember { mutableStateOf(0) }
    val density = LocalDensity.current

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(52.dp).clip(adaptiveShape(18.dp)).background(s.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            if (node != null) Canvas(Modifier.size(34.dp)) {
                val k = min(size.width / max(node.w, 1f), size.height / max(node.h, 1f))
                translate((size.width - node.w * k) / 2f, (size.height - node.h * k) / 2f) {
                    scale(k, k, pivot = Offset.Zero) { drawNodes(listOf(node.copy(x = 0f, y = 0f, rotation = 0f, rotX = 0f, rotY = 0f))) }
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f).clip(adaptiveShape(20.dp)).background(s.surfaceContainerHighest)) {
            val inner = maxWidth - 36.dp // по бокам оставляем место для ручек
            val wPx = with(density) { inner.toPx() }
            // раскладка по рядам: блок идёт в первый ряд, где он не задевает предыдущий
            val minW = 56f
            val laneEnd = ArrayList<Float>()
            val placed = ArrayList<Placed>()
            for (b in blocks) {
                val x = inner.value * b.start / dur
                val w = max(inner.value * b.length / dur, minW)
                var lane = laneEnd.indexOfFirst { it + 6f <= x }
                if (lane < 0) { laneEnd.add(0f); lane = laneEnd.lastIndex }
                laneEnd[lane] = x + w
                placed.add(Placed(b, lane, x, w))
            }
            val lanes = max(laneEnd.size, 1)
            val height = (CHIP_H + LANE_GAP) * lanes + LANE_GAP + 4.dp
            Box(
                Modifier.fillMaxWidth().height(height).padding(horizontal = 18.dp)
                    .pointerInput(dur) { detectTapGestures { o -> onSelect(null); state.motionPlaying = false; state.motionSeek((o.x / size.width * dur).coerceIn(0f, dur.toFloat())) } },
            ) {
                for (pl in placed) {
                    val b = pl.b
                    val sel = b.key == selKey
                    val tone = if (sel) s.primary else if (AnimTemplates.categoryOf(b.key.substringBefore('#')).let { it == "enter" || it == "exit" }) s.primaryContainer else s.tertiaryContainer
                    val on = if (sel) s.onPrimary else if (tone == s.primaryContainer) s.onPrimaryContainer else s.onTertiaryContainer
                    val y = (CHIP_H + LANE_GAP) * pl.lane + LANE_GAP
                    val curB by rememberUpdatedState(b)
                    Box(
                        Modifier.offset(x = pl.xDp.dp, y = y).width(pl.wDp.dp).height(CHIP_H).clip(adaptiveShape(10.dp)).background(tone)
                            .clickable { onSelect(b.key) }
                            .pointerInput(b.key, dur) {
                                var acc = 0f
                                detectDragGestures(
                                    onDragStart = { onSelect(curB.key); base = state.motion.tracks; acc = 0f },
                                    onDragEnd = { base = null }, onDragCancel = { base = null },
                                ) { ch, d ->
                                    ch.consume(); acc += d.x
                                    val b0 = base ?: return@detectDragGestures
                                    moveBlock(state, curB.key, b0, ((acc / wPx * dur) / 50f).roundToInt() * 50, "tl:${curB.key}")
                                }
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) { Text(b.label, Modifier.padding(horizontal = 10.dp), color = on, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    if (sel) {
                        Box(Modifier.offset(x = (pl.xDp - 14f).dp, y = y - 2.dp)) {
                            Handle(s.onSurfaceVariant) { acc, end ->
                                if (end) base = null
                                else {
                                    if (base == null) { base = state.motion.tracks; start0 = curB.start; len0 = curB.length }
                                    trimBlockStart(state, curB.key, base ?: state.motion.tracks, start0, len0, ((acc / wPx * dur) / 50f).roundToInt() * 50, "tls:${curB.key}")
                                }
                            }
                        }
                        Box(Modifier.offset(x = (pl.xDp + pl.wDp).dp, y = y - 2.dp)) {
                            Handle(s.onSurfaceVariant) { acc, end ->
                                if (end) base = null
                                else {
                                    if (base == null) { base = state.motion.tracks; start0 = curB.start; len0 = curB.length }
                                    resizeBlock(state, curB.key, base ?: state.motion.tracks, start0, len0, len0 + ((acc / wPx * dur) / 50f).roundToInt() * 50, "tle:${curB.key}")
                                }
                            }
                        }
                    }
                }
                // курсор времени
                Box(
                    Modifier.offset(x = inner * (state.motionTime / dur).coerceIn(0f, 1f)).width(2.dp).height(height).background(s.error.copy(alpha = 0.75f)),
                )
                if (blocks.isEmpty()) Text(
                    trOr("tl_empty", "Нажмите +, чтобы добавить анимацию"),
                    Modifier.padding(top = 14.dp), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
                )
            }
        }
    }

    val b = blocks.firstOrNull { it.key == selKey }
    if (b != null) BlockControls(state, b, openCatalog = openCatalog, onDeleted = { onSelect(null) })
}
