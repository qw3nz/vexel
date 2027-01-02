package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.anim.AnimTemplate
import github.qwenz.vexel.anim.AnimTemplates
import github.qwenz.vexel.anim.CurvePresets
import github.qwenz.vexel.anim.Key
import github.qwenz.vexel.anim.MotionSlot
import github.qwenz.vexel.anim.Orbit
import github.qwenz.vexel.anim.Prop
import github.qwenz.vexel.anim.Track
import github.qwenz.vexel.anim.shapeNow
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.shapes.ShapeLibrary

internal const val ORBIT_KIND = "orbit-group"

/** Открытый слот цели, а если его нет - новый пустой. null, когда слой не выбран. */
private fun ensureSlot(state: EditorState): MotionSlot? {
    val target = state.motionTarget ?: return null
    state.motionSlot()?.takeIf { it.target == target }?.let { return it }
    state.createSlot(target)
    return state.motionSlot()
}

private fun playSlot(state: EditorState) {
    val s = state.motionSlot() ?: return
    state.motionPlaying = false
    state.motionSeek(s.start.toFloat())
    state.motionPlaying = true
}

/** Шаблон из каталога заполняет слот: прежнее содержимое заменяется (вернуть можно отменой). */
internal fun applyTemplateToSlot(state: EditorState, tpl: AnimTemplate): Boolean {
    val slot = ensureSlot(state) ?: return false
    val node = state.motionDoc().nodeOf(slot.target)
    val tracks = tpl.build(slot.target, node, 0, tpl.defaultMs)
    state.updateSlot(slot.id) { it.filled(tpl.id, tracks) }
    playSlot(state)
    return true
}

/** Каскад: один шаблон раскладывается по всем выделенным слоям с задержкой [staggerMs] между ними. */
internal fun applyTemplateCascade(state: EditorState, tpl: AnimTemplate, staggerMs: Int = 80): Int {
    val sel = state.selection.toList()
    if (sel.size < 2) return 0
    val base = state.motionSlot()?.start ?: state.motionTime.toInt()
    val doc = state.motionDoc()
    val targets = sel.map { github.qwenz.vexel.anim.Target(false, it) }.filter { doc.nodeOf(it) != null }
    if (targets.isEmpty()) return 0
    val added = targets.mapIndexed { i, target ->
        val tracks = tpl.build(target, doc.nodeOf(target), 0, tpl.defaultMs)
        MotionSlot(newId(), target, start = (base + i * staggerMs).coerceAtMost((MotionSlot.MAX_TIME - tpl.defaultMs).coerceAtLeast(0))).filled(tpl.id, tracks)
    }
    state.editSlots { all -> all.filter { it.target !in targets } + added }
    state.openSlot(null)
    state.motionSeek(base.toFloat()); state.motionPlaying = true
    return targets.size
}

/** Орбита: по слоту на каждый летающий слой. */
internal fun applyOrbitToSlots(state: EditorState): Boolean {
    val open = state.motionSlot()
    val start = open?.start ?: state.motionTime.toInt()
    val tracks = Orbit.tracks(state.motionDoc(), state.selection.toList(), 0) ?: return false
    val slots = tracks.groupBy { it.target }.map { (target, list) -> MotionSlot(newId(), target, start = start).filled(ORBIT_KIND, list) }
    state.editSlots { all -> all.filter { open == null || it.id != open.id || !it.isEmpty } + slots }
    state.openSlot(null)
    state.motionSeek(start.toFloat()); state.motionPlaying = true
    return true
}

private fun setShapeTrack(state: EditorState, slot: MotionSlot, keys: List<Key>) {
    val track = Track(newId(), slot.target, Prop.SHAPE, keys)
    val end = keys.last().t
    state.updateSlot(slot.id) {
        val others = it.tracks.filter { t -> t.prop != Prop.SHAPE }
        it.copy(kind = if (others.isEmpty()) "morph" else it.kind, len = if (others.isEmpty()) end.coerceAtLeast(MotionSlot.MIN_LEN) else maxOf(it.len, end), tracks = others + track)
    }
    playSlot(state)
}

/** Фигура на начало слота (с учётом предыдущих слотов), если выбранный слой - фигура. */
private fun shapeSlot(state: EditorState): Pair<MotionSlot, String>? {
    val target = state.motionTarget ?: return null
    if (state.motionDoc().nodeOf(target)?.kind != NodeKind.SHAPE) return null
    val slot = ensureSlot(state) ?: return null
    val before = state.motion.copy(slots = state.motion.slots.filter { it.id != slot.id })
    val doc = state.motionDoc().copy(tracks = before.tracks)
    return slot to doc.shapeNow(target, slot.start.toFloat())
}

/** Превращает выбранную фигуру в [to] за [ms]; false, если выбрана не фигура. */
internal fun morphSelectedTo(state: EditorState, to: String, ms: Int): Boolean {
    val (slot, from) = shapeSlot(state) ?: return false
    if (from == to) return false
    setShapeTrack(state, slot, listOf(Key(0, shape = from, curve = CurvePresets.Emphasized), Key(ms, shape = to, curve = CurvePresets.Emphasized)))
    return true
}

/** Морфинг-цикл: фигура по очереди перетекает через набор фигур и возвращается в исходную. */
internal fun morphCycleSelected(state: EditorState, stepMs: Int): Boolean {
    val (slot, from) = shapeSlot(state) ?: return false
    val order = ShapeLibrary.loaderOrder.filter { ShapeLibrary.get(it) != null && it != from }
    val shapes = listOf(from) + order + from
    setShapeTrack(state, slot, shapes.mapIndexed { i, id -> Key(i * stepMs, shape = id, curve = CurvePresets.Emphasized) })
    return true
}

internal fun kindLabel(kind: String): String = when (kind) {
    "" -> ""
    "morph" -> trOr("blk_morph", "Морфинг")
    ORBIT_KIND -> trOr("tpl_orbit", "Орбита")
    else -> trOr("tpl_$kind", AnimTemplates.list.firstOrNull { it.id == kind }?.name ?: kind)
}

/** Название слота: своё, иначе по шаблону, иначе номер по порядку создания у этого слоя. */
internal fun slotLabel(state: EditorState, slot: MotionSlot): String =
    slot.name.ifBlank { kindLabel(slot.kind) }.ifBlank {
        trOr("slot_n", "Слот") + " " + (state.motion.slots.filter { it.target == slot.target }.indexOfFirst { it.id == slot.id } + 1)
    }
