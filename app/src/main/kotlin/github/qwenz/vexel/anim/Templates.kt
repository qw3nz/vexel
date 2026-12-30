package github.qwenz.vexel.anim

import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.newId

/**
 * Шаблон анимации: набор дорожек для выбранной цели, начиная с момента [start].
 * [node] - слой (null для группы), нужен там, где шаблон зависит от слоя (фигура, скругление).
 */
class AnimTemplate(
    val id: String,
    val name: String,
    val defaultMs: Int,
    val applies: (Node?) -> Boolean = { true },
    val build: (target: Target, node: Node?, start: Int, dur: Int) -> List<Track>,
)

object AnimTemplates {
    private fun k(t: Int, v: Float, c: Curve = CurvePresets.Standard) = Key(t, v = v, curve = c)
    private fun tr(target: Target, prop: Prop, vararg keys: Key) = Track(newId(), target, prop, keys.toList())

    /** Дорожка с равномерно расставленными по [d] значениями. */
    private fun seq(target: Target, prop: Prop, s: Int, d: Int, vals: FloatArray, c: Curve = CurvePresets.Standard) =
        Track(newId(), target, prop, vals.mapIndexed { i, v -> k(s + d * i / (vals.size - 1), v, c) })

    /** Категории шаблонов в порядке показа. */
    val categories = listOf("3d", "enter", "exit", "attention", "loop", "ui", "shape")

    private val cats = Templates3D.cats + TemplatesMore.cats + mapOf(
        "emerge" to "enter", "fade-in" to "enter", "slide-up" to "enter", "slide-left" to "enter", "pop-in" to "enter",
        "bounce-in" to "enter", "slide-right" to "enter", "slide-down" to "enter", "zoom-in" to "enter", "rotate-in" to "enter",
        "fade-out" to "exit", "pop-out" to "exit", "slide-out-down" to "exit", "slide-out-right" to "exit", "zoom-out" to "exit",
        "pulse" to "attention", "wiggle" to "attention", "shake" to "attention", "heartbeat" to "attention", "jelly" to "attention",
        "swing" to "attention", "tada" to "attention", "hop" to "attention",
        "spin" to "loop", "float" to "loop", "breathe" to "loop", "sway" to "loop",
        "drop-in" to "enter", "blur-in" to "enter", "grow-x" to "enter", "grow-y" to "enter", "unfold" to "enter", "twist-in" to "enter", "bounce-left" to "enter",
        "blur-out" to "exit", "shrink-fade" to "exit", "fall" to "exit", "swipe-away" to "exit",
        "rubber-band" to "attention", "flash" to "attention", "nudge" to "attention", "bounce" to "attention", "ping" to "attention", "wobble" to "attention", "headshake" to "attention",
        "fade-pulse" to "loop", "orbit" to "loop", "rock" to "loop", "bob" to "loop", "blink" to "loop",
        "press-release" to "ui", "toast" to "ui", "notification" to "ui", "badge-pop" to "ui", "like" to "ui", "refresh" to "ui", "card-lift" to "ui", "skeleton" to "ui",
        "press" to "shape", "morph" to "shape", "squash" to "shape", "corner-pop" to "shape", "flip" to "shape",
    )

    fun categoryOf(id: String): String = cats[id] ?: "attention"

