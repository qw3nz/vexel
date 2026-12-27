package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.adaptiveShape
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import github.qwenz.vexel.ui.common.AlertDialog
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.anim.AnimTemplates
import github.qwenz.vexel.anim.Curve
import github.qwenz.vexel.anim.CurvePresets
import github.qwenz.vexel.anim.Key
import github.qwenz.vexel.anim.Prop
import github.qwenz.vexel.anim.Target
import github.qwenz.vexel.anim.Track
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.render.Transitions
import github.qwenz.vexel.shapes.ShapeLibrary
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Text
import kotlin.math.max
import kotlin.math.roundToInt

// ---------------------------------------------------------------- блоки анимации

/** Блок на таймлайне: все ключи с одной меткой (шаблон, морфинг, орбита). */
internal class MBlock(val key: String, val label: String, val start: Int, val end: Int) {
    val length: Int get() = end - start
}

private fun secText(ms: Int): String = String.format(java.util.Locale.US, "%.2f", ms / 1000f)

private fun blockLabel(key: String): String {
    val id = key.substringBefore('#')
    return when (id) {
        "morph" -> trOr("blk_morph", "Морфинг")
        "orbit-group" -> trOr("tpl_orbit", "Орбита")
        else -> trOr("tpl_$id", AnimTemplates.list.firstOrNull { it.id == id }?.name ?: id)
    }
}

/** Блоки выбранного слоя (или все, если слой не выбран), по порядку начала. */
internal fun blocksFor(state: EditorState, target: Target?): List<MBlock> {
    val times = HashMap<String, MutableList<Int>>()
    val onTarget = HashSet<String>()
    for (tr in state.motion.tracks) for (k in tr.keys) {
        if (k.blk.isEmpty()) continue
        times.getOrPut(k.blk) { ArrayList() }.add(k.t)
        if (target == null || tr.target == target) onTarget.add(k.blk)
    }
    return times.filterKeys { it in onTarget }
        .map { (b, ts) -> MBlock(b, blockLabel(b), ts.minOrNull() ?: 0, ts.maxOrNull() ?: 0) }
        .sortedBy { it.start }
}

private fun mapBlock(tracks: List<Track>, key: String, f: (Int) -> Int): List<Track> =
    tracks.map { tr ->
        if (tr.keys.none { it.blk == key }) tr
        else tr.copy(keys = tr.keys.map { k -> if (k.blk == key) k.copy(t = f(k.t).coerceAtLeast(0)) else k }.sortedBy { it.t })
    }

private fun lastTime(tracks: List<Track>, key: String): Int =
    tracks.maxOfOrNull { tr -> tr.keys.filter { it.blk == key }.maxOfOrNull { it.t } ?: 0 } ?: 0

/** Сдвигает блок на [delta] мс относительно исходных дорожек [base]. */
internal fun moveBlock(state: EditorState, key: String, base: List<Track>, delta: Int, tag: String?) {
    state.editMotion(tag) { d ->
        val nt = mapBlock(base, key) { it + delta }
        d.copy(tracks = nt, durationMs = max(d.durationMs, lastTime(nt, key) + 200).coerceAtMost(30000))
    }
}

/** Двигает левый край блока на [delta] мс, правый остаётся на месте (остальные ключи растягиваются пропорционально). */
internal fun trimBlockStart(state: EditorState, key: String, base: List<Track>, start: Int, oldLen: Int, delta: Int, tag: String?) {
    if (oldLen <= 0) return
    val end = start + oldLen
    val ns = (start + delta).coerceIn(0, end - 100)
    val nl = end - ns
    state.editMotion(tag) { d ->
        d.copy(tracks = mapBlock(base, key) { ns + ((it - start).toLong() * nl / oldLen).toInt() })
    }
}

/** Растягивает блок так, чтобы его длина стала [newLen] мс (начало на месте). */
internal fun resizeBlock(state: EditorState, key: String, base: List<Track>, start: Int, oldLen: Int, newLen: Int, tag: String?) {
    if (oldLen <= 0) return
    val nl = max(newLen, 100)
    state.editMotion(tag) { d ->
        val nt = mapBlock(base, key) { start + ((it - start).toLong() * nl / oldLen).toInt() }
        d.copy(tracks = nt, durationMs = max(d.durationMs, lastTime(nt, key) + 200).coerceAtMost(30000))
    }
}

private fun deleteBlock(state: EditorState, key: String) {
    state.editMotion { d ->
        d.copy(tracks = d.tracks.map { tr -> tr.copy(keys = tr.keys.filter { it.blk != key }) }.filter { it.keys.isNotEmpty() })
    }
}

