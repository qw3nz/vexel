package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.anim.Curve
import github.qwenz.vexel.anim.CurvePresets
import github.qwenz.vexel.anim.Evaluator
import github.qwenz.vexel.anim.Key
import github.qwenz.vexel.anim.MotionSlot
import github.qwenz.vexel.anim.Prop
import github.qwenz.vexel.anim.Track
import github.qwenz.vexel.anim.defaultCurveFor
import github.qwenz.vexel.anim.restColor
import github.qwenz.vexel.anim.restNumber
import github.qwenz.vexel.anim.restShape
import github.qwenz.vexel.anim.valueAt
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.shapes.ShapeLibrary
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.ColorPickerDialog
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Slider
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import github.qwenz.vexel.ui.common.VexelSwitch
import github.qwenz.vexel.ui.common.adaptiveShape
import kotlin.math.hypot
import kotlin.math.roundToInt

internal fun propLabel(p: Prop): String = trOr(
    "prop_" + p.id,
    when (p) { Prop.ROT_X -> "Наклон X"; Prop.ROT_Y -> "Наклон Y"; Prop.FILL -> "Цвет"; Prop.SHAPE -> "Фигура"; else -> p.id },
)

/** Один слот: время, запись и то, что в нём уже есть. */
@Composable
internal fun SlotEditor(state: EditorState, slot: MotionSlot, openCatalog: (String) -> Unit) {
    var rename by remember(slot.id) { mutableStateOf(false) }
    var exact by remember(slot.id) { mutableStateOf(false) }
    if (rename) RenameDialog(state, slot) { rename = false }
    if (exact) TimingDialog(state, slot) { exact = false }

    Row(verticalAlignment = Alignment.CenterVertically) {
        BarIcon(Ico.Back, trOr("back", "Назад"), { state.openSlot(null) })
        Column(Modifier.weight(1f).clickable { rename = true }.padding(horizontal = 6.dp)) {
            Text(slotLabel(state, slot), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                state.motionDoc().targetName(slot.target), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        BarIcon(Ico.Copy, trOr("slot_copy", "Копировать анимацию слоя"), { state.copyTargetSlots() })
        BarIcon(Ico.Duplicate, trOr("blk_copy", "Копия"), { state.duplicateSlot(slot.id) })
        BarIcon(Ico.Delete, trOr("blk_delete", "Удалить"), { state.deleteSlot(slot.id) })
    }

    if (state.motionRec != 0) { RecordPanel(state, slot); return }

    val isShape = state.motionDoc().nodeOf(slot.target)?.kind == NodeKind.SHAPE
    if (slot.isEmpty) {
        // плитками по две: все способы заполнить слот видны сразу, без прокрутки
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice(Ico.Key, trOr("rec_pose", "Записать по кадрам"), Modifier.weight(1f)) { startRecord(state, slot, 1) }
            Choice(Ico.NearMe, trOr("rec_live", "Вести пальцем"), Modifier.weight(1f)) { startRecord(state, slot, 2) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice(Ico.Apps, trOr("rec_tpl", "Взять шаблон"), Modifier.weight(1f)) { openCatalog("all") }
            if (isShape) Choice(Ico.Shapes, trOr("blk_morph", "Морфинг"), Modifier.weight(1f)) { openCatalog("morph") }
        }
        SlotTiming(state, slot) { exact = true }
        return
    }

    SlotTiming(state, slot) { exact = true }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { startRecord(state, slot, 1) }) { Text(trOr("rec_more", "Записать ещё")) }
        FilterChip(selected = false, onClick = { startRecord(state, slot, 2) }, label = { Text(trOr("rec_live", "Вести пальцем")) })
        FilterChip(selected = false, onClick = { openCatalog("all") }, label = { Text(trOr("slot_tpl", "Шаблон")) })
        if (isShape) FilterChip(selected = false, onClick = { openCatalog("morph") }, label = { Text(trOr("blk_morph", "Морфинг")) })
        FilterChip(selected = false, onClick = { state.motionKey = null; state.updateSlot(slot.id) { it.copy(kind = "", tracks = emptyList()) } }, label = { Text(trOr("slot_clear", "Очистить")) })
    }
    Tracks(state, slot)
    Curves(state, slot)
}

