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
import github.qwenz.vexel.anim.MotionSlot
import github.qwenz.vexel.anim.Prop
import github.qwenz.vexel.anim.valueAt
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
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
import github.qwenz.vexel.ui.common.adaptiveShape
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

/** Что записано в слоте: строка на свойство с ромбиками ключей; тап по ромбику выбирает его. */
@Composable
private fun Tracks(state: EditorState, slot: MotionSlot) {
    val c = MaterialTheme.colorScheme
    for (tr in slot.tracks.filter { it.keys.isNotEmpty() }.sortedBy { it.prop.ordinal }) {
        val cur by rememberUpdatedState(tr)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(propLabel(tr.prop), Modifier.width(86.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BoxWithConstraints(Modifier.weight(1f).height(30.dp)) {
                val wPx = with(LocalDensity.current) { maxWidth.toPx() }
                Canvas(
                    Modifier.fillMaxSize().pointerInput(tr.id, slot.len) {
                        detectTapGestures { o ->
                            val pad = 7.dp.toPx()
                            val i = cur.keys.indices.minByOrNull { kotlin.math.abs(pad + (wPx - 2 * pad) * cur.keys[it].t / slot.len - o.x) } ?: return@detectTapGestures
                            state.motionKey = MotionKeyRef(cur.id, i)
                            state.motionPlaying = false
                            state.motionSeek((slot.start + cur.keys[i].t).toFloat())
                        }
                    },
                ) {
                    val pad = 7.dp.toPx()
                    val w = size.width - 2 * pad
                    fun x(t: Int) = pad + w * t / slot.len.coerceAtLeast(1)
                    drawLine(c.outlineVariant, Offset(pad, size.height / 2), Offset(pad + w, size.height / 2), 2.dp.toPx())
                    tr.keys.forEachIndexed { i, k ->
                        val on = state.motionKey?.let { it.trackId == tr.id && it.index == i } == true
                        val r = (if (on) 7 else 5).dp.toPx()
                        val p = Path().apply {
                            moveTo(x(k.t), size.height / 2 - r); lineTo(x(k.t) + r, size.height / 2)
                            lineTo(x(k.t), size.height / 2 + r); lineTo(x(k.t) - r, size.height / 2); close()
                        }
                        drawPath(p, if (on) c.tertiary else c.primary)
                    }
                    val now = state.motionTime - slot.start
                    if (now >= 0f && now <= slot.len) drawLine(c.error, Offset(pad + w * now / slot.len, 0f), Offset(pad + w * now / slot.len, size.height), 1.dp.toPx())
                }
            }
            BarIcon(Ico.Close, trOr("blk_delete", "Удалить") + " " + propLabel(tr.prop), {
                state.motionKey = null
                state.updateSlot(slot.id) { s -> s.copy(tracks = s.tracks.filter { it.id != tr.id }) }
            }, tint = c.onSurfaceVariant)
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${propLabel(track.prop)} · ${secText(key.t)} ${tr("sec_short")}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            TextButton({
                state.motionKey = null
                state.updateSlot(slot.id) { s ->
                    s.copy(tracks = s.tracks.map { t -> if (t.id != track.id) t else t.copy(keys = t.keys.filterIndexed { i, _ -> i != ref.index }) }.filter { it.keys.isNotEmpty() })
                }
            }) { Text(trOr("key_delete", "Удалить ключ")) }
        }
    } else {
        FilterChip(selected = open, onClick = { open = !open }, label = { Text(trOr("slot_curve", "Скорость движения")) })
        if (!open) return
    }
    val shown = key?.curve ?: slot.tracks.firstOrNull { it.keys.isNotEmpty() }?.keys?.first()?.curve ?: return
    CurvePreview(shown)
    for (g in CurvePresets.groups) {
        Text(trOr("cg_" + g.id, g.name), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (p in g.presets) {
                FilterChip(selected = shown == p.curve, onClick = {
                    state.updateSlot(slot.id) { s ->
                        s.copy(tracks = s.tracks.map { t ->
                            t.copy(keys = t.keys.mapIndexed { i, k ->
                                if (key == null || (t.id == track?.id && i == ref?.index)) k.copy(curve = p.curve) else k
                            })
                        })
                    }
                    state.motionPlaying = false; state.motionSeek(slot.start.toFloat()); state.motionPlaying = true
                }, label = { Text(trOr("curve_" + p.id, p.name)) })
            }
        }
    }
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
        for (d in listOf(-250, 100, 250, 500, 1000)) {
            FilterChip(selected = false, onClick = { seek(rel + d) }, label = { Text((if (d > 0) "+" else "") + secText(d)) })
        }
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
