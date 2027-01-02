package github.qwenz.vexel.ui.editor

import androidx.compose.runtime.withFrameNanos
import github.qwenz.vexel.anim.valueAt
import github.qwenz.vexel.anim.Prop
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.animation.core.Animatable
import androidx.graphics.shapes.Cubic
import github.qwenz.vexel.render.MAX_BLUR_LAYERS
import github.qwenz.vexel.render.LayerBackdrop
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import github.qwenz.vexel.i18n.tr
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.graphics.shapes.Morph
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.levels
import github.qwenz.vexel.data.topGroup
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.wantsBackdrop
import github.qwenz.vexel.data.withTextSize
import github.qwenz.vexel.data.boundsOf
import github.qwenz.vexel.data.resizeNode
import github.qwenz.vexel.data.scaleNodes
import github.qwenz.vexel.data.rotate
import github.qwenz.vexel.data.rotationFor
import github.qwenz.vexel.data.snapMove
import github.qwenz.vexel.data.hasLoops
import github.qwenz.vexel.data.looped
import github.qwenz.vexel.render.drawNodes
import github.qwenz.vexel.shapes.ShapeLibrary
import kotlinx.coroutines.launch

private sealed interface Handle {
    data class Resize(val sx: Int, val sy: Int) : Handle
    object Rotate : Handle
    /** Угловая ручка рамки нескольких слоёв: масштабирует всех вместе. */
    data class Group(val sx: Int, val sy: Int) : Handle
}

private class Spot(val handle: Handle, val pos: Offset)

private class MorphAnim(val morph: Morph, val progress: Animatable<Float, AnimationVector1D>)

/** Четыре угловые ручки общей рамки нескольких слоёв (в координатах экрана). */
private fun groupSpots(state: EditorState, box: github.qwenz.vexel.data.Box): List<Spot> = listOf(
    Spot(Handle.Group(-1, -1), state.toScreen(Offset(box.l, box.t))),
    Spot(Handle.Group(1, -1), state.toScreen(Offset(box.r, box.t))),
    Spot(Handle.Group(-1, 1), state.toScreen(Offset(box.l, box.b))),
    Spot(Handle.Group(1, 1), state.toScreen(Offset(box.r, box.b))),
)

/** Положения ручек выделенного слоя в координатах экрана. [d] - пикселей в dp. */
private fun spots(state: EditorState, n: Node, d: Float): List<Spot> {
    val out = ArrayList<Spot>()
    fun at(lx: Float, ly: Float): Offset {
        val r = rotate(lx, ly, n.rotation)
        return state.toScreen(Offset(n.cx + r.first, n.cy + r.second))
    }
    for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1))
        out += Spot(Handle.Resize(sx, sy), at(sx * n.w / 2f, sy * n.h / 2f))
    if (n.kind == NodeKind.TEXT) {
        // у текста бока меняют ширину (строки переносятся), низ - высоту рамки; размер шрифта не трогается
        if (n.h * state.scale > 22 * d) {
            out += Spot(Handle.Resize(-1, 0), at(-n.w / 2f, 0f)); out += Spot(Handle.Resize(1, 0), at(n.w / 2f, 0f))
        }
        if (n.w * state.scale > 56 * d) out += Spot(Handle.Resize(0, 1), at(0f, n.h / 2f))
    } else {
        if (n.w * state.scale > 56 * d) {
            out += Spot(Handle.Resize(0, -1), at(0f, -n.h / 2f)); out += Spot(Handle.Resize(0, 1), at(0f, n.h / 2f))
        }
        if (n.h * state.scale > 56 * d) {
            out += Spot(Handle.Resize(-1, 0), at(-n.w / 2f, 0f)); out += Spot(Handle.Resize(1, 0), at(n.w / 2f, 0f))
        }
    }
    val up = rotate(0f, -1f, n.rotation)
    out += Spot(Handle.Rotate, at(0f, -n.h / 2f) + Offset(up.first, up.second) * (34 * d))
    return out
}