@Composable
private fun SlotTiming(state: EditorState, slot: MotionSlot, onExact: () -> Unit) {
    SlotRange(state, slot)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Stepper(trOr("blk_start", "Старт"), slot.start, Modifier.weight(1f), onExact) { d ->
            state.updateSlot(slot.id, "st:${slot.id}") { it.copy(start = (it.start + d).coerceIn(0, MotionSlot.MAX_TIME - it.len)) }
        }
        Stepper(trOr("blk_len", "Длина"), slot.len, Modifier.weight(1f), onExact) { d ->
            state.updateSlot(slot.id, "ln:${slot.id}") { it.resized(it.len + d) }
        }
    }
    if (!slot.isEmpty) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(trOr("slot_speed", "Скорость"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (k in listOf(0.5f, 2f)) FilterChip(selected = false, onClick = {
            state.updateSlot(slot.id, "sp:${slot.id}") { it.resized((it.len * k).roundToInt()) }
        }, label = { Text(if (k < 1f) "×0.5" else "×2") })
        FilterChip(selected = false, onClick = {
            state.updateSlot(slot.id) { s ->
                s.copy(tracks = s.tracks.map { t -> t.copy(keys = t.keys.map { it.copy(t = (s.len - it.t).coerceAtLeast(0)) }.sortedBy { it.t }) })
            }
        }, label = { Text(trOr("slot_reverse", "Развернуть")) })
    }
}

private fun startRecord(state: EditorState, slot: MotionSlot, mode: Int) {
    state.motionPlaying = false
    state.motionKey = null
    state.motionSeek(slot.start.toFloat())
    state.motionRec = mode
}

@Composable
private fun Choice(ico: Ico, title: String, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.height(56.dp).clip(adaptiveShape(14.dp)).background(c.surfaceContainerHighest).clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
            QIcon(ico, tint = c.onPrimaryContainer, size = 18.dp)
        }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Stepper(label: String, ms: Int, modifier: Modifier, onExact: () -> Unit, onStep: (Int) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BarIcon(Ico.Minus, "$label -", { onStep(-100) })
        Column(Modifier.weight(1f).clickable(onClick = onExact), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(secText(ms), style = MaterialTheme.typography.titleSmall)
        }
        BarIcon(Ico.Add, "$label +", { onStep(100) })
    }
}

