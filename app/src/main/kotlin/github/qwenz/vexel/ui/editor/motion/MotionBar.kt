package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Ico
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.anim.AnimTemplates
import github.qwenz.vexel.anim.Curve
import github.qwenz.vexel.anim.CurvePresets
import github.qwenz.vexel.anim.Prop
import github.qwenz.vexel.anim.Track
import github.qwenz.vexel.anim.addKeyHere
import github.qwenz.vexel.anim.category
import github.qwenz.vexel.anim.hasKeyAt
import github.qwenz.vexel.anim.setNumberAt
import github.qwenz.vexel.anim.valueAt
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.GlassSurface
import github.qwenz.vexel.ui.common.iosEdgeFade
import github.qwenz.vexel.ui.common.GlassStyle
import github.qwenz.vexel.ui.common.Slider
import github.qwenz.vexel.ui.common.VexelSwitch
import kotlin.math.abs
import kotlin.math.roundToInt

private val LABEL_W = 104.dp
private val ROW_H = 42.dp
private val RULER_H = 28.dp

private fun propLabel(p: Prop): String = trOr("prop_" + p.id, when (p) { Prop.ROT_X -> "Наклон X"; Prop.ROT_Y -> "Наклон Y"; else -> p.id })
private fun fmtSec(ms: Float): String = String.format(java.util.Locale.US, "%.2f", ms / 1000f)

/** Редиктируемые свойства (морфинг фигур в этой версии не показывается). */
private fun editableProps(state: EditorState): List<Prop> {
    val t = state.motionTarget ?: return emptyList()
    return state.motionDoc().propsFor(t).filter { it != Prop.SHAPE && it != Prop.FILL }
}

private fun propRange(p: Prop, state: EditorState): ClosedFloatingPointRange<Float> {
    val m = maxOf(state.width, state.height)
    return when (p) {
        Prop.X, Prop.Y -> -m * 0.6f..m * 0.6f
        Prop.SCALE, Prop.SCALE_X, Prop.SCALE_Y -> 0f..3f
        Prop.ROTATION -> -360f..360f
        Prop.ROT_X, Prop.ROT_Y -> -180f..180f
        Prop.OPACITY -> 0f..1f
        Prop.CORNER -> 0f..200f
        Prop.BLUR -> 0f..40f
        else -> 0f..m
    }
}