@Composable
fun EditorCanvas(
    state: EditorState,
    onEditText: (String) -> Unit,
    onOpenStyle: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPressEmpty: () -> Unit = {},
    gestures: Gestures,
    onGesture: (Gesture) -> Unit = {},
) {
    val density = LocalDensity.current.density
    SideEffect { state.density0 = density }

    val scheme = MaterialTheme.colorScheme
    // Material 3: рабочий фон вокруг листа - surface (базовый фон), сам лист читается за счёт тона/тени;
    // Vexel и iOS оставляют прежний surfaceContainer
    val workspace = scheme.surfaceContainer
    val primary = scheme.primary
    val surface = scheme.surface
    val guideColor = scheme.tertiary
    val gridColor = scheme.outlineVariant
    val gridCache = remember { GridPathCache() }
    val currentEditText by rememberUpdatedState(onEditText)
    val currentOpenStyle by rememberUpdatedState(onOpenStyle)
    val currentLongEmpty by rememberUpdatedState(onLongPressEmpty)
    val currentGesture by rememberUpdatedState(onGesture)
    val haptic = LocalHapticFeedback.current
    // слои для живого размытия фона под слоями (Android 12+); создаются один раз
    val blurLayers = List(MAX_BLUR_LAYERS) { rememberGraphicsLayer() }

    // --- морфинг при смене фигуры слоя
    val active = remember { mutableStateMapOf<String, MorphAnim>() }
    LaunchedEffect(state) {
        val tracked = HashMap<String, String>()
        snapshotFlow { state.nodes.filter { it.kind == NodeKind.SHAPE }.map { it.id to it.shapeId } }
            .collect { list ->
                for ((id, sid) in list) {
                    val prev = tracked.put(id, sid)
                    if (prev != null && prev != sid) {
                        val m = ShapeLibrary.morph(prev, sid) ?: continue
                        val a = MorphAnim(m, Animatable(0f))
                        active[id] = a
                        launch {
                            a.progress.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 260f))
                            if (active[id] === a) active.remove(id)
                        }
                    }
                }
            }
    }

    // зацикленные анимации слоёв (загрузки, вращение): часы идут, только пока такие слои есть на листе
    var loopTime by remember { mutableStateOf(0L) }
    val looping = state.nodes.hasLoops()
    LaunchedEffect(looping) {
        while (looping) loopTime = androidx.compose.runtime.withFrameMillis { it }
    }

    // предпросмотр анимации в редакторе
    LaunchedEffect(state.liveOn) {
        var last = 0L
        while (state.liveOn) {
            val now = withFrameNanos { it }
            if (last != 0L) state.liveTick((now - last) / 1_000_000_000f)
            last = now
        }
    }
    LaunchedEffect(state.motionPlaying, state.play) {
        if (!state.motionPlaying || state.play) return@LaunchedEffect
        var last = 0L
        while (state.motionPlaying) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            if (last != 0L) state.motionStep((now - last) / 1_000_000_000f)
            last = now
        }
    }

    // плавные переходы переключателей в режиме 'Играть'
    LaunchedEffect(state.play) {
        if (!state.play) return@LaunchedEffect
        var last = 0L
        var recPrev = 0L; var recAcc = 0L
        var simAcc = 0f
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dtSec = if (last != 0L) (now - last) / 1_000_000_000f else 0f
            if (state.playHasSpin && !state.playFreeze) state.playTime += dtSec
            state.playAppearStep(dtSec)
            state.playFxStep(dtSec)
            if (!state.playFreeze) state.motionStep(dtSec)
            last = now
            // анимации идут фиксированными шагами 30 раз в секунду: скорость не зависит от частоты экрана (60/90/120 Гц),
            // а в записи видео переходы получаются одинаковыми и плавными
            simAcc = (simAcc + dtSec.coerceAtMost(0.1f)).coerceAtMost(0.2f)
            var simSteps = 0
            while (simAcc >= SIM_STEP) { simAcc -= SIM_STEP; simSteps++ }
            repeat(simSteps) {
            for ((g, tg) in state.playTarget.entries.map { it.key to it.value }) {
                val cur = state.playShown[g] ?: tg
                if (state.playKind[g] == "nav") {
                    // Material 3: значение меняется сразу, анимируется только раскрытие индикатора на новом пункте
                    if (cur != tg) { state.playGrow[g] = kotlin.math.round(cur).toInt() to 0f; state.playShown[g] = tg }
                    else state.playGrow[g]?.let { (from, p) -> if (p >= 1f) state.playGrow.remove(g) else state.playGrow[g] = from to (p + (1.02f - p) * 0.3f).coerceAtMost(1f) }
                } else if (cur != tg) {
                    val nx = cur + (tg - cur) * 0.28f
                    val nv = if (abs(tg - nx) < 0.01f) tg else nx
                    state.playShown[g] = nv
                    state.playVel[g] = (state.playVel[g] ?: 0f) * 0.5f + (nv - cur) * 0.5f
                } else if ((state.playVel[g] ?: 0f) != 0f) {
                    val v = (state.playVel[g] ?: 0f) * 0.5f
                    if (abs(v) < 0.002f) state.playVel.remove(g) else state.playVel[g] = v
                }
                // нажатие: короткая вспышка, после достижения максимума возвращается назад
                if (state.playKind[g] == "press" && (state.playShown[g] ?: 0f) >= 0.9f && tg > 0.5f && g !in state.playHold && !state.playFreeze) state.playTarget[g] = 0f
            }
            // палец отпущен: линза остаётся, пока индикатор не доедет до вкладки (как animateToValue в библиотеке)
            if (!state.playFreeze) for (g in state.playRelease.toList()) {
                if (abs((state.playShown[g] ?: 0f) - (state.playTarget[g] ?: 0f)) < 0.08f) { state.playPressT[g] = 0f; state.playRelease.remove(g) }
            }
            for ((g, t) in state.playPressT.entries.toList()) {
                val cur = state.playPress[g] ?: 0f
                val nx = cur + (t - cur) * 0.25f
                state.playPress[g] = if (abs(t - nx) < 0.01f) t else nx
                if (t == 0f && (state.playPress[g] ?: 0f) == 0f) { state.playPress.remove(g); state.playPressT.remove(g) }
            }
            }
            // запись превью: кадры берутся с постоянной частотой 30/с независимо от частоты экрана
            if (state.recording) {
                if (recPrev != 0L) recAcc += now - recPrev
                recPrev = now
                if (recAcc > 400_000_000L) recAcc = 400_000_000L
                if (recAcc >= 33_333_333L) {
                    val base = state.shownNodes()
                    while (recAcc >= 33_333_333L) { state.captureFrame(base); recAcc -= 33_333_333L }
                    if (state.recFrames.size >= 1800) state.stopRec()
                }
            } else { recPrev = 0L; recAcc = 0L }
            // тянучее стекло: после отпускания слой пружинит обратно с лёгким перелётом
            repeat(simSteps) { for (g in state.playPull.keys.toList()) {
                if (g in state.playHold || state.playFreeze) continue
                val p = state.playPull[g] ?: continue
                val v = state.playPullV[g] ?: (0f to 0f)
                val vx = v.first * 0.82f - p.first * 0.22f
                val vy = v.second * 0.82f - p.second * 0.22f
                val nx = p.first + vx; val ny = p.second + vy
                if (abs(nx) < 0.05f && abs(ny) < 0.05f && abs(vx) < 0.05f && abs(vy) < 0.05f) { state.playPull.remove(g); state.playPullV.remove(g) }
                else { state.playPull[g] = nx to ny; state.playPullV[g] = vx to vy }
            } }
        }
    }

    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { state.viewSize = it }
            .pointerInput(state) {
                var lastTapTime = 0L
                var lastTapId: String? = null
                var lastCycleTime = 0L
                var lastCyclePos = Offset.Zero
                var lastEmptyTime = 0L
                var lastEmptyPos = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (state.play) { playGesture(state, down); return@awaitEachGesture }
                    if (state.penOn) { penGesture(state, down); return@awaitEachGesture }
                    if (state.motionOn && state.motionRec != 0 && state.motionSlot() != null) { recordGesture(state, down); return@awaitEachGesture }
                    // пипетка: тап по листу берёт цвет пикселя, всё остальное в это время не работает
                    val pick = state.eyedrop
                    if (pick != null) {
                        val up = waitForUpOrCancellation()
                        if (up != null) {
                            val doc = state.toDoc(up.position)
                            val argb = state.sampleColor(doc.x, doc.y)
                            if (argb != null) { pick(argb); state.eyedrop = null }
                        }
                        return@awaitEachGesture
                    }
                    val d = this.density
                    val slop = viewConfiguration.touchSlop

                    val single = state.selectedNodes().singleOrNull()?.takeIf { !it.locked && it.visible }
                    var spot: Spot? = null
                    if (single != null) {
                        val near = spots(state, single, d)
                            .filter { (it.pos - down.position).getDistance() <= 26 * d }
                        spot = near.firstOrNull { it.handle is Handle.Rotate }
                            ?: near.minByOrNull { (it.pos - down.position).getDistance() }
                    }
                    // несколько слоёв: ручки на углах общей рамки
                    val multiSel = if (single == null) state.selectedNodes().filter { !it.locked && it.visible }.takeIf { it.size >= 2 } else null
                    if (multiSel != null) {
                        val gb = boundsOf(multiSel)
                        if (gb != null) spot = groupSpots(state, gb)
                            .filter { (it.pos - down.position).getDistance() <= 26 * d }
                            .minByOrNull { (it.pos - down.position).getDistance() }
                    }
                    // в режиме анимации сами слои не двигаются и не тянутся: только выбор, перемещение листа и запись
                    if (state.motionOn) spot = null
                    val grab = if (spot != null) spot.pos - down.position else Offset.Zero
                    val docDown = state.toDoc(down.position)
                    val tol = 6 * d / state.scale
                    val selecting = state.selectOn
                    val hit: Node? = if (spot == null && selecting)
                        state.nodes.lastOrNull { it.visible && !it.locked && it.contains(docDown.x, docDown.y, tol) }
                    else null

                    // 0 - ждём, 1 - перенос, 2 - ресайз, 3 - поворот, 4 - вьюпорт, 5 - долгое нажатие, 6 - масштаб группы
                    var mode = 0
                    var snapTargets: List<github.qwenz.vexel.data.Box>? = null
                    var total = Offset.Zero
                    var moved = false
                    var origNodes: List<Node> = state.nodes
                    var startBox = state.selectionBox()
                    var moveIds: Set<String> = emptySet()
                    var longFired = false
                    var sweepMoved = false
                    var mBase: Set<String> = emptySet()
                    var mStart = Offset.Zero
                    var longActed = false
                    var maxPointers = 1
                    var lastUptime = down.uptimeMillis
                    var panDist = 0f
                    var zoomDev = 0f

                    while (true) {
                        // пока палец стоит на месте, ждём долгое нажатие
                        val waitLong = state.holdSelect || gestures.isOn(Gesture.LONG_EMPTY) || gestures.isOn(Gesture.LONG_LAYER)
                        val ev = if (mode == 0 && !longFired && maxPointers < 2 && waitLong) {
                            val remaining = viewConfiguration.longPressTimeoutMillis - (lastUptime - down.uptimeMillis)
                            withTimeoutOrNull(remaining.coerceAtLeast(1L)) { awaitPointerEvent() }
                        } else awaitPointerEvent()
                        if (ev == null) {
                            longFired = true
                            val allowed = selecting && (state.holdSelect && (hit != null || spot == null) || (if (hit != null) gestures.isOn(Gesture.LONG_LAYER)
                            else spot == null && gestures.isOn(Gesture.LONG_EMPTY)))
                            if (allowed) {
                                longActed = true; mode = 5; moved = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (state.holdSelect) {
                                    // как в Grafika: удержание выделяет, дальше ведём пальцем
                                    if (hit != null) {
                                        if (hit.id !in state.selection) { if (state.multi || state.selection.isNotEmpty()) state.toggle(hit.id) else state.select(setOf(hit.id)) }
                                        mode = 7
                                    } else {
                                        mBase = if (state.multi) state.selection else emptySet()
                                        if (!state.multi) state.clearSelection()
                                        mStart = down.position + total; mode = 8
                                    }
                                } else if (hit != null) {
                                    if (hit.id !in state.selection) state.select(setOf(hit.id))
                                    currentOpenStyle(); currentGesture(Gesture.LONG_LAYER)
                                } else { currentLongEmpty(); currentGesture(Gesture.LONG_EMPTY) }
                            }
                            continue
                        }
                        val pressedCount = ev.changes.count { it.pressed }
                        if (pressedCount > maxPointers) maxPointers = pressedCount
                        lastUptime = ev.changes.maxOf { it.uptimeMillis }
                        if (pressedCount >= 2) {
                            if (mode != 4) { mode = 4; moved = true; state.guidesX = emptyList(); state.guidesY = emptyList() }
                            val zoom = ev.calculateZoom()
                            val pan = ev.calculatePan()
                            panDist += pan.getDistance(); zoomDev += abs(zoom - 1f)
                            val c = ev.calculateCentroid()
                            if (c != Offset.Unspecified) state.zoomAt(zoom, c)
                            state.pan += pan
                            ev.changes.forEach { it.consume() }
                            continue
                        }
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.first()
                        if (!ch.pressed) break
                        val delta = ch.position - ch.previousPosition
                        total += delta

                        if (mode == 0 && total.getDistance() > slop) {
                            when {
                                spot?.handle is Handle.Rotate && single != null -> { mode = 3; state.beginGesture(); origNodes = state.nodes }
                                spot != null && single != null -> { mode = 2; state.beginGesture(); origNodes = state.nodes }
                                spot?.handle is Handle.Group && multiSel != null -> {
                                    mode = 6; state.beginGesture(); origNodes = state.nodes
                                    startBox = boundsOf(multiSel); moveIds = multiSel.map { it.id }.toSet()
                                }
                                hit != null && !state.motionOn -> {
                                    if (hit.id !in state.selection) {
                                        if (state.multi) state.toggle(hit.id) else state.select(setOf(hit.id))
                                    }
                                    mode = 1; state.beginGesture(); currentGesture(Gesture.DRAG)
                                    origNodes = state.nodes; startBox = state.selectionBox(); moveIds = state.selection
                                }
                                else -> mode = 4
                            }
                            moved = true
                        }

                        when (mode) {
                            1 -> {
                                var dx = total.x / state.scale
                                var dy = total.y / state.scale
                                val box = startBox
                                if (state.smartGuides && state.snapKinds().any && box != null) {
                                    val targets = snapTargets ?: origNodes.filter { it.id !in moveIds && it.visible }.map { it.bounds() }
                                        .also { snapTargets = it }
                                    val r = snapMove(box.offset(dx, dy), targets, state.canvasBox(), 6 * d / state.scale, state.snapKinds())
                                    dx += r.dx; dy += r.dy
                                    state.guidesX = r.guidesX; state.guidesY = r.guidesY
                                }
                                val ids = moveIds
                                state.nodes = origNodes.map { if (it.id in ids) it.copy(x = it.x + dx, y = it.y + dy) else it }
                                state.touch(); ch.consume()
                            }
                            2 -> {
                                val orig = single!!
                                val h = spot!!.handle as Handle.Resize
                                var p = state.toDoc(ch.position + grab)
                                // прилипание тянущегося края к краям и центрам соседей и листа (для неповёрнутых слоёв)
                                if (state.smartGuides && state.snapKinds().any && kotlin.math.abs(orig.rotation) < 0.01f) {
                                    val others = snapTargets ?: origNodes.filter { it.id != orig.id && it.visible }.map { it.bounds() }.also { snapTargets = it }
                                    val kinds = state.snapKinds()
                                    val thr = 6 * d / state.scale
                                    var sx = p.x; var sy = p.y
                                    val gx = ArrayList<Float>(); val gy = ArrayList<Float>()
                                    if (h.sx != 0) {
                                        var bd = thr + 1f
                                        for (t in github.qwenz.vexel.data.snapLines(others, state.canvasBox(), kinds, true)) { val dd = kotlin.math.abs(t - p.x); if (dd < bd) { bd = dd; sx = t } }
                                        if (bd <= thr) gx += sx else sx = p.x
                                    }
                                    if (h.sy != 0) {
                                        var bd = thr + 1f
                                        for (t in github.qwenz.vexel.data.snapLines(others, state.canvasBox(), kinds, false)) { val dd = kotlin.math.abs(t - p.y); if (dd < bd) { bd = dd; sy = t } }
                                        if (bd <= thr) gy += sy else sy = p.y
                                    }
                                    p = Offset(sx, sy)
                                    state.guidesX = gx; state.guidesY = gy
                                }
                                // замок оси: ширина, высота или весь размер (тогда слой только двигается)
                                val hsx = if (orig.lockAxis == 1 || orig.lockAxis == 3) 0 else h.sx
                                val hsy = if (orig.lockAxis == 2 || orig.lockAxis == 3) 0 else h.sy
                                if (hsx == 0 && hsy == 0) ch.consume() else {
                                val box = orig.kind == NodeKind.TEXT && (orig.fixW || orig.fixH)
                                // у текста без рамки углы тоже тянут свободно (растяжение), если не включены пропорции слоя
                                val keep = hsx != 0 && hsy != 0 && orig.ratioLock
                                var res = resizeNode(orig, hsx, hsy, p.x, p.y, keep)
                                if (orig.kind == NodeKind.TEXT && (h.sx == 0 || h.sy == 0)) {
                                    // боковая ручка: включаем рамку по своей оси; растяжение переводим в размер шрифта, чтобы буквы не прыгали
                                    res = res.copy(
                                        fixW = orig.fixW || h.sx != 0, fixH = orig.fixH || h.sy != 0,
                                        fontSize = if (box) orig.fontSize else orig.fontSize * orig.tys,
                                        textTok = if (!box && orig.tys != 1f) 0f else orig.textTok,
                                        txs = 1f, tys = 1f,
                                    ).withTextSize()
                                } else if (orig.kind == NodeKind.TEXT) {
                                    if (box) res = res.withTextSize()   // рамка зафиксирована: тянем рамку, шрифт не трогаем
                                    else if (keep) res = res.copy(fontSize = (orig.fontSize * res.h / orig.h).coerceAtLeast(4f), textTok = 0f)   // пропорции: шрифт растёт
                                    else {
                                        // свободно: шрифт тот же, текст растягивается по осям
                                        val (nw, nh) = github.qwenz.vexel.data.TextMetrics.size(orig.text, orig.fontSize, orig.weight, orig.font)
                                        res = res.copy(txs = (res.w / nw).coerceIn(0.05f, 40f), tys = (res.h / nh).coerceIn(0.05f, 40f))
                                    }
                                }
                                state.nodes = origNodes.map { if (it.id == orig.id) res else it }
                                state.touch(); ch.consume()
                                }
                            }
                            3 -> {
                                val orig = single!!
                                val p = state.toDoc(ch.position)
                                val a = rotationFor(orig, p.x, p.y)
                                state.nodes = origNodes.map { if (it.id == orig.id) it.copy(rotation = a) else it }
                                state.touch(); ch.consume()
                            }
                            4 -> { state.pan += delta; ch.consume() }
                            7 -> {
                                if (total.getDistance() > slop) sweepMoved = true
                                val p = state.toDoc(ch.position)
                                val under = state.nodes.lastOrNull { it.visible && !it.locked && it.contains(p.x, p.y, tol) }
                                if (under != null && under.id !in state.selection) {
                                    state.toggle(under.id); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                ch.consume()
                            }
                            8 -> {
                                val cur = down.position + total
                                if (total.getDistance() > slop) sweepMoved = true
                                val rc = androidx.compose.ui.geometry.Rect(
                                    min(mStart.x, cur.x), min(mStart.y, cur.y), max(mStart.x, cur.x), max(mStart.y, cur.y))
                                state.marquee = rc
                                val a = state.toDoc(rc.topLeft); val b = state.toDoc(rc.bottomRight)
                                val ids = state.nodes.filter { n ->
                                    n.visible && !n.locked && !n.isMask && n.bounds().let { bx -> bx.r >= a.x && bx.l <= b.x && bx.b >= a.y && bx.t <= b.y }
                                }.map { it.id }.toSet()
                                state.select(mBase + ids)
                                ch.consume()
                            }
                            6 -> {
                                val box = startBox
                                val h = spot?.handle as? Handle.Group
                                if (box != null && h != null) {
                                    val p = state.toDoc(ch.position + grab)
                                    // якорь - противоположный угол рамки; масштаб равномерный, чтобы повёрнутые слои не перекашивало
                                    val ax = if (h.sx < 0) box.r else box.l
                                    val ay = if (h.sy < 0) box.b else box.t
                                    val bw = max(box.w, 1f); val bh = max(box.h, 1f)
                                    val k = max((p.x - ax) * h.sx / bw, (p.y - ay) * h.sy / bh).coerceAtLeast(16f / max(bw, bh))
                                    state.nodes = scaleNodes(origNodes, moveIds, ax, ay, k)
                                    state.touch(); ch.consume()
                                }
                            }
                        }
                    }

                    state.guidesX = emptyList(); state.guidesY = emptyList()
                    state.marquee = null
                    if (moved && (mode == 1 || mode == 2 || mode == 6)) state.endGesture()
                    // удержание без движения: прежнее поведение долгого нажатия
                    if (state.holdSelect && !sweepMoved && (mode == 7 || mode == 8)) {
                        if (mode == 8 && gestures.isOn(Gesture.LONG_EMPTY)) { currentLongEmpty(); currentGesture(Gesture.LONG_EMPTY) }
                    }

                    // быстрый тап несколькими пальцами: двумя - отменить, тремя - вернуть
                    if (maxPointers >= 2 && !longActed && total.getDistance() < slop && panDist < slop * 1.5f &&
                        zoomDev < 0.04f && lastUptime - down.uptimeMillis < 350
                    ) {
                        if (maxPointers >= 3) {
                            if (gestures.isOn(Gesture.REDO_TAP) && state.redoCount > 0) {
                                state.redo(); state.flashMessage(tr("flash_redo")); currentGesture(Gesture.REDO_TAP)
                            }
                        } else if (gestures.isOn(Gesture.UNDO_TAP) && state.undoCount > 0) {
                            state.undo(); state.flashMessage(tr("flash_undo")); currentGesture(Gesture.UNDO_TAP)
                        }
                    } else if (maxPointers >= 2 && zoomDev > 0.12f) currentGesture(Gesture.PINCH)
                    if (!moved) {
                        if (hit != null) {
                            val now = down.uptimeMillis
                            val isDouble0 = hit.id == lastTapId && now - lastTapTime < 350
                            // тап по уже выбранной группе/компоненту (или двойной тап) выбирает объект внутри неё
                            val drill = hit.levels.isNotEmpty() && !state.multi &&
                                (isDouble0 || (state.enteredGroup != null && state.enteredGroup in hit.levels) || hit.id in state.selection)
                            // несколько слоёв в одной точке: повторный тап рядом выбирает следующий слой ниже по порядку
                            val stack = state.nodes.filter { it.visible && !it.locked && it.contains(docDown.x, docDown.y, tol) }.asReversed()
                            val curSel = state.selection.singleOrNull()
                            val cycle = !drill && !state.multi && stack.size > 1 && curSel != null && stack.any { it.id == curSel } &&
                                now - lastCycleTime < 6000 && (down.position - lastCyclePos).getDistance() < 28 * d
                            val isDouble = isDouble0 && !cycle
                            if (state.multi) state.toggle(hit.id)
                            else if (cycle) {
                                val at = stack.indexOfFirst { it.id == curSel }
                                val next = stack[(at + 1) % stack.size]
                                state.select(setOf(next.id))
                                state.flashMessage(next.name + "  " + ((at + 1) % stack.size + 1) + "/" + stack.size)
                            }
                            else if (drill) state.selectInside(hit.id)
                            else state.select(setOf(hit.id))
                            lastCycleTime = now; lastCyclePos = down.position
                            currentGesture(Gesture.TAP)
                            if (isDouble && gestures.isOn(Gesture.DOUBLE_LAYER)) {
                                lastTapId = null
                                if (hit.kind == NodeKind.TEXT) currentEditText(hit.id) else currentOpenStyle()
                                currentGesture(Gesture.DOUBLE_LAYER)
                            } else { lastTapId = hit.id; lastTapTime = now }
                        } else if (spot == null && !state.motionOn &&
                            state.frameAt(docDown.x, docDown.y).let { it != null && it != state.activePage }
                        ) {
                            // тап по соседнему фрейму открывает его, по пунктирному - добавляет экран
                            state.activateFrame(state.frameAt(docDown.x, docDown.y)!!)
                            lastEmptyTime = 0L
                        } else if (spot == null) {
                            // двойной тап по пустому месту - вписать лист в экран
                            if (gestures.isOn(Gesture.DOUBLE_FIT) && down.uptimeMillis - lastEmptyTime < 350 &&
                                (down.position - lastEmptyPos).getDistance() < 48 * d
                            ) {
                                lastEmptyTime = 0L; state.fitted = false; currentGesture(Gesture.DOUBLE_FIT)
                            } else { lastEmptyTime = down.uptimeMillis; lastEmptyPos = down.position }
                            if (!state.multi) state.clearSelection()
                        }
                    }
                }
            },
    ) {
        val d = density
        drawRect(workspace)
        val s = state.scale
        val tl = state.toScreen(Offset.Zero)
        val aw = state.width * s
        val ah = state.height * s

        // соседние экраны лежат на том же холсте
        if (!state.play && !state.motionOn) drawFrames(state, d, primary, scheme.onSurfaceVariant)

        // тень и лист
        drawRoundRect(Color.Black.copy(alpha = 0.10f), tl + Offset(0f, 4 * d), Size(aw, ah), CornerRadius(4 * d))
        drawRoundRect(Color.Black.copy(alpha = 0.08f), tl + Offset(0f, 1 * d), Size(aw, ah), CornerRadius(2 * d))

        withTransform({
            translate(state.pan.x, state.pan.y)
            scale(s, s, Offset.Zero)
        }) {
            drawRect(Color(state.background), Offset.Zero, Size(state.width, state.height))
            if (state.showGrid) {
                var step = 8f
                if (step * s < 7 * d) step = 32f
                if (step * s >= 7 * d) {
                    val gp = gridCache.get(state.width, state.height, step)
                    drawPath(gp, gridColor.copy(alpha = 0.45f), style = Stroke(1f / s))
                }
            }
            val morphOf: (Node) -> List<Cubic>? = { n -> active[n.id]?.let { a -> a.morph.asCubics(a.progress.value) } ?: state.motionCubics(n) }
            val shownNodes = state.shownNodes().let { list -> if (looping) list.map { it.looped(loopTime) } else list }
            val backdrop = if (android.os.Build.VERSION.SDK_INT >= 31 && shownNodes.any { it.visible && it.wantsBackdrop() }) {
                LayerBackdrop(blurLayers, shownNodes, morphOf, Color(state.background), state.width, state.height, state.scale)
            } else null
            drawNodes(shownNodes, morphOf, backdrop)
            if (state.motionOn && !state.play && state.motionSlot() != null) drawMotionPath(state, d, primary, scheme.tertiary)
            state.playFx?.let { fx -> drawPlayFx(fx, state.playFxT, state.background, state.width, state.height) }
            // маска в документе не видна - в редакторе показываем её контур пунктиром (в экспорт он не попадает)
            for (n in state.nodes) if (!state.play && n.isMask && n.visible) {
                drawPath(
                    github.qwenz.vexel.render.rotatedOutline(n, if (n.kind == NodeKind.SHAPE) morphOf(n) else null), primary,
                    style = Stroke(1.5f * d / s, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f * d / s, 4f * d / s))),
                )
            }
        }
        drawRect(gridColor, tl, Size(aw, ah), style = Stroke(1f * d))

        if (state.penOn) drawPen(state, d, primary, surface)
        if (!state.play && !state.penOn) {
            drawGuides(state, guideColor, d)
            drawMarquee(state, guideColor, d)
            drawSelection(state, d, primary, surface)
        }
    }
}