/** Место слота на общей шкале: середину тянуть - сдвиг, правый край - длина. */
@Composable
private fun SlotRange(state: EditorState, slot: MotionSlot) {
    val c = MaterialTheme.colorScheme
    val dur = state.motion.durationMs.coerceAtLeast(1)
    val cur by rememberUpdatedState(slot)
    BoxWithConstraints(Modifier.fillMaxWidth().height(34.dp).clip(adaptiveShape(10.dp)).background(c.surfaceContainerHighest)) {
        val wPx = with(LocalDensity.current) { maxWidth.toPx() }
        val width = (maxWidth * (slot.len.toFloat() / dur)).coerceAtLeast(44.dp)
        Box(
            Modifier.offset(x = (maxWidth * (slot.start.toFloat() / dur)).coerceAtMost((maxWidth - width).coerceAtLeast(0.dp)))
                .width(width).height(34.dp).clip(adaptiveShape(10.dp)).background(c.primary)
                .semantics { contentDescription = "slot-range" }
                .pointerInput(slot.id, dur) {
                    var acc = 0f; var from = 0; var run = 0
                    detectDragGestures(onDragStart = { acc = 0f; from = cur.start; run++ }) { ch, drag ->
                        ch.consume(); acc += drag.x
                        val t = (from + ((acc / wPx * dur) / 50f).roundToInt() * 50).coerceIn(0, MotionSlot.MAX_TIME - cur.len)
                        state.updateSlot(cur.id, "mv:${cur.id}:$run") { it.copy(start = t) }
                        state.motionSeek(t.toFloat())
                    }
                },
        ) {
            Box(
                Modifier.align(Alignment.CenterEnd).width(24.dp).height(34.dp).background(c.onPrimary.copy(alpha = 0.22f))
                    .semantics { contentDescription = "slot-length" }
                    .pointerInput(slot.id, dur) {
                        var acc = 0f; var from: MotionSlot = cur; var run = 0
                        detectDragGestures(onDragStart = { acc = 0f; from = cur; run++ }) { ch, drag ->
                            ch.consume(); acc += drag.x
                            val len = from.len + ((acc / wPx * dur) / 50f).roundToInt() * 50
                            state.updateSlot(from.id, "rs:${from.id}:$run") { from.resized(len) }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.width(3.dp).height(16.dp).background(c.onPrimary)) }
        }
    }
}

/**
 * Что записано в слоте: строка на свойство с ромбиками ключей.
 * Тап по ромбику выбирает ключ, перетаскивание ромбика сдвигает его во времени,
 * перетаскивание мимо ромбиков перематывает слот. Кнопка «+» ставит ключ в момент курсора.
 */
@Composable
private fun Tracks(state: EditorState, slot: MotionSlot) {
    val c = MaterialTheme.colorScheme
    for (tr in slot.tracks.filter { it.keys.isNotEmpty() }.sortedBy { it.prop.ordinal }) {
        val cur by rememberUpdatedState(tr)
        val slotCur by rememberUpdatedState(slot)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(propLabel(tr.prop), Modifier.width(86.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BoxWithConstraints(Modifier.weight(1f).height(32.dp)) {
                val wPx = with(LocalDensity.current) { maxWidth.toPx() }
                Canvas(
                    Modifier.fillMaxSize()
                        .pointerInput(tr.id, slot.len) {
                            detectTapGestures { o ->
                                val pad = 7.dp.toPx()
                                val w = (wPx - 2 * pad).coerceAtLeast(1f)
                                val len = slotCur.len.coerceAtLeast(1)
                                val i = cur.keys.indices.minByOrNull { kotlin.math.abs(pad + w * cur.keys[it].t / len - o.x) } ?: return@detectTapGestures
                                state.motionKey = MotionKeyRef(cur.id, i)
                                state.motionPlaying = false
                                state.motionSeek((slotCur.start + cur.keys[i].t).toFloat())
                            }
                        }
                        .pointerInput(tr.id, slot.len) {
                            var idx = -1; var acc = 0f; var startT = 0; var run = 0
                            val pad = 7.dp.toPx()
                            val w = (wPx - 2 * pad).coerceAtLeast(1f)
                            detectDragGestures(
                                onDragStart = { o ->
                                    val len = slotCur.len.coerceAtLeast(1)
                                    val near = cur.keys.indices.minByOrNull { kotlin.math.abs(pad + w * cur.keys[it].t / len - o.x) }
                                    val dist = near?.let { kotlin.math.abs(pad + w * cur.keys[it].t / len - o.x) } ?: Float.MAX_VALUE
                                    if (near != null && dist <= 22.dp.toPx()) {
                                        idx = near; acc = 0f; startT = cur.keys[near].t; run++
                                        state.motionKey = MotionKeyRef(cur.id, near); state.motionPlaying = false
                                    } else idx = -1
                                },
                            ) { ch, drag ->
                                ch.consume(); acc += drag.x
                                val len = slotCur.len.coerceAtLeast(1)
                                if (idx < 0) {
                                    // перемотка: палец ведёт курсор по времени слота
                                    state.motionPlaying = false
                                    state.motionSeek(slotCur.start + ((ch.position.x - pad) / w * len).coerceIn(0f, len.toFloat()))
                                    return@detectDragGestures
                                }
                                val keys = cur.keys
                                if (idx !in keys.indices) return@detectDragGestures
                                val lo = if (idx > 0) keys[idx - 1].t + 1 else 0
                                val hi = if (idx < keys.size - 1) keys[idx + 1].t - 1 else slotCur.len
                                val nt = (startT + acc / w * len).roundToInt().coerceIn(lo, hi.coerceAtLeast(lo))
                                state.updateSlot(slotCur.id, "kmv:${cur.id}:$run") { s ->
                                    s.copy(tracks = s.tracks.map { t ->
                                        if (t.id != cur.id) t else t.copy(keys = t.keys.mapIndexed { i, k -> if (i == idx) k.copy(t = nt) else k })
                                    })
                                }
                                state.motionSeek((slotCur.start + nt).toFloat())
                            }
                        },
                ) {
                    val pad = 7.dp.toPx()
                    val w = size.width - 2 * pad
                    val len = slotCur.len.coerceAtLeast(1)
                    fun x(t: Int) = pad + w * t / len
                    drawLine(c.outlineVariant, Offset(pad, size.height / 2), Offset(pad + w, size.height / 2), 2.dp.toPx())
                    cur.keys.forEachIndexed { i, k ->
                        val on = state.motionKey?.let { it.trackId == cur.id && it.index == i } == true
                        val r = (if (on) 7 else 5).dp.toPx()
                        val p = Path().apply {
                            moveTo(x(k.t), size.height / 2 - r); lineTo(x(k.t) + r, size.height / 2)
                            lineTo(x(k.t), size.height / 2 + r); lineTo(x(k.t) - r, size.height / 2); close()
                        }
                        drawPath(p, if (on) c.tertiary else c.primary)
                    }
                    val now = state.motionTime - slotCur.start
                    if (now >= 0f && now <= len) drawLine(c.error, Offset(pad + w * now / len, 0f), Offset(pad + w * now / len, size.height), 1.dp.toPx())
                }
            }
            if (state.keyClipboard != null) BarIcon(Ico.Paste, trOr("key_paste", "Вставить ключ в курсор") + " " + propLabel(tr.prop), { state.pasteKey(slot, tr.id) }, tint = c.tertiary)
            BarIcon(Ico.Add, trOr("key_add", "Ключ здесь") + " " + propLabel(tr.prop), { addKeyAtCursor(state, slot, tr) }, tint = c.primary)
            BarIcon(Ico.Close, trOr("blk_delete", "Удалить") + " " + propLabel(tr.prop), {
                state.motionKey = null
                state.updateSlot(slot.id) { s -> s.copy(tracks = s.tracks.filter { it.id != tr.id }) }
            }, tint = c.onSurfaceVariant)
        }
    }
}

/** Ставит ключ в момент курсора на текущее (промежуточное) значение свойства; если ключ там уже есть - выбирает его. */
private fun addKeyAtCursor(state: EditorState, slot: MotionSlot, tr: Track) {
    val t = (state.motionTime - slot.start).roundToInt().coerceIn(0, slot.len)
    val existing = tr.keys.indexOfFirst { kotlin.math.abs(it.t - t) <= 15 }
    if (existing >= 0) {
        state.motionKey = MotionKeyRef(tr.id, existing)
        state.motionSeek((slot.start + tr.keys[existing].t).toFloat())
        return
    }
    val doc = state.motionDoc()
    val at = t.toFloat()
    val key = when (tr.prop) {
        Prop.FILL -> Key(t, argb = Evaluator.colorAt(tr, at, doc.restColor(slot.target)), curve = defaultCurveFor(tr.prop))
        Prop.SHAPE -> Key(
            t,
            shape = Evaluator.shapeAt(tr, at, doc.restShape(slot.target)).let { if (it.progress >= 0.5f) it.to else it.from },
            curve = defaultCurveFor(tr.prop),
        )
        else -> Key(t, v = Evaluator.numberAt(tr, at, doc.restNumber(slot.target, tr.prop)), curve = defaultCurveFor(tr.prop))
    }
    state.updateSlot(slot.id) { s ->
        s.copy(tracks = s.tracks.map { x -> if (x.id != tr.id) x else x.copy(keys = (x.keys.filter { kotlin.math.abs(it.t - t) > 15 } + key).sortedBy { it.t }) })
    }
    val ni = state.motionSlot()?.tracks?.firstOrNull { it.id == tr.id }?.keys?.indexOfFirst { kotlin.math.abs(it.t - t) <= 1 } ?: -1
    if (ni >= 0) state.motionKey = MotionKeyRef(tr.id, ni)
}

/** Выбранный ключ: время, значение и удаление - без повторной записи. */
@Composable
private fun KeyPanel(state: EditorState, slot: MotionSlot, track: Track, ref: MotionKeyRef) {
    val key = track.keys.getOrNull(ref.index) ?: return
    val c = MaterialTheme.colorScheme
    fun moveKey(delta: Int) {
        val keys = track.keys
        val lo = if (ref.index > 0) keys[ref.index - 1].t + 1 else 0
        val hi = if (ref.index < keys.size - 1) keys[ref.index + 1].t - 1 else slot.len
        val nt = (key.t + delta).coerceIn(lo, hi.coerceAtLeast(lo))
        if (nt == key.t) return
        state.updateSlot(slot.id) { s ->
            s.copy(tracks = s.tracks.map { t ->
                if (t.id != track.id) t else t.copy(keys = t.keys.mapIndexed { i, k -> if (i == ref.index) k.copy(t = nt) else k })
            })
        }
        state.motionSeek((slot.start + nt).toFloat())
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "${propLabel(track.prop)} · ${secText(key.t)} ${tr("sec_short")}", Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        BarIcon(Ico.Minus, trOr("key_earlier", "Раньше"), { moveKey(-50) }, enabled = key.t > 0)
        BarIcon(Ico.Add, trOr("key_later", "Позже"), { moveKey(50) }, enabled = key.t < slot.len)
        BarIcon(Ico.Copy, trOr("key_copy", "Копировать ключ"), { state.copyKey(slot, ref) })
        BarIcon(Ico.Paste, trOr("key_paste_here", "Вставить ключ сюда"), { state.pasteKey(slot, track.id, key.t) }, enabled = state.keyClipboard != null)
        BarIcon(Ico.Close, trOr("key_delete", "Удалить ключ"), {
            state.motionKey = null
            state.updateSlot(slot.id) { s ->
                s.copy(tracks = s.tracks.map { t -> if (t.id != track.id) t else t.copy(keys = t.keys.filterIndexed { i, _ -> i != ref.index }) }.filter { it.keys.isNotEmpty() })
            }
        }, tint = c.onSurfaceVariant)
    }
    when (track.prop) {
        Prop.FILL -> {
            var picker by remember(key.t) { mutableStateOf(false) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (argb in SWATCHES) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(if (key.argb == argb.toInt()) c.primary else c.outlineVariant).padding(2.dp).clip(CircleShape).background(Color(argb))
                            .clickable {
                                state.updateSlot(slot.id) { s ->
                                    s.copy(tracks = s.tracks.map { t -> if (t.id != track.id) t else t.copy(keys = t.keys.mapIndexed { i, k -> if (i == ref.index) k.copy(argb = argb.toInt()) else k }) })
                                }
                            },
                    )
                }
                FilterChip(selected = false, onClick = { picker = true }, label = { Text(tr("accent_pick")) })
            }
            if (picker) ColorPickerDialog(key.argb, onDismiss = { picker = false }, onConfirm = { argb ->
                state.updateSlot(slot.id) { s ->
                    s.copy(tracks = s.tracks.map { t -> if (t.id != track.id) t else t.copy(keys = t.keys.mapIndexed { i, k -> if (i == ref.index) k.copy(argb = argb) else k }) })
                }
                picker = false
            })
        }
        Prop.SHAPE -> {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (def in ShapeLibrary.all) {
                    FilterChip(selected = key.shape == def.id, onClick = {
                        state.updateSlot(slot.id) { s ->
                            s.copy(tracks = s.tracks.map { t -> if (t.id != track.id) t else t.copy(keys = t.keys.mapIndexed { i, k -> if (i == ref.index) k.copy(shape = def.id) else k }) })
                        }
                    }, label = { Text(def.name) })
                }
            }
        }
        else -> {
            Row {
                Text(trOr("key_value", "Значение"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                Text(String.format(java.util.Locale.US, "%.2f", key.v), style = MaterialTheme.typography.labelMedium)
            }
            Slider(key.v, { nv ->
                state.updateSlot(slot.id, "kv:${slot.id}:${track.id}:${ref.index}") { s ->
                    s.copy(tracks = s.tracks.map { t -> if (t.id != track.id) t else t.copy(keys = t.keys.mapIndexed { i, k -> if (i == ref.index) k.copy(v = nv) else k }) })
                }
            }, Modifier.fillMaxWidth(), valueRange = propRange(track.prop, state))
        }
    }
}

/** Кривая скорости: для выбранного ключа или для всего слота сразу. */
@Composable
private fun Curves(state: EditorState, slot: MotionSlot) {
    var open by remember(slot.id) { mutableStateOf(false) }
    val ref = state.motionKey
    val track = ref?.let { r -> slot.tracks.firstOrNull { it.id == r.trackId } }
    val key = track?.keys?.getOrNull(ref?.index ?: -1)
    if (key != null && track != null && ref != null) {
        KeyPanel(state, slot, track, ref)
    } else {
        FilterChip(selected = open, onClick = { open = !open }, label = { Text(trOr("slot_curve", "Скорость движения")) })
        if (!open) return
    }
    val shown = key?.curve ?: slot.tracks.firstOrNull { it.keys.isNotEmpty() }?.keys?.first()?.curve ?: return
    fun setCurve(curve: Curve, tag: String?) {
        state.updateSlot(slot.id, tag) { s ->
            s.copy(tracks = s.tracks.map { t ->
                t.copy(keys = t.keys.mapIndexed { i, k ->
                    if (key == null || (t.id == track?.id && i == ref?.index)) k.copy(curve = curve) else k
                })
            })
        }
    }
    CurveEditor(shown, ::setCurve)
    Text(
        if (key == null) trOr("curve_for_slot", "Кривая применится ко всем ключам слота")
        else trOr("curve_for_key", "Кривая от этого ключа до следующего"),
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (shown !is Curve.Bezier) {
        FilterChip(selected = false, onClick = { setCurve(Curve.Bezier(0.25f, 0.1f, 0.25f, 1f), null) }, label = { Text(trOr("curve_custom", "Своя кривая")) })
    }
    for (g in CurvePresets.groups) {
        Text(trOr("cg_" + g.id, g.name), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (p in g.presets) {
                FilterChip(selected = shown == p.curve, onClick = {
                    setCurve(p.curve, null)
                    state.motionPlaying = false; state.motionSeek(slot.start.toFloat()); state.motionPlaying = true
                }, label = { Text(trOr("curve_" + p.id, p.name)) })
            }
        }
    }
}

/** Редактор кривой скорости: у Безье ручки тянутся пальцем, у пружины и остальных - ползунки параметров. */
@Composable
private fun CurveEditor(curve: Curve, set: (Curve, String?) -> Unit) {
    when (curve) {
        is Curve.Bezier -> BezierEditor(curve, set)
        is Curve.Spring -> {
            ParamSlider(trOr("curve_stiffness", "Жёсткость"), curve.stiffness, 50f..3000f) { v -> set(curve.copy(stiffness = v), "curve-spring") }
            ParamSlider(trOr("curve_damping", "Затухание"), curve.damping, 0.1f..1.5f) { v -> set(curve.copy(damping = v), "curve-spring") }
            CurvePreview(curve)
        }
        is Curve.Bounce -> {
            ParamSlider(trOr("curve_bounces", "Отскоки"), curve.bounces.toFloat(), 1f..8f) { v -> set(curve.copy(bounces = v.roundToInt().coerceIn(1, 8)), "curve-bounce") }
            ParamSlider(trOr("curve_restitution", "Упругость"), curve.restitution, 0.1f..0.9f) { v -> set(curve.copy(restitution = v), "curve-bounce") }
            CurvePreview(curve)
        }
        is Curve.Elastic -> {
            ParamSlider(trOr("curve_cycles", "Колебания"), curve.cycles, 0.5f..10f) { v -> set(curve.copy(cycles = v), "curve-elastic") }
            ParamSlider(trOr("curve_decay", "Затухание"), curve.decay, 2f..20f) { v -> set(curve.copy(decay = v), "curve-elastic") }
            CurvePreview(curve)
        }
        is Curve.Steps -> {
            ParamSlider(trOr("curve_steps_n", "Ступени"), curve.count.toFloat(), 1f..16f) { v -> set(curve.copy(count = v.roundToInt().coerceIn(1, 16)), "curve-steps") }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VexelSwitch(curve.jumpEnd, { on -> set(curve.copy(jumpEnd = on), null) })
                Text(trOr("curve_jump_end", "Скачок в конце"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
            CurvePreview(curve)
        }
        else -> CurvePreview(curve)
    }
}

@Composable
private fun ParamSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(String.format(java.util.Locale.US, "%.2f", value), style = MaterialTheme.typography.labelMedium)
        }
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, Modifier.fillMaxWidth(), valueRange = range)
    }
}

