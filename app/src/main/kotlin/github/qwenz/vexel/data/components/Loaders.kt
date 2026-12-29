package github.qwenz.vexel.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Индикаторы загрузки из обычных слоёв с зацикленной анимацией ([Node.loop]): крутятся и пульсируют прямо на листе,
 * а каждый кружок и штрих можно перекрасить и изменить, как любой слой.
 */
object Loaders {
    private const val SPIN = 1
    private const val PULSE = 2
    private const val JUMP = 3
    private const val FADE = 4
    private const val GROW = 5

    private fun dot(t: Tone, g: String, x: Float, y: Float, d: Float, tok: Int = Tok.PRIMARY) =
        Components.oval(t, "dot", g, x, y, d, d, tok)

    private fun bar(t: Tone, g: String, x: Float, y: Float, w: Float, h: Float, tok: Int = Tok.PRIMARY) =
        Components.rect(t, "bar", g, x, y, w, h, 9999f, tok)

    /** Дуга окружности в единичном квадрате: от [from] градусов на [sweep] градусов кубическими кривыми. */
    internal fun arcPath(from: Float, sweep: Float, r: Float = 0.5f): String {
        val parts = kotlin.math.ceil(sweep / 90f).toInt().coerceAtLeast(1)
        val step = sweep / parts
        val k = (4.0 / 3.0 * kotlin.math.tan(step * PI / 180.0 / 4.0)).toFloat()
        fun rad(deg: Float) = (deg * PI / 180.0).toFloat()
        fun px(a: Float) = 0.5f + r * cos(rad(a))
        fun py(a: Float) = 0.5f + r * sin(rad(a))
        val sb = StringBuilder("M ${px(from)} ${py(from)}")
        for (i in 0 until parts) {
            val a = from + i * step; val b = a + step
            sb.append(" C ${px(a) - k * r * sin(rad(a))} ${py(a) + k * r * cos(rad(a))}")
            sb.append(" ${px(b) + k * r * sin(rad(b))} ${py(b) - k * r * cos(rad(b))}")
            sb.append(" ${px(b)} ${py(b)}")
        }
        return sb.toString()
    }

    private fun arc(t: Tone, g: String, x: Float, y: Float, d: Float, from: Float, sweep: Float, tok: Int, width: Float) = Node(
        newId(), NodeKind.PATH, "arc", x, y, d, d, fill = 0, stroke = t.color(tok), strokeWidth = width, strokeToken = tok,
        cap = 1, path = arcPath(from, sweep), group = g,
    )

    val list: List<ComponentDef> = listOf(
        ComponentDef("loader-ios", "iOS spinner", 48f, 48f) { ox, oy, g, t ->
            (0 until 8).map { i ->
                val a = i * 45f
                val r = 15f
                val cx = ox + 24f + r * cos((a * PI / 180.0).toFloat())
                val cy = oy + 24f + r * sin((a * PI / 180.0).toFloat())
                bar(t, g, cx - 7f, cy - 2.5f, 14f, 5f, Tok.ON_SURFACE_VARIANT).copy(rotation = a, loop = FADE, loopMs = 800, loopPhase = i / 8f)
            }
        },
        ComponentDef("loader-ring", "Ring spinner", 48f, 48f) { ox, oy, g, t ->
            listOf(
                arc(t, g, ox + 4f, oy + 4f, 40f, 0f, 360f, Tok.SECONDARY_CONTAINER, 5f),
                arc(t, g, ox + 4f, oy + 4f, 40f, -90f, 100f, Tok.PRIMARY, 5f).copy(loop = SPIN, loopMs = 900),
            )
        },
        ComponentDef("loader-arcs", "Double arc", 48f, 48f) { ox, oy, g, t ->
            listOf(
                arc(t, g, ox + 4f, oy + 4f, 40f, 0f, 240f, Tok.PRIMARY, 4f).copy(loop = SPIN, loopMs = 1200),
                arc(t, g, ox + 13f, oy + 13f, 22f, 180f, 200f, Tok.TERTIARY, 4f).copy(loop = SPIN, loopMs = 700),
            )
        },
        ComponentDef("loader-dots", "Bouncing dots", 64f, 32f) { ox, oy, g, t ->
            (0 until 3).map { i -> dot(t, g, ox + 4f + i * 22f, oy + 16f, 12f).copy(loop = JUMP, loopMs = 900, loopPhase = i * 0.15f) }
        },
        ComponentDef("loader-pulse-dots", "Pulsing dots", 64f, 24f) { ox, oy, g, t ->
            (0 until 3).map { i -> dot(t, g, ox + 6f + i * 20f, oy + 6f, 12f).copy(loop = PULSE, loopMs = 900, loopPhase = i * 0.2f) }
        },
        ComponentDef("loader-bars", "Sound bars", 48f, 40f) { ox, oy, g, t ->
            (0 until 5).map { i -> bar(t, g, ox + 4f + i * 9f, oy + 4f, 5f, 32f).copy(loop = GROW, loopMs = 1000, loopPhase = i * 0.12f) }
        },
        ComponentDef("loader-orbit", "Orbit", 48f, 48f) { ox, oy, g, t ->
            listOf(dot(t, g, ox + 16f, oy + 16f, 16f, Tok.PRIMARY_CONTAINER).copy(loop = PULSE, loopMs = 1400)) +
                (0 until 2).map { i ->
                    Node(
                        newId(), NodeKind.PATH, "satellite", ox + 2f, oy + 2f, 44f, 44f, fill = t.color(Tok.PRIMARY), fillToken = Tok.PRIMARY,
                        path = circleAt(0.5f, 0.09f, 0.09f), group = g, rotation = i * 180f, loop = SPIN, loopMs = 1400,
                    )
                }
        },
        ComponentDef("loader-wave", "Wave", 88f, 24f) { ox, oy, g, t ->
            (0 until 6).map { i -> dot(t, g, ox + 4f + i * 14f, oy + 12f, 9f).copy(loop = JUMP, loopMs = 1200, loopPhase = i * 0.1f) }
        },
        ComponentDef("skeleton", "Skeleton", 280f, 72f) { ox, oy, g, t ->
            listOf(
                dot(t, g, ox, oy + 8f, 56f, Tok.SURFACE_HIGHEST),
                bar(t, g, ox + 72f, oy + 14f, 180f, 14f, Tok.SURFACE_HIGHEST),
                bar(t, g, ox + 72f, oy + 40f, 120f, 14f, Tok.SURFACE_HIGHEST),
            ).mapIndexed { i, n -> n.copy(loop = FADE, loopMs = 1300, loopPhase = i * 0.12f) }
        },
    )

    /** Маленький круг с центром (cx, cy) внутри единичного квадрата. */
    private fun circleAt(cx: Float, cy: Float, r: Float): String {
        val k = 0.5523f * r
        return "M ${cx + r} $cy C ${cx + r} ${cy + k} ${cx + k} ${cy + r} $cx ${cy + r} C ${cx - k} ${cy + r} ${cx - r} ${cy + k} ${cx - r} $cy " +
            "C ${cx - r} ${cy - k} ${cx - k} ${cy - r} $cx ${cy - r} C ${cx + k} ${cy - r} ${cx + r} ${cy - k} ${cx + r} $cy Z"
    }
}