/** Траектория открытого слота: путь по ключам X/Y и ромбики-ключи. Выбранный ключ крупнее. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMotionPath(state: EditorState, d: Float, color: Color, keyColor: Color) {
    val slot = state.motionSlot() ?: return
    val target = slot.target
    val base: Offset = (if (target.group) boundsOf(state.nodes.filter { it.group == target.ref })?.let { Offset(it.cx, it.cy) }
    else state.nodes.firstOrNull { it.id == target.ref }?.let { Offset(it.cx, it.cy) }) ?: return
    val doc = state.motionDoc()
    val hasXY = slot.tracks.any { (it.prop == Prop.X || it.prop == Prop.Y) && it.keys.isNotEmpty() }
    if (!hasXY) return
    val start = slot.start.toFloat()
    val steps = 48
    val path = Path()
    for (i in 0..steps) {
        val ms = start + slot.len * i / steps
        val p = base + Offset(doc.valueAt(target, Prop.X, ms), doc.valueAt(target, Prop.Y, ms))
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    drawPath(path, color.copy(alpha = 0.75f), style = Stroke(1.5f * d / state.scale))
    for (tr in slot.tracks) {
        if ((tr.prop != Prop.X && tr.prop != Prop.Y) || tr.keys.isEmpty()) continue
        tr.keys.forEachIndexed { i, k ->
            val ms = start + k.t
            val p = base + Offset(doc.valueAt(target, Prop.X, ms), doc.valueAt(target, Prop.Y, ms))
            val on = state.motionKey?.let { it.trackId == tr.id && it.index == i } == true
            val r = (if (on) 5f else 3f) * d / state.scale
            drawCircle(if (on) keyColor else color, r, p)
            drawCircle(Color.White, r * 0.4f, p)
        }
    }
}

/** Остальные экраны проекта фреймами слева и справа от открытого, подписи и пустой фрейм 'новый экран'. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFrames(state: EditorState, d: Float, active: Color, idle: Color) {
    val s = state.scale
    val pages = state.pages
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f * d }
    fun label(text: String, left: Float, top: Float, maxWidth: Float, color: Color) {
        if (maxWidth < 24f * d) return
        paint.color = color.toArgb()
        val n = paint.breakText(text, true, maxWidth, null)
        val shown = if (n < text.length) text.take((n - 1).coerceAtLeast(0)) + "\u2026" else text
        drawContext.canvas.nativeCanvas.drawText(shown, left, top - 8f * d, paint)
    }
    for (i in 0..pages.size) {
        val tl = state.toScreen(Offset(state.frameOffset(i), 0f))
        val w = state.width * s
        val h = state.height * s
        // за краем экрана не рисуем
        if (tl.x > size.width || tl.x + w < 0f || tl.y > size.height + 24f * d || tl.y + h < 0f) continue
        if (i == state.activePage) {
            // имя открытого экрана над фреймом - как подпись фрейма в Figma
            label(pages[i].name, tl.x, tl.y, w, active)
            continue
        }
        if (i == pages.size) {
            val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f * d, 6f * d))
            drawRoundRect(idle.copy(alpha = 0.6f), tl, Size(w, h), CornerRadius(12f * d), style = Stroke(1.5f * d, pathEffect = dash))
            val c = tl + Offset(w / 2f, h / 2f)
            val r = minOf(16f * d, w / 4f)
            drawLine(idle, c - Offset(r, 0f), c + Offset(r, 0f), 2f * d)
            drawLine(idle, c - Offset(0f, r), c + Offset(0f, r), 2f * d)
            continue
        }
        withTransform({
            translate(tl.x, tl.y)
            scale(s, s, Offset.Zero)
            clipRect(0f, 0f, state.width, state.height)
        }) {
            drawRect(Color(state.background), Offset.Zero, Size(state.width, state.height))
            drawNodes(pages[i].nodes)
        }
        drawRect(idle.copy(alpha = 0.4f), tl, Size(w, h), style = Stroke(1f * d))
        label(pages[i].name, tl.x, tl.y, w, idle)
    }
}

/** Жест в режиме 'Играть': слайдер тянется, переключатели срабатывают по тапу, остальное - перемещение и масштаб листа. */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.playGesture(
    state: EditorState, down: androidx.compose.ui.input.pointer.PointerInputChange,
) {
    val d = this.density
    val slop = viewConfiguration.touchSlop
    val doc = state.toDoc(down.position)
    state.recTouch = doc
    val w = github.qwenz.vexel.data.PlayMode.widgetAt(state.nodes, doc.x, doc.y, 8f * d / state.scale)
    val actionNode = github.qwenz.vexel.data.PlayMode.actionAt(state.nodes, doc.x, doc.y) { state.playShown(it) }
    if (w != null && (w.kind == "slider" || w.kind == "progress")) {
        state.playSlide(w.group, github.qwenz.vexel.data.PlayMode.scrubValue(w, doc.x, doc.y))
        down.consume()
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            val p = state.toDoc(ch.position)
            state.recTouch = p
            state.playSlide(w.group, github.qwenz.vexel.data.PlayMode.scrubValue(w, p.x, p.y))
            ch.consume()
        }
        state.recTouch = null
        return
    }
    var total = Offset.Zero
    var maxPointers = 1
    val glassW = w?.takeIf { it.kind == "press" && it.all.any { n -> n.liquid > 0.01f } }
    val glassBox = glassW?.let { github.qwenz.vexel.data.PlayMode.glassBounds(it) }
    val glassPick = w?.takeIf { github.qwenz.vexel.data.PlayMode.isGlassPick(it) }
    if (glassPick != null) { state.playPressT[glassPick.group] = 1f; state.playRelease -= glassPick.group }
    var scrubbed = false
    if (glassW != null) { state.playHold += glassW.group; state.playTarget[glassW.group] = 1f; state.playPullV.remove(glassW.group) }
    while (true) {
        val ev = awaitPointerEvent()
        val pressed = ev.changes.count { it.pressed }
        if (pressed > maxPointers) maxPointers = pressed
        if (pressed >= 2) {
            val zoom = ev.calculateZoom(); val pan = ev.calculatePan(); val c = ev.calculateCentroid()
            if (c != Offset.Unspecified) state.zoomAt(zoom, c)
            state.pan += pan
            ev.changes.forEach { it.consume() }
            continue
        }
        val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.first()
        if (!ch.pressed) break
        state.recTouch = state.toDoc(ch.position)
        val delta = ch.position - ch.previousPosition
        total += delta
        if (glassPick != null && total.getDistance() > slop) {
            github.qwenz.vexel.data.PlayMode.pickScrub(glassPick, state.toDoc(ch.position).x)?.let { state.playSlide(glassPick.group, it); scrubbed = true }
            ch.consume()
        }
        else if (w?.kind == "pick") { if (total.getDistance() > slop) ch.consume() }
        else if (glassW != null && glassBox != null) {
            // тяга - смещение пальца от точки нажатия (в единицах документа)
            val lim = 3f * maxOf(glassBox.w, glassBox.h)
            state.playPull[glassW.group] = (total.x / state.scale).coerceIn(-lim, lim) to (total.y / state.scale).coerceIn(-lim, lim)
            ch.consume()
        }
        else if (total.getDistance() > slop) { state.pan += delta; ch.consume() }
    }
    state.recTouch = null
    if (glassW != null && !state.playFreeze) { state.playHold -= glassW.group; state.playTarget[glassW.group] = 0f }
    if (glassPick != null) {
        val g = glassPick.group
        if (state.playFreeze) {
            // заморозка: индикатор остаётся там, где его оставил палец, с линзой
            if (scrubbed) state.playTarget[g] = state.playShown[g] ?: 0f
            state.playPressT[g] = 1f
        } else {
            if (scrubbed) state.playTarget[g] = Math.round(state.playShown[g] ?: 0f).toFloat()
            state.playRelease += g
        }
    }
    if (maxPointers == 1) {
        if (w != null) {
            if (total.getDistance() <= slop) state.playTap(w, doc.x, doc.y)
            else if (w.kind == "pick" && glassPick == null && kotlin.math.abs(total.x) > 40f * d && kotlin.math.abs(total.x) > kotlin.math.abs(total.y)) {
                state.playSwipe(w, if (total.x < 0f) 1 else -1)   // свайп влево - следующий пункт
            }
        }
        if (actionNode != null && total.getDistance() <= slop) state.playAction(actionNode)
    }
}