/** Безье с двумя ручками: точки (x1,y1) и (x2,y2) тянутся пальцем прямо на графике. */
@Composable
private fun BezierEditor(curve: Curve.Bezier, set: (Curve, String?) -> Unit) {
    val c = MaterialTheme.colorScheme
    val cur by rememberUpdatedState(curve)
    var run by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val yLo = -0.5f
    val yHi = 1.5f
    Canvas(
        Modifier.fillMaxWidth().height(150.dp).background(c.surfaceContainerHighest, github.qwenz.vexel.ui.theme.DsShape.tile)
            .pointerInput(Unit) {
                var handle = 0
                detectDragGestures(
                    onDragStart = { o ->
                        val pad = 18.dp.toPx()
                        val w = (size.width - 2 * pad).coerceAtLeast(1f)
                        val h = (size.height - 2 * pad).coerceAtLeast(1f)
                        fun hx(x: Float) = pad + w * x
                        fun hy(y: Float) = pad + h * (1f - (y - yLo) / (yHi - yLo))
                        val d1 = hypot(o.x - hx(cur.x1), o.y - hy(cur.y1))
                        val d2 = hypot(o.x - hx(cur.x2), o.y - hy(cur.y2))
                        handle = if (d1 <= d2) 1 else 2
                        run++
                    },
                ) { ch, _ ->
                    ch.consume()
                    val pad = 18.dp.toPx()
                    val w = (size.width - 2 * pad).coerceAtLeast(1f)
                    val h = (size.height - 2 * pad).coerceAtLeast(1f)
                    val nx = ((ch.position.x - pad) / w).coerceIn(0f, 1f)
                    val ny = (yLo + (1f - (ch.position.y - pad) / h) * (yHi - yLo)).coerceIn(yLo, yHi)
                    val b = cur
                    val n = if (handle == 1) b.copy(x1 = nx, y1 = ny) else b.copy(x2 = nx, y2 = ny)
                    set(n, "bez:$run")
                }
            },
    ) {
        val pad = 18.dp.toPx()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        fun px(x: Float) = pad + w * x
        fun py(y: Float) = pad + h * (1f - (y - yLo) / (yHi - yLo))
        drawLine(c.outlineVariant, Offset(px(0f), py(0f)), Offset(px(1f), py(0f)), 1.dp.toPx())
        drawLine(c.outlineVariant, Offset(px(0f), py(1f)), Offset(px(1f), py(1f)), 1.dp.toPx())
        drawLine(c.outlineVariant.copy(alpha = 0.5f), Offset(px(0f), py(0f)), Offset(px(1f), py(1f)), 1.dp.toPx())
        val path = Path()
        for (i in 0..60) {
            val tt = i / 60f
            val x = px(tt); val y = py(curve.at(tt).coerceIn(yLo, yHi))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, c.primary, style = Stroke(2.5.dp.toPx()))
        drawLine(c.tertiary, Offset(px(0f), py(0f)), Offset(px(curve.x1), py(curve.y1)), 1.5.dp.toPx())
        drawLine(c.tertiary, Offset(px(1f), py(1f)), Offset(px(curve.x2), py(curve.y2)), 1.5.dp.toPx())
        drawCircle(c.tertiary, 8.dp.toPx(), Offset(px(curve.x1), py(curve.y1)))
        drawCircle(c.tertiary, 8.dp.toPx(), Offset(px(curve.x2), py(curve.y2)))
        drawCircle(c.surfaceContainerHighest, 3.5.dp.toPx(), Offset(px(curve.x1), py(curve.y1)))
        drawCircle(c.surfaceContainerHighest, 3.5.dp.toPx(), Offset(px(curve.x2), py(curve.y2)))
    }
    Text(
        String.format(java.util.Locale.US, "cubic-bezier(%.2f, %.2f, %.2f, %.2f)", curve.x1, curve.y1, curve.x2, curve.y2),
        style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
    )
}

