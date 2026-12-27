package github.qwenz.vexel.data

import kotlin.math.abs

data class SnapResult(val dx: Float, val dy: Float, val guidesX: List<Float>, val guidesY: List<Float>)

/** Что считается линией прилипания: края и центр листа, края и центры других слоёв (каждое включается отдельно). */
data class SnapKinds(val sheetEdges: Boolean = true, val sheetCenter: Boolean = true, val objEdges: Boolean = true, val objCenters: Boolean = true) {
    val any: Boolean get() = sheetEdges || sheetCenter || objEdges || objCenters
}

/** Линии по оси X (l, cx, r) или Y (t, cy, b) для заданных целей и листа с учётом [k]. */
fun snapLines(targets: List<Box>, canvas: Box, k: SnapKinds, vertical: Boolean): List<Float> {
    val out = ArrayList<Float>()
    fun add(b: Box, edges: Boolean, center: Boolean) {
        if (vertical) { if (edges) { out += b.l; out += b.r }; if (center) out += b.cx }
        else { if (edges) { out += b.t; out += b.b }; if (center) out += b.cy }
    }
    for (b in targets) add(b, k.objEdges, k.objCenters)
    add(canvas, k.sheetEdges, k.sheetCenter)
    return out
}

/** Умные направляющие: прилипание краёв/центра к краям/центрам соседей и холста. */
fun snapMove(moving: Box, targets: List<Box>, canvas: Box, threshold: Float, kinds: SnapKinds = SnapKinds()): SnapResult {
    val tx = snapLines(targets, canvas, kinds, true)
    val ty = snapLines(targets, canvas, kinds, false)
    fun best(m: List<Float>, t: List<Float>): Float {
        var bestD = Float.MAX_VALUE; var res = 0f
        for (a in m) for (c in t) { val d = c - a; if (abs(d) < abs(bestD)) { bestD = d; res = d } }
        return if (abs(bestD) <= threshold) res else 0f
    }
    val dx = best(listOf(moving.l, moving.cx, moving.r), tx)
    val dy = best(listOf(moving.t, moving.cy, moving.b), ty)
    val m = moving.offset(dx, dy)
    val gx = tx.filter { t -> listOf(m.l, m.cx, m.r).any { abs(it - t) < 0.5f } }.distinct()
    val gy = ty.filter { t -> listOf(m.t, m.cy, m.b).any { abs(it - t) < 0.5f } }.distinct()
    return SnapResult(dx, dy, gx, gy)
}