/** Нижняя панель анимации: плеер, таймлайн, свойства/шаблоны/кривая. */
@Composable
fun MotionBar(state: EditorState, onVideo: () -> Unit) {
    var mode by remember { mutableIntStateOf(1) }
    var selBlock by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var catalog by remember { androidx.compose.runtime.mutableStateOf(false) }
    var catalogCat by remember { androidx.compose.runtime.mutableStateOf("all") }
    var durDialog by remember { androidx.compose.runtime.mutableStateOf(false) }
    if (durDialog) DurationDialog(state) { durDialog = false }
    if (catalog) TemplateCatalog(state, catalogCat) { catalog = false; mode = 0 }
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.30f).dp
    val sel = state.selection
    androidx.compose.runtime.LaunchedEffect(sel, state.motionGroup) { state.syncMotionTarget() }
    GlassSurface(
        // Material 3: панель - bottom sheet формы extra-large на surfaceContainerLow, уровень 2; Vexel - прежняя тень
        if (github.qwenz.vexel.ui.common.UiStyle.modern) MaterialTheme.shapes.extraLarge else RoundedCornerShape(28.dp),
        Modifier.fillMaxWidth(), GlassStyle.Panel,
        classicColor = MaterialTheme.colorScheme.surfaceContainerLow,
        classicElevation = if (github.qwenz.vexel.ui.common.UiStyle.modern) 3.dp else 6.dp,
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // плеер
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BarIcon(Ico.ToStart, trOr("motion_to_start", "В начало"), { state.motionPlaying = false; state.motionSeek(0f) })
                BarIcon(
                    Ico.Loop, tr("motion_loop"), { state.setMotionLoop(!state.motion.loop) },
                    tint = if (state.motion.loop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = state.motion.loop,
                )
                Text(fmtSec(state.motionTime), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                TextButton(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp), onClick = { durDialog = true }) {
                    Text("/ ${fmtSec(state.motion.durationMs.toFloat())} ${tr("sec_short")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
                Box(Modifier.weight(1f))
                BarIcon(Ico.Undo, tr("undo"), { state.undoMotion() }, enabled = state.motionCanUndo)
                BarIcon(Ico.Check, trOr("done", "Готово"), { state.closeMotion() })
            }
            MotionToolbar(state, mode, { mode = it }, onVideo, { catalogCat = "all"; catalog = true }, { catalogCat = "all"; catalog = true })
            Column(Modifier.heightIn(max = maxH).iosEdgeFade(top = 0.dp, bottom = 0.dp, ramp = 10.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (mode) {
                    0 -> TimelinePanel(state, selBlock, { selBlock = it }) { catalogCat = "all"; catalog = true }
                    1 -> { MotionTimeline(state); if (state.motionTarget == null) NoTarget() else { PropsTab(state); CurveTab(state) } }
                    2 -> MorphTab(state) { catalogCat = "morph"; catalog = true }
                    3 -> ScreenFxTab(state) { catalogCat = "screens"; catalog = true }
                    else -> MoreTab(state, onVideo)
                }
            }
        }
    }
}

/** Кнопка-значок панели анимации: в Glasmio - его стеклянная кнопка, иначе значок с круглой областью нажатия. */
@Composable
private fun BarIcon(
    ico: Ico,
    label: String,
    onClick: () -> Unit,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.QIconButton(ico, onClick, label = label, enabled = enabled, selected = selected, size = 40.dp)
        return
    }
    Box(
        Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { QIcon(ico, tint = if (enabled) tint else tint.copy(alpha = 0.38f), size = 22.dp) }
}

@Composable
private fun NoTarget() {
    Text(tr("motion_pick"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PropsTab(state: EditorState) {
    val target = state.motionTarget
    if (target == null) { NoTarget(); return }
    val doc = state.motionDoc()
    val tMs = state.motionTime.roundToInt()
    val hasGroup = state.nodes.any { it.id == state.selection.firstOrNull() && it.group.isNotEmpty() }
    if (hasGroup) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VexelSwitch(state.motionGroup, { state.motionGroup = it })
            Text(tr("motion_group"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
    Text(doc.targetName(target), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    for (p in editableProps(state)) {
        val v = doc.valueAt(target, p, state.motionTime)
        val keyed = doc.hasKeyAt(target, p, tMs)
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(propLabel(p), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(String.format(java.util.Locale.US, "%.2f", v), style = MaterialTheme.typography.labelMedium)
                BarIcon(
                    if (keyed) Ico.KeyFilled else Ico.Key, trOr("motion_key", "Ключевой кадр"),
                    {
                        state.editMotion {
                            if (keyed) {
                                val tr = it.trackOf(target, p)
                                val i = tr?.keyAt(tMs) ?: -1
                                if (tr != null && i >= 0) it.withoutKey(tr.id, i) else it
                            } else it.addKeyHere(target, p, tMs)
                        }
                    },
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(v, { nv -> state.editMotion("v:${target.key}:${p.id}") { d -> d.setNumberAt(target, p, tMs, nv) } }, Modifier.fillMaxWidth(), valueRange = propRange(p, state))
        }
    }
}

@Composable
private fun TemplatesTab(state: EditorState) {
    val target = state.motionTarget
    if (target == null) { NoTarget(); return }
    val node = state.motionDoc().nodeOf(target)
    val list = AnimTemplates.forTarget(node)
    val pv = state.tplPreview
    if (pv != null) {
        val name = list.firstOrNull { it.id == pv }?.let { trOr("tpl_" + it.id, it.name) } ?: pv
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            BarIcon(Ico.Replay, trOr("replay", "Повторить"), { state.replayTemplate() })
            TextButton({ state.cancelTemplate() }) { Text(trOr("cancel", "Отмена")) }
            github.qwenz.vexel.ui.common.Button(onClick = { state.commitTemplate() }) { Text(trOr("apply", "Применить")) }
        }
    }
    for (cat in AnimTemplates.categories) {
        val items = list.filter { it.category == cat }
        if (items.isEmpty()) continue
        Text(trOr("tplcat_$cat", cat), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (tpl in items) {
                FilterChip(selected = state.tplPreview == tpl.id, onClick = {
                    val start = if (state.tplPreview != null) state.tplStart else state.motionTime.roundToInt()
                    val tracks = tpl.build(target, node, start, tpl.defaultMs)
                    state.previewTemplate(tpl.id, start) { d ->
                        val nd = d.withTracks(tracks)
                        val end = tracks.maxOfOrNull { t -> t.keys.maxOfOrNull { k -> k.t } ?: 0 } ?: 0
                        if (end > nd.durationMs) nd.copy(durationMs = end + 300) else nd
                    }
                }, label = { Text(trOr("tpl_" + tpl.id, tpl.name)) })
            }
        }
    }
}

@Composable
private fun CurveTab(state: EditorState) {
    val ref = state.motionKey
    val trk = ref?.let { r -> state.motion.tracks.firstOrNull { it.id == r.trackId } }
    val key = trk?.keys?.getOrNull(ref?.index ?: -1)
    if (trk == null || key == null || ref == null) {
        Text(tr("motion_pick_key"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val next = trk.keys.getOrNull(ref.index + 1)
    if (next == null) {
        Text(tr("last_key"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    CurvePreview(key.curve)
    for (g in CurvePresets.groups) {
        Text(trOr("cg_" + g.id, g.name), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (p in g.presets) {
                FilterChip(selected = key.curve == p.curve, onClick = {
                    state.editMotion { d -> d.withKeyChanged(trk.id, ref.index) { k -> k.copy(curve = p.curve) } }
                    state.motionPlaying = false; state.motionSeek(key.t.toFloat()); state.motionPlaying = true
                }, label = { Text(trOr("curve_" + p.id, p.name)) })
            }
        }
    }
}

@Composable
private fun CurvePreview(curve: Curve) {
    val c = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(72.dp).background(c.surfaceContainerHighest, github.qwenz.vexel.ui.theme.DsShape.tile)) {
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
        drawLine(c.outlineVariant, Offset(pad, pad + h * (1f - (0f - lo) / (hi - lo))), Offset(pad + w, pad + h * (1f - (0f - lo) / (hi - lo))), 1.dp.toPx())
        drawLine(c.outlineVariant, Offset(pad, pad + h * (1f - (1f - lo) / (hi - lo))), Offset(pad + w, pad + h * (1f - (1f - lo) / (hi - lo))), 1.dp.toPx())
        drawPath(path, c.primary, style = Stroke(2.5.dp.toPx()))
    }
}

@Composable
private fun MoreTab(state: EditorState, onVideo: () -> Unit) {
    Text("${tr("motion_duration")}: ${fmtSec(state.motion.durationMs.toFloat())} ${tr("sec_short")}", style = MaterialTheme.typography.labelLarge)
    Slider(state.motion.durationMs / 1000f, { state.setMotionDuration((it * 10).roundToInt() * 100) }, Modifier.fillMaxWidth(), valueRange = 1f..15f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VexelSwitch(state.motion.loop, { state.setMotionLoop(it) })
        Text(tr("motion_loop"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
    Text(tr("motion_jump"), style = MaterialTheme.typography.labelLarge)
    val jump = state.currentJump()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = jump == null, onClick = { state.setJump(null) }, label = { Text(tr("motion_jump_none")) })
        state.pages.forEachIndexed { i, pg ->
            if (i == state.activePage) return@forEachIndexed
            FilterChip(selected = jump?.to == pg.id, onClick = { state.setJump(pg.id) }, label = { Text(pg.name) })
        }
    }
    if (jump != null) {
        Text(tr("motion_jump_at", fmtSec(jump.t.toFloat())), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in listOf(-500, -100, 100, 500, 1000)) {
                FilterChip(selected = false, onClick = { state.nudgeJump(d) },
                    label = { Text((if (d > 0) "+" else "") + fmtSec(d.toFloat()) + " " + tr("sec_short")) })
            }
        }
    }
    Text(trOr("motion_stretch", "Растянуть по времени"), style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, k) in listOf("x0.5" to 0.5f, "x0.75" to 0.75f, "x1.25" to 1.25f, "x1.5" to 1.5f, "x2" to 2f, "x3" to 3f)) {
            FilterChip(selected = false, onClick = { state.stretchMotion(k) }, label = { Text(label) }, enabled = !state.motion.isEmpty)
        }
    }
    github.qwenz.vexel.ui.common.Button(onClick = onVideo, enabled = !state.motion.isEmpty, modifier = Modifier.fillMaxWidth()) { Text(tr("motion_video")) }
}

/** Таймлайн: линейка (тянуть - перемотка), дорожки с ромбиками-ключами (тап - выбрать, тянуть - сдвинуть). */
@Composable
private fun MotionTimeline(state: EditorState) {
    val density = LocalDensity.current
    val pxPerMs = with(density) { state.motionZoom.dp.toPx() } / 1000f
    val dur = state.motion.durationMs
    val contentW = with(density) { (dur * pxPerMs).toDp() } + 60.dp
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val c = MaterialTheme.colorScheme
    val rows = state.pageTracks().sortedWith(compareBy({ it.target.key }, { it.prop.ordinal }))
    val curTime by rememberUpdatedState(state.motionTime)
    val doc = state.motionDoc()
    Column(Modifier.fillMaxWidth().height(RULER_H + ROW_H * 3.6f).background(c.surfaceContainerHighest, github.qwenz.vexel.ui.theme.DsShape.tile)) {
        Row(Modifier.fillMaxWidth().height(RULER_H)) {
            Row(Modifier.width(LABEL_W).fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                for ((ico, k) in listOf(Ico.Minus to 1f / 1.4f, Ico.Add to 1.4f)) {
                    val zoom = { state.motionZoom = (state.motionZoom * k).coerceIn(40f, 600f) }
                    val label = if (k < 1f) trOr("zoom_out", "Уменьшить масштаб") else trOr("zoom_in", "Увеличить масштаб")
                    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
                        github.qwenz.vexel.ui.common.GlasmioTap(zoom, Modifier.padding(horizontal = 3.dp).size(28.dp).semantics { contentDescription = label }, shape = androidx.compose.foundation.shape.CircleShape) {
                            QIcon(ico, Modifier.align(Alignment.Center), size = 16.dp)
                        }
                    } else Box(
                        Modifier.padding(horizontal = 3.dp).size(28.dp).clickable(onClick = zoom).semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) { QIcon(ico, size = 16.dp) }
                }
            }
            Box(Modifier.weight(1f).fillMaxSize().horizontalScroll(hScroll)) {
                Canvas(
                    Modifier.width(contentW).fillMaxSize()
                        .pointerInput(pxPerMs) { detectTapGestures { o -> state.motionPlaying = false; state.motionSeek(o.x / pxPerMs) } }
                        .pointerInput(pxPerMs) {
                            detectDragGestures(onDragStart = { o -> state.motionPlaying = false; state.motionSeek(o.x / pxPerMs) }) { ch, _ -> ch.consume(); state.motionSeek(ch.position.x / pxPerMs) }
                        },
                ) {
                    val step = if (state.motionZoom >= 300f) 100 else if (state.motionZoom >= 150f) 250 else if (state.motionZoom >= 70f) 500 else 1000
                    var t = 0
                    while (t <= dur) {
                        val x = t * pxPerMs
                        val major = (t / step) % 2 == 0
                        drawLine(c.outline, Offset(x, size.height - if (major) 10.dp.toPx() else 5.dp.toPx()), Offset(x, size.height), 1.dp.toPx())
                        t += step
                    }
                    drawRect(c.surfaceContainerLow, Offset(dur * pxPerMs, 0f), androidx.compose.ui.geometry.Size(size.width, size.height))
                    state.currentJump()?.let { j ->
                        val jx = j.t * pxPerMs
                        drawLine(c.tertiary, Offset(jx, 0f), Offset(jx, size.height), 3.dp.toPx())
                        drawCircle(c.tertiary, 5.dp.toPx(), Offset(jx, 6.dp.toPx()))
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxSize().verticalScroll(vScroll)) {
                Column(Modifier.width(LABEL_W)) {
                    if (rows.isEmpty()) Box(Modifier.height(ROW_H))
                    rows.forEach { tr ->
                        val selT = state.motionTarget == tr.target
                        Column(
                            Modifier.height(ROW_H).fillMaxWidth()
                                .background(if (selT) c.secondaryContainer.copy(alpha = 0.6f) else Color.Transparent)
                                .padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(doc.targetName(tr.target), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row {
                                Text(propLabel(tr.prop), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, modifier = Modifier.weight(1f))
                                if (state.motionKey?.trackId == tr.id) Box(
                                    Modifier.size(20.dp).clickable { state.editMotion { d -> d.withoutTrack(tr.id) }; state.motionKey = null },
                                    contentAlignment = Alignment.Center,
                                ) { QIcon(Ico.Close, tint = c.error, size = 14.dp) }
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f).horizontalScroll(hScroll)) {
                    Column(Modifier.width(contentW)) {
                        if (rows.isEmpty()) Box(Modifier.height(ROW_H).fillMaxWidth())
                        rows.forEach { tr -> MotionRow(state, tr, pxPerMs) }
                    }
                }
            }
            // красная линия времени нужна только когда есть дорожки: поверх подсказки она только мешала
            if (rows.isNotEmpty()) Canvas(Modifier.fillMaxSize().padding(start = LABEL_W)) {
                val x = curTime * pxPerMs - hScroll.value
                if (x in 0f..size.width) drawLine(c.primary, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
            }
            if (rows.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(tr("tracks_empty"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun MotionRow(state: EditorState, tr: Track, pxPerMs: Float) {
    val c = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val track by rememberUpdatedState(tr)
    Box(Modifier.height(ROW_H).fillMaxWidth().background(if (state.motionTarget == tr.target) c.secondaryContainer.copy(alpha = 0.25f) else Color.Transparent)) {
        Canvas(Modifier.fillMaxSize()) {
            val ks = tr.keys
            for (i in 0 until ks.size - 1) {
                val a = ks[i]; val b = ks[i + 1]
                val same = tr.prop.numeric && abs(a.v - b.v) < 1e-4f
                drawRect(
                    if (same) c.outlineVariant.copy(alpha = 0.5f) else c.primary.copy(alpha = 0.28f),
                    Offset(a.t * pxPerMs, size.height / 2f - 3.dp.toPx()),
                    androidx.compose.ui.geometry.Size((b.t - a.t) * pxPerMs, 6.dp.toPx()),
                )
            }
        }
        tr.keys.forEachIndexed { i, k ->
            val isSel = state.motionKey?.let { it.trackId == tr.id && it.index == i } == true
            val xDp = with(density) { (k.t * pxPerMs).toDp() }
            Box(
                Modifier.offset(x = xDp - 14.dp).size(28.dp, ROW_H)
                    .pointerInput(tr.id, i, pxPerMs) {
                        detectTapGestures {
                            state.motionKey = MotionKeyRef(track.id, i)
                            state.motionPlaying = false
                            state.motionSeek(track.keys.getOrNull(i)?.t?.toFloat() ?: state.motionTime)
                        }
                    }
                    .pointerInput(tr.id, i, pxPerMs) {
                        var idx = i; var startT = 0; var acc = 0f
                        detectDragGestures(onDragStart = {
                            idx = i; startT = track.keys.getOrNull(i)?.t ?: 0; acc = 0f
                            state.motionKey = MotionKeyRef(track.id, idx)
                        }) { ch, amount ->
                            ch.consume()
                            acc += amount.x
                            val nt = (startT + acc / pxPerMs).roundToInt()
                            val snapped = if (abs(nt - state.motionTime) < 25f) state.motionTime.roundToInt() else nt
                            var ni = idx
                            state.editMotion("mv:${track.id}") { d -> val r = d.withKeyMoved(track.id, idx, snapped); ni = r.second; r.first }
                            idx = ni
                            state.motionKey = MotionKeyRef(track.id, idx)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                QIcon(if (isSel) Ico.KeyFilled else Ico.Key, tint = if (isSel) c.tertiary else c.primary, size = if (isSel) 18.dp else 14.dp)
            }
        }
    }
}