private fun duplicateBlock(state: EditorState, b: MBlock) {
    val nk = b.key.substringBefore('#') + "#" + newId()
    val shift = b.length + 150
    state.editMotion { d ->
        val nt = d.tracks.map { tr ->
            val add = tr.keys.filter { it.blk == b.key }.map { it.copy(t = it.t + shift, blk = nk) }
            if (add.isEmpty()) tr else tr.copy(keys = (tr.keys + add).sortedBy { it.t })
        }
        d.copy(tracks = nt, durationMs = max(d.durationMs, lastTime(nt, nk) + 200).coerceAtMost(30000))
    }
}

@Composable
private fun TimeRuler(state: EditorState) {
    val dur = state.motion.durationMs.coerceAtLeast(1)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(26.dp).clip(adaptiveShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(dur) {
                detectTapGestures { o -> state.motionPlaying = false; state.motionSeek(o.x / size.width * dur) }
            }
            .pointerInput(dur) {
                detectDragGestures { ch, _ -> ch.consume(); state.motionPlaying = false; state.motionSeek(ch.position.x.coerceIn(0f, size.width.toFloat()) / size.width * dur) }
            },
    ) {
        val steps = (dur / 1000).coerceIn(1, 30)
        for (s in 0..steps) {
            val ms = if (s == steps) dur else s * 1000
            Text(
                if (s == steps) secText(dur) else "$s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.offset(x = (maxWidth * (ms.toFloat() / dur) - (if (s == steps) 30.dp else 0.dp)).coerceAtLeast(0.dp), y = 5.dp),
            )
        }
    }
}

@Composable
private fun BlockBar(state: EditorState, b: MBlock, selected: Boolean, onSelect: () -> Unit) {
    val dur = state.motion.durationMs.coerceAtLeast(1)
    val cur by rememberUpdatedState(b)
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().height(40.dp).clip(adaptiveShape(12.dp)).background(scheme.surfaceContainerHighest)) {
        val wPx = with(LocalDensity.current) { maxWidth.toPx() }
        val startDp = maxWidth * (b.start.toFloat() / dur)
        val widthDp = (maxWidth * (b.length.toFloat() / dur)).coerceAtLeast(40.dp)
        var base by remember { mutableStateOf<List<Track>?>(null) }
        Box(
            Modifier.offset(x = startDp.coerceAtMost((maxWidth - widthDp).coerceAtLeast(0.dp))).width(widthDp).fillMaxHeight().padding(vertical = 4.dp)
                .clip(adaptiveShape(10.dp)).background(if (selected) scheme.primary else scheme.primaryContainer)
                .clickable(onClick = onSelect)
                .pointerInput(b.key, dur) {
                    var acc = 0f
                    detectDragGestures(
                        onDragStart = { onSelect(); base = state.motion.tracks; acc = 0f },
                        onDragEnd = { base = null }, onDragCancel = { base = null },
                    ) { ch, drag ->
                        ch.consume(); acc += drag.x
                        val b0 = base ?: return@detectDragGestures
                        val delta = ((acc / wPx * dur) / 50f).roundToInt() * 50
                        moveBlock(state, cur.key, b0, delta, "blk:${cur.key}")
                    }
                },
        ) {
            Text(
                b.label, Modifier.align(Alignment.CenterStart).padding(start = 10.dp, end = 22.dp), maxLines = 1, style = MaterialTheme.typography.labelLarge,
                color = if (selected) scheme.onPrimary else scheme.onPrimaryContainer,
            )
            // правый край: тянем, чтобы изменить длину
            Box(
                Modifier.align(Alignment.CenterEnd).width(22.dp).fillMaxHeight()
                    .background((if (selected) scheme.onPrimary else scheme.onPrimaryContainer).copy(alpha = 0.18f))
                    .pointerInput(b.key, dur) {
                        var acc = 0f; var startMs = 0; var len = 0
                        detectDragGestures(
                            onDragStart = { onSelect(); base = state.motion.tracks; acc = 0f; startMs = cur.start; len = cur.length },
                            onDragEnd = { base = null }, onDragCancel = { base = null },
                        ) { ch, drag ->
                            ch.consume(); acc += drag.x
                            val b0 = base ?: return@detectDragGestures
                            val newLen = len + ((acc / wPx * dur) / 50f).roundToInt() * 50
                            resizeBlock(state, cur.key, b0, startMs, len, newLen, "blr:${cur.key}")
                        }
                    },
            )
        }
    }
}