@Composable
private fun CurvePreview(curve: Curve) {
    val c = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(64.dp).background(c.surfaceContainerHighest, github.qwenz.vexel.ui.theme.DsShape.tile)) {
        val pad = 10.dp.toPx()
        val w = size.width - 2 * pad; val h = size.height - 2 * pad
        var lo = 0f; var hi = 1f
        for (i in 0..60) { val v = curve.at(i / 60f); if (v < lo) lo = v; if (v > hi) hi = v }
        val path = Path()
        for (i in 0..60) {
            val tt = i / 60f
            val x = pad + w * tt
            val y = pad + h * (1f - (curve.at(tt) - lo) / (hi - lo))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, c.primary, style = Stroke(2.5.dp.toPx()))
    }
}

private fun propRange(p: Prop, state: EditorState): ClosedFloatingPointRange<Float> {
    val m = maxOf(state.width, state.height)
    return when (p) {
        Prop.X, Prop.Y -> -m..m
        Prop.SCALE, Prop.SCALE_X, Prop.SCALE_Y -> 0f..3f
        Prop.ROTATION -> -360f..360f
        Prop.ROT_X, Prop.ROT_Y -> -180f..180f
        Prop.OPACITY -> 0f..1f
        Prop.CORNER -> 0f..200f
        Prop.BLUR -> 0f..40f
        Prop.THICKEN -> -20f..20f
        Prop.SHADOW -> 0f..80f
        else -> 0f..m
    }
}