/** Жест пера: тап по пустому месту ставит точку, перетаскивание точки двигает её, тап по первой точке замыкает, остальное - сдвиг и масштаб листа. */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.penGesture(
    state: EditorState, down: androidx.compose.ui.input.pointer.PointerInputChange,
) {
    if (state.penFree) { freeGesture(state, down); return }
    val d = this.density
    val slop = viewConfiguration.touchSlop
    val near = state.penPts.indices.minByOrNull { (state.toScreen(state.penPts[it]) - down.position).getDistance() }
        ?.takeIf { (state.toScreen(state.penPts[it]) - down.position).getDistance() <= 26 * d } ?: -1
    val grab = if (near >= 0) state.toScreen(state.penPts[near]) - down.position else Offset.Zero
    var total = Offset.Zero
    var maxPointers = 1
    var dragging = false
    while (true) {
        val ev = awaitPointerEvent()
        val pressed = ev.changes.count { it.pressed }
        if (pressed > maxPointers) maxPointers = pressed
        if (pressed >= 2) {
            val zoom = ev.calculateZoom(); val pan = ev.calculatePan(); val c = ev.calculateCentroid()
            if (c != Offset.Unspecified) state.zoomAt(zoom, c)
            state.pan += pan
            ev.changes.forEach { it.consume() }
            continue
        }
        val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.first()
        if (!ch.pressed) break
        val delta = ch.position - ch.previousPosition
        total += delta
        if (total.getDistance() > slop) {
            dragging = true
            if (near >= 0) state.penPts[near] = state.toDoc(ch.position + grab) else state.pan += delta
            ch.consume()
        }
    }
    if (maxPointers == 1 && !dragging) {
        if (near == 0 && state.penPts.size >= 3) state.penClosed = true
        else if (near < 0) state.penPts.add(state.toDoc(down.position))
    }
}