/** Вкладка анимаций слоя: блоки на таймлайне (двигаются и растягиваются пальцем), точное время, копия и удаление. */
@Composable
internal fun BlocksTab(state: EditorState, openCatalog: () -> Unit) {
    val target = state.motionTarget
    val blocks = blocksFor(state, target)
    var sel by remember { mutableStateOf<String?>(null) }
    var exact by remember { mutableStateOf<MBlock?>(null) }
    val selected = blocks.firstOrNull { it.key == sel }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = openCatalog) { Text(trOr("tpl_catalog", "Каталог шаблонов")) }
        Text(
            if (target == null) trOr("motion_pick", "Выберите слой") else state.motionDoc().targetName(target),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            modifier = Modifier.weight(1f),
        )
    }
    TimeRuler(state)
    val dur = state.motion.durationMs.coerceAtLeast(1)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (b in blocks) BlockBar(state, b, b.key == sel) { sel = b.key }
            if (blocks.isEmpty()) {
                Text(
                    trOr("blk_empty", "Откройте каталог и выберите шаблон"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        // красная линия текущего времени
        Box(
            Modifier.offset(x = (maxWidth * (state.motionTime / dur).coerceIn(0f, 1f))).width(2.dp).height(
                (blocks.size.coerceAtLeast(1) * 46).dp,
            ).background(MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
        )
    }
    if (selected != null) {
        Text(
            "${selected.label}: ${secText(selected.start)} - ${secText(selected.end)} ${trOr("sec_short", "с")}  (${secText(selected.length)} ${trOr("sec_short", "с")})",
            style = MaterialTheme.typography.labelLarge,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(trOr("blk_start", "Старт"), style = MaterialTheme.typography.labelMedium)
            for (d in listOf(-500, -100, 100, 500)) FilterChip(
                selected = false, onClick = { moveBlock(state, selected.key, state.motion.tracks, d, null) },
                label = { Text((if (d > 0) "+" else "") + secText(d)) },
            )
            Text(trOr("blk_len", "Длина"), style = MaterialTheme.typography.labelMedium)
            for (d in listOf(-500, -100, 100, 500)) FilterChip(
                selected = false, onClick = { resizeBlock(state, selected.key, state.motion.tracks, selected.start, selected.length, selected.length + d, null) },
                label = { Text((if (d > 0) "+" else "") + secText(d)) },
            )
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = false, onClick = { exact = selected }, label = { Text(trOr("blk_exact", "Точно...")) })
            FilterChip(selected = false, onClick = { duplicateBlock(state, selected) }, label = { Text(trOr("blk_copy", "Копия")) })
            FilterChip(selected = false, onClick = { deleteBlock(state, selected.key); sel = null }, label = { Text(trOr("blk_delete", "Удалить")) })
        }
    }
    exact?.let { b -> ExactTimeDialog(state, b) { exact = null } }
}

/** Настройки одного блока: время начала и длина кнопками, точный ввод, копия, удаление, замена из каталога. */
@Composable
internal fun BlockControls(state: EditorState, selected: MBlock, openCatalog: () -> Unit, onDeleted: () -> Unit = {}) {
    var exact by remember { mutableStateOf<MBlock?>(null) }
    Text(
        "${selected.label}: ${secText(selected.start)} - ${secText(selected.end)} ${trOr("sec_short", "с")}  (${secText(selected.length)} ${trOr("sec_short", "с")})",
        style = MaterialTheme.typography.labelLarge,
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(trOr("blk_start", "Старт"), style = MaterialTheme.typography.labelMedium)
        for (d in listOf(-500, -100, 100, 500)) FilterChip(
            selected = false, onClick = { moveBlock(state, selected.key, state.motion.tracks, d, null) },
            label = { Text((if (d > 0) "+" else "") + secText(d)) },
        )
        Text(trOr("blk_len", "Длина"), style = MaterialTheme.typography.labelMedium)
        for (d in listOf(-500, -100, 100, 500)) FilterChip(
            selected = false, onClick = { resizeBlock(state, selected.key, state.motion.tracks, selected.start, selected.length, selected.length + d, null) },
            label = { Text((if (d > 0) "+" else "") + secText(d)) },
        )
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = false, onClick = { exact = selected }, label = { Text(trOr("blk_exact", "Точно...")) })
        FilterChip(selected = false, onClick = { duplicateBlock(state, selected) }, label = { Text(trOr("blk_copy", "Копия")) })
        FilterChip(selected = false, onClick = openCatalog, label = { Text(trOr("blk_replace", "Каталог")) })
        FilterChip(selected = false, onClick = { deleteBlock(state, selected.key); onDeleted() }, label = { Text(trOr("blk_delete", "Удалить")) })
    }
    exact?.let { b -> ExactTimeDialog(state, b) { exact = null } }
}