private val SWATCHES = listOf(0xFFFFFFFF, 0xFF111111, 0xFFE5484D, 0xFFF76B15, 0xFFFFC53D, 0xFF30A46C, 0xFF12A594, 0xFF0090FF, 0xFF6E56CF, 0xFFD6409F)

/** Идёт запись: подсказка, время и остальные свойства, которые нельзя задать пальцем на холсте. */
@Composable
private fun RecordPanel(state: EditorState, slot: MotionSlot) {
    val c = MaterialTheme.colorScheme
    val live = state.motionRec == 2
    Row(
        Modifier.fillMaxWidth().clip(adaptiveShape(14.dp)).background(c.errorContainer).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFFE5484D)))
        Text(
            if (live) trOr("rec_live_hint", "Коснитесь холста и ведите: путь и скорость запишутся. Отпустите, чтобы закончить.")
            else trOr("rec_pose_hint", "Двигайте слой пальцем по холсту, двумя пальцами - размер и поворот. Потом сдвиньте время и повторите."),
            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = c.onErrorContainer,
        )
    }
    if (live) {
        TextButton({ state.liveEnd(); state.motionRec = 0 }) { Text(trOr("cancel", "Отмена")) }
        return
    }
    val rel = (state.motionTime.roundToInt() - slot.start).coerceAtLeast(0)
    fun seek(t: Int) {
        state.motionPlaying = false
        val abs = slot.start + t.coerceAtLeast(0)
        if (abs > state.motion.durationMs) state.setMotionDuration(abs)
        state.motionSeek(abs.toFloat())
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${trOr("rec_time", "Кадр")}: ${secText(rel)} ${tr("sec_short")}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Button(onClick = { state.motionRec = 0; state.playMotion() }) { Text(trOr("done", "Готово")) }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = false, onClick = { seek(0) }, label = { Text(trOr("rec_begin", "В начало")) })
        for (d in listOf(-1000, -250, -100, 100, 250, 500, 1000)) {
            FilterChip(selected = false, onClick = { seek(rel + d) }, label = { Text((if (d > 0) "+" else "") + secText(d)) })
        }
        FilterChip(selected = false, onClick = { seek(slot.len) }, label = { Text(trOr("rec_end", "В конец")) })
    }
    val doc = state.motionDoc()
    val node = doc.nodeOf(slot.target)
    for (p in doc.propsFor(slot.target).filter { it != Prop.SHAPE && it != Prop.FILL && it != Prop.X && it != Prop.Y }) {
        val v = doc.valueAt(slot.target, p, state.motionTime)
        Column {
            Row {
                Text(propLabel(p), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                Text(String.format(java.util.Locale.US, "%.2f", v), style = MaterialTheme.typography.labelMedium)
            }
            Slider(v, { nv -> state.record(mapOf(p to nv), "v:${slot.id}:${p.id}:$rel") }, Modifier.fillMaxWidth().semantics { contentDescription = "rec-" + p.id }, valueRange = propRange(p, state))
        }
    }
    if (node != null && Prop.FILL in doc.propsFor(slot.target)) {
        var picker by remember { mutableStateOf(false) }
        Text(propLabel(Prop.FILL), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            for (argb in SWATCHES) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(c.outlineVariant).padding(1.dp).clip(CircleShape).background(Color(argb))
                        .clickable { state.recordColor(argb.toInt()) },
                )
            }
            FilterChip(selected = false, onClick = { picker = true }, label = { Text(tr("accent_pick")) })
        }
        if (picker) ColorPickerDialog(node.fill, onDismiss = { picker = false }, onConfirm = { state.recordColor(it); picker = false })
    }
}