/** Карандаш и ножницы-лассо: палец ведёт линию, на отпускании она становится слоем (или режет слой). Два пальца двигают лист. */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.freeGesture(
    state: EditorState, down: androidx.compose.ui.input.pointer.PointerInputChange,
) {
    val d = this.density
    state.penPts.clear()
    state.penPts.add(state.toDoc(down.position))
    var maxPointers = 1
    while (true) {
        val ev = awaitPointerEvent()
        val pressed = ev.changes.count { it.pressed }
        if (pressed > maxPointers) maxPointers = pressed
        if (pressed >= 2) {
            val zoom = ev.calculateZoom(); val pan = ev.calculatePan(); val c = ev.calculateCentroid()
            if (c != Offset.Unspecified) state.zoomAt(zoom, c)
            state.pan += pan
            ev.changes.forEach { it.consume() }
            continue
        }
        val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.first()
        if (!ch.pressed) break
        val last = state.toScreen(state.penPts.last())
        if ((ch.position - last).getDistance() >= 3f * d) state.penPts.add(state.toDoc(ch.position))
        ch.consume()
    }
    if (maxPointers == 1) finishFree(state) else state.penPts.clear()
}

/** Контур, который рисуется пером: линия, точки (первая крупнее) и заливка для замкнутого. */
private fun DrawScope.drawPen(state: EditorState, d: Float, primary: Color, surface: Color) {
    val pts = state.penPts.map { state.toScreen(it) }
    if (pts.isEmpty()) return
    val closed = state.penClosed && pts.size >= 3
    if (pts.size >= 2) {
        val path = penDocPath(pts, state.penSmooth, closed)
        if (closed) drawPath(path, primary.copy(alpha = 0.18f))
        drawPath(path, primary, style = Stroke(2.5f * d))
    }
    for ((i, p) in pts.withIndex()) {
        val r = (if (i == 0) 9f else 7f) * d
        drawCircle(surface, r + 2 * d, p)
        drawCircle(if (i == 0) primary else primary.copy(alpha = 0.85f), r, p)
    }
}