@Composable
private fun ExactTimeDialog(state: EditorState, b: MBlock, onDismiss: () -> Unit) {
    var start by remember { mutableStateOf(secText(b.start)) }
    var len by remember { mutableStateOf(secText(b.length)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(b.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(start, { start = it }, singleLine = true, label = { Text(trOr("blk_start_s", "Старт, с")) })
                OutlinedTextField(len, { len = it }, singleLine = true, label = { Text(trOr("blk_len_s", "Длина, с")) })
            }
        },
        confirmButton = {
            TextButton({
                val s = ((start.replace(',', '.').toFloatOrNull() ?: (b.start / 1000f)) * 1000).roundToInt().coerceAtLeast(0)
                val l = ((len.replace(',', '.').toFloatOrNull() ?: (b.length / 1000f)) * 1000).roundToInt().coerceAtLeast(100)
                val base = state.motion.tracks
                // сначала растягиваем на месте, потом переносим на нужное начало
                resizeBlock(state, b.key, base, b.start, b.length, l, null)
                moveBlock(state, b.key, state.motion.tracks, s - b.start, null)
                onDismiss()
            }) { Text(trOr("ok", "Готово")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(trOr("cancel", "Отмена")) } },
    )
}

// ---------------------------------------------------------------- длительность всей анимации

/** Ввод длительности анимации точным числом (3 с, 7.5 с) и быстрые значения. */
@Composable
internal fun DurationDialog(state: EditorState, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(secText(state.motion.durationMs)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(trOr("motion_duration", "Длительность анимации")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(text, { text = it }, singleLine = true, label = { Text(trOr("blk_len_s", "Секунды")) })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in listOf(1, 2, 3, 5, 8, 10, 15)) FilterChip(selected = false, onClick = { text = s.toString() }, label = { Text("$s") })
                }
            }
        },
        confirmButton = {
            TextButton({
                val v = text.replace(',', '.').toFloatOrNull()
                if (v != null) state.setMotionDuration((v * 1000).roundToInt())
                onDismiss()
            }) { Text(trOr("ok", "Готово")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(trOr("cancel", "Отмена")) } },
    )
}

// ---------------------------------------------------------------- морфинг