@Composable
private fun RenameDialog(state: EditorState, slot: MotionSlot, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(slot.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(trOr("slot_name", "Название слота")) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true) },
        confirmButton = { TextButton({ state.updateSlot(slot.id) { it.copy(name = text.trim()) }; onDismiss() }) { Text(trOr("ok", "Готово")) } },
        dismissButton = { TextButton(onDismiss) { Text(trOr("cancel", "Отмена")) } },
    )
}

@Composable
private fun TimingDialog(state: EditorState, slot: MotionSlot, onDismiss: () -> Unit) {
    var start by remember { mutableStateOf(secText(slot.start)) }
    var len by remember { mutableStateOf(secText(slot.len)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(slotLabel(state, slot)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(start, { start = it }, singleLine = true, label = { Text(trOr("blk_start_s", "Старт, с")) })
                OutlinedTextField(len, { len = it }, singleLine = true, label = { Text(trOr("blk_len_s", "Длина, с")) })
            }
        },
        confirmButton = {
            TextButton({
                fun ms(s: String, def: Int) = s.replace(',', '.').toFloatOrNull()?.let { (it * 1000).roundToInt() } ?: def
                state.updateSlot(slot.id) { it.resized(ms(len, it.len)).copy(start = ms(start, it.start).coerceIn(0, MotionSlot.MAX_TIME - MotionSlot.MIN_LEN)) }
                onDismiss()
            }) { Text(trOr("ok", "Готово")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(trOr("cancel", "Отмена")) } },
    )
}