private fun DrawScope.drawGuides(state: EditorState, color: Color, d: Float) {
    val y0 = state.toScreen(Offset(0f, 0f)).y - 8 * d
    val y1 = state.toScreen(Offset(0f, state.height)).y + 8 * d
    val x0 = state.toScreen(Offset(0f, 0f)).x - 8 * d
    val x1 = state.toScreen(Offset(state.width, 0f)).x + 8 * d
    for (gx in state.guidesX) { val x = state.toScreen(Offset(gx, 0f)).x; drawLine(color, Offset(x, y0), Offset(x, y1), 1.5f * d) }
    for (gy in state.guidesY) { val y = state.toScreen(Offset(0f, gy)).y; drawLine(color, Offset(x0, y), Offset(x1, y), 1.5f * d) }
}

private fun DrawScope.drawSelection(state: EditorState, d: Float, primary: Color, surface: Color) {
    // в режиме анимации рамка идёт за слоем в его текущем кадре и без ручек
    val moving = state.motionOn && !state.play
    val sel = (if (moving) state.shownNodes().filter { it.id in state.selection } else state.selectedNodes()).filter { it.visible }
    if (sel.isEmpty()) return
    fun outline(n: Node): Path {
        val c = n.corners()
        val p = Path()
        for (i in 0 until 4) {
            val o = state.toScreen(Offset(c[i * 2], c[i * 2 + 1]))
            if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y)
        }
        p.close(); return p
    }
    if (moving) {
        val color = if (state.motionRec != 0) Color(0xFFE5484D) else primary
        for (n in sel) drawPath(outline(n), color, style = Stroke(2f * d))
    } else if (sel.size == 1 && !sel[0].locked) {
        val n = sel[0]
        drawPath(outline(n), primary, style = Stroke(2f * d))
        val all = spots(state, n, d)
        val rot = all.first { it.handle is Handle.Rotate }
        val topMid = state.toScreen(Offset(n.cx, n.cy) + Offset(rotate(0f, -n.h / 2f, n.rotation).first, rotate(0f, -n.h / 2f, n.rotation).second))
        drawLine(primary, topMid, rot.pos, 2f * d)
        for (sp in all) {
            when (val h = sp.handle) {
                is Handle.Rotate -> {
                    drawCircle(surface, 10 * d, sp.pos)
                    drawCircle(primary, 10 * d, sp.pos, style = Stroke(2f * d))
                    drawCircle(primary, 3 * d, sp.pos)
                }
                is Handle.Group -> {}
                is Handle.Resize -> {
                    if (h.sx != 0 && h.sy != 0) {
                        val tlp = sp.pos - Offset(7 * d, 7 * d)
                        drawRoundRect(surface, tlp, Size(14 * d, 14 * d), CornerRadius(5 * d))
                        drawRoundRect(primary, tlp, Size(14 * d, 14 * d), CornerRadius(5 * d), style = Stroke(2f * d))
                    } else {
                        rotate(n.rotation + if (h.sx == 0) 0f else 90f, pivot = sp.pos) {
                            val tlp = sp.pos - Offset(10 * d, 4 * d)
                            drawRoundRect(surface, tlp, Size(20 * d, 8 * d), CornerRadius(4 * d))
                            drawRoundRect(primary, tlp, Size(20 * d, 8 * d), CornerRadius(4 * d), style = Stroke(2f * d))
                        }
                    }
                }
            }
        }
    } else {
        for (n in sel) drawPath(outline(n), primary.copy(alpha = 0.7f), style = Stroke(1.5f * d))
        val box = state.selectionBox() ?: return
        val a = state.toScreen(Offset(box.l, box.t)); val b = state.toScreen(Offset(box.r, box.b))
        drawRect(
            primary, a, Size(b.x - a.x, b.y - a.y),
            style = Stroke(2f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10 * d, 8 * d))),
        )
        val live = sel.filter { !it.locked }
        if (live.size >= 2) {
            boundsOf(live)?.let { gb ->
                for (sp in groupSpots(state, gb)) {
                    val tlp = sp.pos - Offset(7 * d, 7 * d)
                    drawRoundRect(surface, tlp, Size(14 * d, 14 * d), CornerRadius(5 * d))
                    drawRoundRect(primary, tlp, Size(14 * d, 14 * d), CornerRadius(5 * d), style = Stroke(2f * d))
                }
            }
        }
    }
}