    val list: List<AnimTemplate> = listOf(
        AnimTemplate("emerge", "Emerge", 700) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 0.8f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.Y, k(s, 40f, CurvePresets.SpatialDefault), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d * 3 / 10, 1f)),
            )
        },
        AnimTemplate("fade-in", "Fade in", 500) { g, _, s, d ->
            listOf(tr(g, Prop.OPACITY, k(s, 0f), k(s + d, 1f)))
        },
        AnimTemplate("fade-out", "Fade out", 400) { g, _, s, d ->
            listOf(tr(g, Prop.OPACITY, k(s, 1f, CurvePresets.EmphasizedAccelerate), k(s + d, 0f)))
        },
        AnimTemplate("slide-up", "Slide up", 600) { g, _, s, d ->
            listOf(
                tr(g, Prop.Y, k(s, 80f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f), k(s + d / 2, 1f)),
            )
        },
        AnimTemplate("slide-left", "Slide from left", 600) { g, _, s, d ->
            listOf(
                tr(g, Prop.X, k(s, -140f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f), k(s + d / 2, 1f)),
            )
        },
        AnimTemplate("pop-in", "Pop in", 700) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 0f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d / 4, 1f)),
            )
        },
        AnimTemplate("bounce-in", "Bounce in", 900) { g, _, s, d ->
            listOf(
                tr(g, Prop.Y, k(s, -260f, Curve.Bounce(3, 0.5f)), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f), k(s + d / 6, 1f)),
            )
        },
        AnimTemplate("spin", "Spin", 1000) { g, _, s, d ->
            listOf(tr(g, Prop.ROTATION, k(s, 0f, CurvePresets.Emphasized), k(s + d, 360f)))
        },
        AnimTemplate("pulse", "Pulse", 800) { g, _, s, d ->
            listOf(tr(g, Prop.SCALE, k(s, 1f), k(s + d / 2, 1.15f), k(s + d, 1f)))
        },
        AnimTemplate("press", "Press", 600, applies = { true }) { g, n, s, d ->
            val out = arrayListOf(tr(g, Prop.SCALE, k(s, 1f, CurvePresets.SpatialFast), k(s + d / 3, 0.94f, CurvePresets.SpatialFast), k(s + d, 1f)))
            // у прямоугольника при нажатии форма тоже меняется: скругление уменьшается (как у кнопок Expressive)
            if (n != null && n.kind == NodeKind.RECT && n.corner > 0f) {
                val c = n.corner
                out += tr(g, Prop.CORNER, k(s, c, CurvePresets.SpatialFast), k(s + d / 3, c * 0.45f, CurvePresets.SpatialFast), k(s + d, c))
            }
            out
        },
        AnimTemplate("wiggle", "Wiggle", 700) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            val n = 5
            val vals = floatArrayOf(0f, -10f, 10f, -6f, 6f, 0f)
            listOf(tr(g, Prop.ROTATION, *Array(n + 1) { i -> k(s + d * i / n, vals[i], c) }))
        },
        AnimTemplate("shake", "Shake", 500) { g, _, s, d ->
            val n = 5
            val vals = floatArrayOf(0f, -14f, 14f, -10f, 10f, 0f)
            listOf(tr(g, Prop.X, *Array(n + 1) { i -> k(s + d * i / n, vals[i]) }))
        },
        AnimTemplate("float", "Float", 2000) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(tr(g, Prop.Y, k(s, 0f, c), k(s + d / 2, -18f, c), k(s + d, 0f)))
        },
        AnimTemplate("drop-in", "Drop in", 800) { g, _, s, d ->
            listOf(
                tr(g, Prop.Y, k(s, -140f, CurvePresets.SpatialDefault), k(s + d, 0f)),
                tr(g, Prop.SCALE, k(s, 0.9f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d / 4, 1f)),
            )
        },
        AnimTemplate("blur-in", "Blur in", 700) { g, n, s, d ->
            val out = arrayListOf(tr(g, Prop.OPACITY, k(s, 0f), k(s + d, 1f)))
            if (n != null) out += tr(g, Prop.BLUR, k(s, 16f), k(s + d, 0f))
            out
        },
        AnimTemplate("grow-x", "Grow wide", 600) { g, _, s, d ->
            listOf(tr(g, Prop.SCALE_X, k(s, 0f, CurvePresets.EmphasizedDecelerate), k(s + d, 1f)))
        },
        AnimTemplate("grow-y", "Grow tall", 600) { g, _, s, d ->
            listOf(tr(g, Prop.SCALE_Y, k(s, 0f, CurvePresets.EmphasizedDecelerate), k(s + d, 1f)))
        },
        AnimTemplate("unfold", "Unfold", 700) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE_Y, k(s, 0.2f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d / 3, 1f)),
            )
        },
        AnimTemplate("twist-in", "Twist in", 900) { g, _, s, d ->
            listOf(
                tr(g, Prop.ROTATION, k(s, 180f, CurvePresets.SpatialDefault), k(s + d, 0f)),
                tr(g, Prop.SCALE, k(s, 0f, CurvePresets.SpatialDefault), k(s + d, 1f)),
            )
        },
        AnimTemplate("bounce-left", "Bounce from left", 900) { g, _, s, d ->
            listOf(
                tr(g, Prop.X, k(s, -260f, Curve.Bounce(3, 0.5f)), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f), k(s + d / 6, 1f)),
            )
        },
        AnimTemplate("blur-out", "Blur out", 600) { g, n, s, d ->
            val out = arrayListOf(tr(g, Prop.OPACITY, k(s, 1f), k(s + d, 0f)))
            if (n != null) out += tr(g, Prop.BLUR, k(s, 0f), k(s + d, 16f))
            out
        },
        AnimTemplate("shrink-fade", "Shrink and fade", 500) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 1f, CurvePresets.EmphasizedAccelerate), k(s + d, 0.85f)),
                tr(g, Prop.OPACITY, k(s, 1f), k(s + d, 0f)),
            )
        },
        AnimTemplate("fall", "Fall", 800) { g, _, s, d ->
            listOf(
                tr(g, Prop.Y, k(s, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, 320f)),
                tr(g, Prop.ROTATION, k(s, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, 20f)),
                tr(g, Prop.OPACITY, k(s + d / 2, 1f), k(s + d, 0f)),
            )
        },
        AnimTemplate("swipe-away", "Swipe away", 500) { g, _, s, d ->
            listOf(
                tr(g, Prop.X, k(s, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, 420f)),
                tr(g, Prop.ROTATION, k(s, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, 15f)),
                tr(g, Prop.OPACITY, k(s + d / 2, 1f), k(s + d, 0f)),
            )
        },
        AnimTemplate("rubber-band", "Rubber band", 900) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            listOf(
                seq(g, Prop.SCALE_X, s, d, floatArrayOf(1f, 1.3f, 0.8f, 1.1f, 0.95f, 1f), c),
                seq(g, Prop.SCALE_Y, s, d, floatArrayOf(1f, 0.8f, 1.2f, 0.95f, 1.03f, 1f), c),
            )
        },
        AnimTemplate("flash", "Flash", 800) { g, _, s, d ->
            listOf(seq(g, Prop.OPACITY, s, d, floatArrayOf(1f, 0f, 1f, 0f, 1f), CurvePresets.Standard))
        },
        AnimTemplate("nudge", "Nudge", 400) { g, _, s, d ->
            listOf(seq(g, Prop.X, s, d, floatArrayOf(0f, 10f, 0f), CurvePresets.SpatialFast))
        },
        AnimTemplate("bounce", "Bounce", 900) { g, _, s, d ->
            listOf(seq(g, Prop.Y, s, d, floatArrayOf(0f, -40f, 0f, -16f, 0f), CurvePresets.SpatialDefault))
        },
        AnimTemplate("ping", "Ping", 900) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 1f, CurvePresets.EmphasizedDecelerate), k(s + d, 1.8f)),
                tr(g, Prop.OPACITY, k(s, 0.8f), k(s + d, 0f)),
            )
        },
        AnimTemplate("wobble", "Wobble", 1000) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            listOf(
                seq(g, Prop.X, s, d, floatArrayOf(0f, -24f, 18f, -12f, 6f, 0f), c),
                seq(g, Prop.ROTATION, s, d, floatArrayOf(0f, -5f, 3f, -2f, 1f, 0f), c),
            )
        },
        AnimTemplate("headshake", "Headshake", 700) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            listOf(seq(g, Prop.X, s, d, floatArrayOf(0f, 12f, -10f, 8f, -4f, 0f), c))
        },
        AnimTemplate("fade-pulse", "Fade pulse", 1600) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(seq(g, Prop.OPACITY, s, d, floatArrayOf(1f, 0.4f, 1f), c))
        },
        AnimTemplate("orbit", "Orbit", 2400) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(
                seq(g, Prop.X, s, d, floatArrayOf(0f, 18f, 0f, -18f, 0f), c),
                seq(g, Prop.Y, s, d, floatArrayOf(-18f, 0f, 18f, 0f, -18f), c),
            )
        },
        AnimTemplate("rock", "Rock", 2000) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(seq(g, Prop.ROTATION, s, d, floatArrayOf(-6f, 6f, -6f), c))
        },
        AnimTemplate("bob", "Bob", 1600) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(seq(g, Prop.Y, s, d, floatArrayOf(0f, -8f, 0f), c))
        },
        AnimTemplate("blink", "Blink", 1200) { g, _, s, d ->
            listOf(seq(g, Prop.OPACITY, s, d, floatArrayOf(1f, 0.2f, 1f), CurvePresets.Standard))
        },
        AnimTemplate("press-release", "Press and release", 500) { g, _, s, d ->
            listOf(seq(g, Prop.SCALE, s, d, floatArrayOf(1f, 0.92f, 1.04f, 1f), CurvePresets.SpatialFast))
        },
        AnimTemplate("toast", "Toast in and out", 3000) { g, _, s, d ->
            listOf(
                Track(newId(), g, Prop.Y, listOf(k(s, 60f, CurvePresets.EmphasizedDecelerate), k(s + d / 6, 0f), k(s + d * 5 / 6, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, 60f))),
                Track(newId(), g, Prop.OPACITY, listOf(k(s, 0f), k(s + d / 6, 1f), k(s + d * 5 / 6, 1f), k(s + d, 0f))),
            )
        },
        AnimTemplate("notification", "Notification drop", 3200) { g, _, s, d ->
            listOf(
                Track(newId(), g, Prop.Y, listOf(k(s, -120f, Curve.Bounce(2, 0.45f)), k(s + d / 4, 0f), k(s + d * 7 / 8, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, -120f))),
                Track(newId(), g, Prop.OPACITY, listOf(k(s, 0f), k(s + d / 12, 1f), k(s + d * 7 / 8, 1f), k(s + d, 0f))),
            )
        },
        AnimTemplate("badge-pop", "Badge pop", 600) { g, _, s, d ->
            listOf(
                seq(g, Prop.SCALE, s, d, floatArrayOf(0f, 1.3f, 1f), CurvePresets.SpatialDefault),
                tr(g, Prop.OPACITY, k(s, 0f), k(s + d / 5, 1f)),
            )
        },
        AnimTemplate("like", "Like", 700) { g, _, s, d ->
            val c = CurvePresets.SpatialDefault
            listOf(
                seq(g, Prop.SCALE, s, d, floatArrayOf(1f, 1.4f, 0.9f, 1f), c),
                seq(g, Prop.ROTATION, s, d, floatArrayOf(0f, -12f, 8f, 0f), c),
            )
        },
        AnimTemplate("refresh", "Refresh spin", 900) { g, _, s, d ->
            listOf(tr(g, Prop.ROTATION, k(s, 0f, CurvePresets.Emphasized), k(s + d, 720f)))
        },
        AnimTemplate("card-lift", "Card lift", 400) { g, _, s, d ->
            listOf(
                tr(g, Prop.Y, k(s, 0f, CurvePresets.SpatialFast), k(s + d, -8f)),
                tr(g, Prop.SCALE, k(s, 1f, CurvePresets.SpatialFast), k(s + d, 1.03f)),
            )
        },
        AnimTemplate("skeleton", "Skeleton shimmer", 1400) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(seq(g, Prop.OPACITY, s, d, floatArrayOf(0.35f, 0.9f, 0.35f), c))
        },
        AnimTemplate("morph", "Shape morph", 2400, applies = { it?.kind == NodeKind.SHAPE }) { g, n, s, d ->
            val first = n?.shapeId ?: "circle"
            val seq = listOf(first, "cookie-9", "sunny", "pentagon", first)
            val steps = seq.size - 1
            listOf(
                Track(
                    newId(), g, Prop.SHAPE,
                    seq.mapIndexed { i, id -> Key(s + d * i / steps, shape = id, curve = CurvePresets.SpatialDefault) },
                ),
            )
        },
        AnimTemplate("slide-right", "Slide from right", 600) { g, _, s, d ->
            listOf(
                tr(g, Prop.X, k(s, 140f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f), k(s + d / 2, 1f)),
            )
        },
        AnimTemplate("slide-down", "Slide from top", 600) { g, _, s, d ->
            listOf(
                tr(g, Prop.Y, k(s, -80f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f), k(s + d / 2, 1f)),
            )
        },
        AnimTemplate("zoom-in", "Zoom in", 600) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 1.4f, CurvePresets.EmphasizedDecelerate), k(s + d, 1f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d / 2, 1f)),
            )
        },
        AnimTemplate("rotate-in", "Rotate in", 800) { g, _, s, d ->
            listOf(
                tr(g, Prop.ROTATION, k(s, -90f, CurvePresets.SpatialDefault), k(s + d, 0f)),
                tr(g, Prop.SCALE, k(s, 0.5f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d / 3, 1f)),
            )
        },
        AnimTemplate("pop-out", "Pop out", 450) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 1f, CurvePresets.EmphasizedAccelerate), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s + d / 2, 1f, CurvePresets.EffectsDefault), k(s + d, 0f)),
            )
        },
        AnimTemplate("slide-out-down", "Slide out down", 500) { g, _, s, d ->
            listOf(
                tr(g, Prop.Y, k(s, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, 80f)),
                tr(g, Prop.OPACITY, k(s, 1f), k(s + d, 0f)),
            )
        },
        AnimTemplate("slide-out-right", "Slide out right", 500) { g, _, s, d ->
            listOf(
                tr(g, Prop.X, k(s, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, 140f)),
                tr(g, Prop.OPACITY, k(s, 1f), k(s + d, 0f)),
            )
        },
        AnimTemplate("zoom-out", "Zoom out", 500) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 1f, CurvePresets.EmphasizedAccelerate), k(s + d, 0.7f)),
                tr(g, Prop.OPACITY, k(s, 1f), k(s + d, 0f)),
            )
        },
        AnimTemplate("heartbeat", "Heartbeat", 1000) { g, _, s, d ->
            listOf(seq(g, Prop.SCALE, s, d, floatArrayOf(1f, 1.2f, 1f, 1.14f, 1f), CurvePresets.SpatialFast))
        },
        AnimTemplate("jelly", "Jelly", 900) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            listOf(
                seq(g, Prop.SCALE_X, s, d, floatArrayOf(1f, 1.25f, 0.85f, 1.1f, 0.95f, 1f), c),
                seq(g, Prop.SCALE_Y, s, d, floatArrayOf(1f, 0.75f, 1.15f, 0.92f, 1.04f, 1f), c),
            )
        },
        AnimTemplate("swing", "Swing", 1000) { g, _, s, d ->
            listOf(seq(g, Prop.ROTATION, s, d, floatArrayOf(0f, 15f, -10f, 6f, -3f, 0f), CurvePresets.SpatialFast))
        },
        AnimTemplate("tada", "Tada", 900) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            listOf(
                seq(g, Prop.SCALE, s, d, floatArrayOf(1f, 0.9f, 1.1f, 1.1f, 1.1f, 1f), c),
                seq(g, Prop.ROTATION, s, d, floatArrayOf(0f, -3f, 3f, -3f, 3f, 0f), c),
            )
        },
        AnimTemplate("hop", "Hop", 800) { g, _, s, d ->
            listOf(seq(g, Prop.Y, s, d, floatArrayOf(0f, -30f, 0f, -14f, 0f), CurvePresets.SpatialDefault))
        },
        AnimTemplate("breathe", "Breathe", 2400) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(
                seq(g, Prop.SCALE, s, d, floatArrayOf(1f, 1.06f, 1f), c),
                seq(g, Prop.OPACITY, s, d, floatArrayOf(1f, 0.8f, 1f), c),
            )
        },
        AnimTemplate("sway", "Sway", 2400) { g, _, s, d ->
            val c = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
            listOf(seq(g, Prop.X, s, d, floatArrayOf(-10f, 10f, -10f), c))
        },
        AnimTemplate("squash", "Squash", 700) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            listOf(
                seq(g, Prop.SCALE_X, s, d, floatArrayOf(1f, 1.2f, 0.95f, 1f), c),
                seq(g, Prop.SCALE_Y, s, d, floatArrayOf(1f, 0.8f, 1.05f, 1f), c),
            )
        },
        AnimTemplate("flip", "Flip", 700) { g, _, s, d ->
            listOf(seq(g, Prop.SCALE_X, s, d, floatArrayOf(1f, 0f, 1f), CurvePresets.Emphasized))
        },
        AnimTemplate("corner-pop", "Corner pop", 700, applies = { it?.kind == NodeKind.RECT }) { g, n, s, d ->
            val c = n?.corner ?: 0f
            listOf(seq(g, Prop.CORNER, s, d, floatArrayOf(c, maxOf(c * 2.2f, 24f), c), CurvePresets.SpatialDefault))
        },
    ) + Templates3D.list + TemplatesMore.list

    fun forTarget(node: Node?): List<AnimTemplate> = list.filter { it.applies(node) }
}

/** Категория шаблона для группировки в панели. */
val AnimTemplate.category: String get() = AnimTemplates.categoryOf(id)