/** Превращение фигуры в другую за выбранное время: один тап по новой фигуре, без ключей. */
@Composable
internal fun MorphTab(state: EditorState, openCatalog: () -> Unit) {
    val target = state.motionTarget
    val doc = state.motionDoc()
    val node = target?.let { doc.nodeOf(it) }
    if (target == null || node == null || node.kind != NodeKind.SHAPE) {
        Text(
            trOr("morph_hint", "Выберите слой-фигуру на холсте"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = openCatalog) { Text(trOr("morph_catalog", "Каталог морфинга")) }
        return
    }
    Button(onClick = openCatalog) { Text(trOr("morph_catalog", "Каталог морфинга")) }
    var ms by remember { mutableStateOf(1000) }
    val t0 = state.motionTime.roundToInt()
    val existing = doc.trackOf(target, Prop.SHAPE)
    val current = existing?.keys?.lastOrNull { it.t <= t0 }?.shape?.takeIf { it.isNotEmpty() } ?: node.shapeId
    Text("${trOr("morph_now", "Сейчас")}: ${ShapeLibrary.get(current)?.name ?: current}  (${secText(t0)} ${trOr("sec_short", "с")})", style = MaterialTheme.typography.labelLarge)
    Text(trOr("morph_time", "За сколько"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (v in listOf(300, 500, 1000, 1500, 2000, 3000)) FilterChip(selected = ms == v, onClick = { ms = v }, label = { Text(secText(v)) })
    }
    Text(trOr("morph_to", "Превратить в"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (def in ShapeLibrary.all) {
            if (def.id == current) continue
            FilterChip(selected = false, onClick = { applyMorph(state, target, current, def.id, t0, ms) }, label = { Text(def.name) })
        }
    }
}

internal fun applyMorph(state: EditorState, target: Target, from: String, to: String, t0: Int, ms: Int) {
    val blk = "morph#" + newId()
    state.editMotion { d ->
        val old = d.trackOf(target, Prop.SHAPE)
        // всё, что было после начала нового морфинга, заменяется им
        val keep = old?.keys?.filter { it.t < t0 } ?: emptyList()
        val startKey = if (keep.isNotEmpty() && keep.last().shape == from) null else Key(t0, shape = from, curve = CurvePresets.Emphasized, blk = blk)
        val keys = keep + listOfNotNull(startKey) + Key(t0 + ms, shape = to, curve = CurvePresets.Emphasized, blk = blk)
        val tr = Track(old?.id ?: newId(), target, Prop.SHAPE, keys.sortedBy { it.t })
        val rest = d.tracks.filter { it.target != target || it.prop != Prop.SHAPE }
        d.copy(tracks = rest + tr, durationMs = max(d.durationMs, t0 + ms + 300).coerceAtMost(30000))
    }
    state.motionSeek(t0.toFloat()); state.motionPlaying = true
}

// ---------------------------------------------------------------- переход между экранами

/** Эффект при смене экрана: работает в игре (кнопки и автопереход) и в видео. */
@Composable
internal fun ScreenFxTab(state: EditorState, openCatalog: () -> Unit) {
    val i = state.activePage
    val pg = state.pages.getOrNull(i)
    if (pg == null || state.pages.size < 2) {
        Text(trOr("fx_need_pages", "Нужно хотя бы два экрана: добавьте экран в списке экранов."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Button(onClick = openCatalog) { Text(trOr("fx_catalog", "Каталог переходов")) }
    Text("${trOr("fx_from", "Эффект при уходе с экрана")}: ${pg.name}", style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = pg.transition.isEmpty(), onClick = { state.setPageTransition(i, "") }, label = { Text(trOr("fx_none", "Без эффекта")) })
        for ((id, name) in Transitions.all) {
            if (Transitions.isMorph(id)) continue
            FilterChip(selected = pg.transition == id, onClick = { state.setPageTransition(i, id) }, label = { Text(trOr("trn_$id", name)) })
        }
    }
    val curMs = pg.transitionMs.takeIf { it > 0 } ?: 450
    Text(trOr("fx_time", "Длительность эффекта"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (v in listOf(250, 450, 700, 1000, 1500, 2500)) {
            FilterChip(selected = curMs == v, onClick = { state.setPageTransition(i, pg.transition, v) }, label = { Text(secText(v)) })
        }
    }
}

private fun currentShape(doc: github.qwenz.vexel.anim.MotionDoc, target: Target, rest: String, t0: Int): String =
    doc.trackOf(target, Prop.SHAPE)?.keys?.lastOrNull { it.t <= t0 }?.shape?.takeIf { it.isNotEmpty() } ?: rest

/** Превращает выбранную фигуру в [to] от текущего времени за [ms]; false, если выбрана не фигура. */
internal fun morphSelectedTo(state: EditorState, to: String, ms: Int): Boolean {
    val target = state.motionTarget ?: return false
    val doc = state.motionDoc()
    val node = doc.nodeOf(target) ?: return false
    if (node.kind != NodeKind.SHAPE) return false
    val t0 = state.motionTime.roundToInt()
    val cur = currentShape(doc, target, node.shapeId, t0)
    if (cur == to) return false
    applyMorph(state, target, cur, to, t0, ms)
    return true
}

/** Морфинг-цикл: фигура по очереди перетекает через набор фигур и возвращается в исходную. */
internal fun morphCycleSelected(state: EditorState, stepMs: Int): Boolean {
    val target = state.motionTarget ?: return false
    val doc = state.motionDoc()
    val node = doc.nodeOf(target) ?: return false
    if (node.kind != NodeKind.SHAPE) return false
    val t0 = state.motionTime.roundToInt()
    val cur = currentShape(doc, target, node.shapeId, t0)
    val order = ShapeLibrary.loaderOrder.filter { ShapeLibrary.get(it) != null && it != cur }
    val blk = "morph#" + newId()
    state.editMotion { d ->
        val old = d.trackOf(target, Prop.SHAPE)
        val keep = old?.keys?.filter { it.t < t0 } ?: emptyList()
        val keys = ArrayList<Key>(keep)
        keys += Key(t0, shape = cur, curve = CurvePresets.Emphasized, blk = blk)
        order.forEachIndexed { i, id -> keys += Key(t0 + (i + 1) * stepMs, shape = id, curve = CurvePresets.Emphasized, blk = blk) }
        keys += Key(t0 + (order.size + 1) * stepMs, shape = cur, curve = CurvePresets.Emphasized, blk = blk)
        val end = t0 + (order.size + 1) * stepMs
        val tr = Track(old?.id ?: newId(), target, Prop.SHAPE, keys.sortedBy { it.t })
        d.copy(tracks = d.tracks.filter { it.target != target || it.prop != Prop.SHAPE } + tr, durationMs = max(d.durationMs, end + 300).coerceAtMost(30000))
    }
    state.motionSeek(t0.toFloat()); state.motionPlaying = true
    return true
}