/** Сетка листа одним контуром (а не сотней drawLine); пересобирается только при смене размера или шага. */
private class GridPathCache {
    private var w = -1f; private var h = -1f; private var step = -1f
    private val path = Path()
    fun get(width: Float, height: Float, st: Float): Path {
        if (width != w || height != h || st != step) {
            w = width; h = height; step = st
            path.reset()
            var x = 0f
            while (x <= width) { path.moveTo(x, 0f); path.lineTo(x, height); x += st }
            var y = 0f
            while (y <= height) { path.moveTo(0f, y); path.lineTo(width, y); y += st }
        }
        return path
    }
}

/** Шаг анимаций режима 'Играть', с. */
private const val SIM_STEP = 1f / 30f

private fun DrawScope.drawMarquee(state: EditorState, color: Color, d: Float) {
    val r = state.marquee ?: return
    drawRect(color.copy(alpha = 0.14f), r.topLeft, r.size)
    drawRect(color, r.topLeft, r.size, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * d))
}

/**
 * Запись анимации жестом. По кадрам: один палец двигает слой, два меняют размер и поворот - в момент курсора встают ключи.
 * Вживую: пока палец ведёт, идёт время и записывается путь.
 */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.recordGesture(state: EditorState, down: androidx.compose.ui.input.pointer.PointerInputChange) {
    val slot = state.motionSlot() ?: return
    down.consume()
    state.motionPlaying = false
    val live = state.motionRec == 2
    val doc = state.motionDoc()
    val t = state.motionTime
    val x0 = doc.valueAt(slot.target, Prop.X, t)
    val y0 = doc.valueAt(slot.target, Prop.Y, t)
    val sc0 = doc.valueAt(slot.target, Prop.SCALE, t)
    val rot0 = doc.valueAt(slot.target, Prop.ROTATION, t)
    if (live) state.liveBegin()
    var move = Offset.Zero
    var zoom = 1f
    var turn = 0f
    var moved = false
    var two = false
    val tag = "rec:" + down.uptimeMillis
    try {
        while (true) {
            val ev = awaitPointerEvent()
            if (ev.changes.none { it.pressed }) break
            val pan = ev.calculatePan()
            move += pan
            if (ev.changes.count { it.pressed } >= 2 && !live) {
                two = true
                zoom *= ev.calculateZoom()
                turn += ev.calculateRotation()
            }
            ev.changes.forEach { it.consume() }
            if (!moved && (move.getDistance() > viewConfiguration.touchSlop || two)) moved = true
            if (live) state.liveMove(move.x / state.scale, move.y / state.scale)
            else if (moved) {
                val values = LinkedHashMap<Prop, Float>()
                values[Prop.X] = x0 + move.x / state.scale
                values[Prop.Y] = y0 + move.y / state.scale
                if (two) {
                    values[Prop.SCALE] = (sc0 * zoom).coerceIn(0.02f, 20f)
                    values[Prop.ROTATION] = rot0 + turn
                }
                state.record(values, tag)
            }
        }
    } finally {
        if (live) state.liveEnd()
    }
}
