package github.qwenz.vexel.data

import kotlin.math.min

/**
 * Анимация между экранами проекта: слои с одним id (или стоящие на том же месте списка и того же вида) плавно переходят
 * из положения и вида на одном экране в положение и вид на другом; остальные появляются или исчезают.
 */
object AnimTween {
    fun ease(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) 4f * x * x * x else 1f - Math.pow((-2.0 * x + 2.0), 3.0).toFloat() / 2f
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    fun lerpColor(a: Int, b: Int, t: Float): Int {
        val aa = a ushr 24; val ba = b ushr 24
        // у полностью прозрачного цвет берём от второго, чтобы не было грязного перехода через чёрный
        val ca = if (aa == 0) b else a
        val cb = if (ba == 0) a else b
        fun ch(shift: Int) = lerp(((ca ushr shift) and 255).toFloat(), ((cb ushr shift) and 255).toFloat(), t).toInt().coerceIn(0, 255)
        val al = lerp(aa.toFloat(), ba.toFloat(), t).toInt().coerceIn(0, 255)
        return (al shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Один слой между состояниями [a] и [b]: числа и цвета плавно, текст, контур, картинка - переключаются на середине. */
    fun blend(a: Node, b: Node, t: Float): Node {
        val base = if (t < 0.5f) a else b
        val ra = a.radii(); val rb = b.radii()
        val perCorner = a.hasCorners || b.hasCorners
        val oa = if (a.visible) a.opacity else 0f
        val ob = if (b.visible) b.opacity else 0f
        return base.copy(
            x = lerp(a.x, b.x, t), y = lerp(a.y, b.y, t), w = lerp(a.w, b.w, t), h = lerp(a.h, b.h, t),
            rotation = lerp(a.rotation, b.rotation, t),
            opacity = lerp(oa, ob, t), visible = a.visible || b.visible,
            fill = lerpColor(a.fill, b.fill, t), fill2 = lerpColor(a.fill2, b.fill2, t),
            stroke = lerpColor(a.stroke, b.stroke, t), strokeWidth = lerp(a.strokeWidth, b.strokeWidth, t),
            corner = lerp(a.corner, b.corner, t),
            cTL = if (perCorner) lerp(ra[0], rb[0], t) else -1f, cTR = if (perCorner) lerp(ra[1], rb[1], t) else -1f,
            cBR = if (perCorner) lerp(ra[2], rb[2], t) else -1f, cBL = if (perCorner) lerp(ra[3], rb[3], t) else -1f,
            fontSize = lerp(a.fontSize, b.fontSize, t),
            blur = lerp(a.blur, b.blur, t), softBlur = lerp(a.softBlur, b.softBlur, t),
            liquid = lerp(a.liquid, b.liquid, t), lqDepth = lerp(a.lqDepth, b.lqDepth, t), lqPower = lerp(a.lqPower, b.lqPower, t), lqHl = lerp(a.lqHl, b.lqHl, t),
            gradAngle = lerp(a.gradAngle, b.gradAngle, t),
            shadowBlur = lerp(a.shadowBlur, b.shadowBlur, t), shadowDx = lerp(a.shadowDx, b.shadowDx, t), shadowDy = lerp(a.shadowDy, b.shadowDy, t),
            shadowColor = lerpColor(a.shadowColor, b.shadowColor, t),
        ).let { if (it.kind == NodeKind.TEXT && a.kind == NodeKind.TEXT && b.kind == NodeKind.TEXT) it.withTextSize() else it }
    }

    /** Слои кадра на доле [t] (0..1, уже с плавностью) перехода от списка [a] к списку [b]. */
    fun frame(a: List<Node>, b: List<Node>, t: Float): List<Node> {
        val pair = HashMap<Int, Int>()          // индекс в b -> индекс в a
        val used = HashSet<Int>()
        val byId = HashMap<String, Int>()
        for ((i, n) in a.withIndex()) byId.putIfAbsent(n.id, i)
        for ((j, n) in b.withIndex()) {
            val i = byId[n.id] ?: continue
            if (used.add(i)) pair[j] = i
        }
        // экран продублирован со сменой id: слои стоят на тех же местах
        if (a.size == b.size) for (j in b.indices) if (j !in pair && j !in used && a[j].kind == b[j].kind) { pair[j] = j; used += j }
        val out = ArrayList<Node>(b.size + 4)
        for ((j, nb) in b.withIndex()) {
            val i = pair[j]
            out += if (i != null) blend(a[i], nb, t) else nb.copy(opacity = nb.opacity * t)
        }
        for ((i, na) in a.withIndex()) if (i !in used) out.add(min(i, out.size), na.copy(opacity = na.opacity * (1f - t)))
        return out
    }
}
