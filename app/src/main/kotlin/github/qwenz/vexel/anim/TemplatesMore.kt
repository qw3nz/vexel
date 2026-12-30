package github.qwenz.vexel.anim

import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.newId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ещё шаблоны: появление, уход, акценты, циклы, интерфейс и цвет. */
object TemplatesMore {
    private val smooth = Curve.Bezier(0.37f, 0f, 0.63f, 1f)
    private val decel = CurvePresets.EmphasizedDecelerate
    private val accel = CurvePresets.EmphasizedAccelerate
    private val spring = CurvePresets.SpatialDefault
    private val fast = CurvePresets.SpatialFast

    /** Дорожка по парам «доля длительности - значение». */
    private fun path(g: Target, prop: Prop, s: Int, d: Int, c: Curve, vararg at: Pair<Float, Float>) =
        Track(newId(), g, prop, at.map { (f, v) -> Key(s + (d * f).roundToInt(), v = v, curve = c) })

    private fun move(g: Target, prop: Prop, s: Int, d: Int, from: Float, to: Float, c: Curve) = path(g, prop, s, d, c, 0f to from, 1f to to)
    private fun fadeIn(g: Target, s: Int, d: Int, part: Float = 0.35f) = path(g, Prop.OPACITY, s, d, CurvePresets.Standard, 0f to 0f, part to 1f)
    private fun fadeOut(g: Target, s: Int, d: Int, from: Float = 0.5f) = path(g, Prop.OPACITY, s, d, CurvePresets.Standard, from to 1f, 1f to 0f)

    /** Точки окружности (или восьмёрки, если [fy] = 2) для X и Y. */
    private fun loopPath(g: Target, s: Int, d: Int, rx: Float, ry: Float, fy: Int): List<Track> {
        val n = 16
        val x = ArrayList<Pair<Float, Float>>()
        val y = ArrayList<Pair<Float, Float>>()
        for (i in 0..n) {
            val a = 2f * PI.toFloat() * i / n
            x += i.toFloat() / n to rx * sin(a)
            y += i.toFloat() / n to ry * (if (fy == 1) 1f - cos(a) else sin(a * fy))
        }
        return listOf(path(g, Prop.X, s, d, Curve.Linear, *x.toTypedArray()), path(g, Prop.Y, s, d, Curve.Linear, *y.toTypedArray()))
    }

    private fun lighten(argb: Int, k: Float): Int = Evaluator.lerpArgb(argb, (argb and 0xFF000000.toInt()) or 0xFFFFFF, k)

    /** Тот же цвет, сдвинутый по кругу оттенков на [deg]; блёклые цвета делаются заметнее. */
    private fun hueShift(argb: Int, deg: Float): Int {
        val r = (argb ushr 16 and 255) / 255f
        val g = (argb ushr 8 and 255) / 255f
        val b = (argb and 255) / 255f
        val max = maxOf(r, g, b)
        val delta = max - minOf(r, g, b)
        var h = when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }
        h = ((h + deg) % 360f + 360f) % 360f
        val v = maxOf(max, 0.7f)
        val chroma = v * maxOf(if (max == 0f) 0f else delta / max, 0.6f)
        fun ch(n: Float): Int {
            val k = (n + h / 60f) % 6f
            return ((v - chroma * maxOf(0f, minOf(k, 4f - k, 1f))) * 255f).roundToInt().coerceIn(0, 255)
        }
        return (argb and 0xFF000000.toInt()) or (ch(5f) shl 16) or (ch(3f) shl 8) or ch(1f)
    }

    val cats: Map<String, String> = mapOf(
        "elastic-in" to "enter", "swoop-in" to "enter", "spin-in" to "enter", "roll-in" to "enter", "jack-in" to "enter",
        "speed-in" to "enter", "glitch-in" to "enter", "rise-3d" to "enter", "fade-rise" to "enter",
        "roll-out" to "exit", "spin-out" to "exit", "float-away" to "exit", "blast-out" to "exit", "hinge" to "exit", "glitch-out" to "exit",
        "pop-attention" to "attention", "tremble" to "attention", "lean" to "attention", "glitch" to "attention",
        "double-tap" to "attention", "stretch-jump" to "attention", "spin-once-3d" to "attention",
        "circle" to "loop", "figure-eight" to "loop", "pendulum" to "loop", "zigzag" to "loop", "hover-3d" to "loop", "blur-pulse" to "loop", "spin-slow" to "loop",
        "modal-in" to "ui", "sheet-in" to "ui", "sheet-out" to "ui", "drawer-in" to "ui", "snackbar" to "ui", "check-pop" to "ui",
        "error-shake" to "ui", "typing-dot" to "ui", "pull-release" to "ui", "swipe-delete" to "ui", "progress" to "ui", "expand-card" to "ui",
        "color-flash" to "shape", "rainbow" to "shape",
    )

    val list: List<AnimTemplate> = listOf(
        // --- появление
        AnimTemplate("elastic-in", "Elastic in", 1100) { g, _, s, d ->
            listOf(move(g, Prop.SCALE, s, d, 0f, 1f, Curve.Elastic(3f, 5f)), fadeIn(g, s, d, 0.15f))
        },
        AnimTemplate("swoop-in", "Swoop in", 800) { g, _, s, d ->
            listOf(
                move(g, Prop.X, s, d, -220f, 0f, decel), move(g, Prop.Y, s, d, 90f, 0f, spring),
                move(g, Prop.ROTATION, s, d, -18f, 0f, spring), fadeIn(g, s, d),
            )
        },
        AnimTemplate("spin-in", "Spin in", 900) { g, _, s, d ->
            listOf(move(g, Prop.ROTATION, s, d, -360f, 0f, decel), move(g, Prop.SCALE, s, d, 0f, 1f, decel), fadeIn(g, s, d))
        },
        AnimTemplate("roll-in", "Roll in", 900) { g, _, s, d ->
            listOf(move(g, Prop.X, s, d, -260f, 0f, decel), move(g, Prop.ROTATION, s, d, -240f, 0f, decel), fadeIn(g, s, d))
        },
        AnimTemplate("jack-in", "Jack in the box", 1000) { g, _, s, d ->
            listOf(
                path(g, Prop.SCALE, s, d, spring, 0f to 0.1f, 0.6f to 1.1f, 1f to 1f),
                path(g, Prop.ROTATION, s, d, fast, 0f to 30f, 0.4f to -10f, 0.7f to 3f, 1f to 0f),
                fadeIn(g, s, d, 0.2f),
            )
        },
        AnimTemplate("speed-in", "Speed in", 600) { g, _, s, d ->
            listOf(
                move(g, Prop.X, s, d, 320f, 0f, decel),
                path(g, Prop.SCALE_X, s, d, fast, 0f to 1.6f, 0.65f to 0.85f, 1f to 1f),
                fadeIn(g, s, d, 0.3f),
            )
        },
        AnimTemplate("glitch-in", "Glitch in", 700) { g, _, s, d ->
            listOf(
                path(g, Prop.X, s, d, Curve.Steps(1, true), 0f to -30f, 0.15f to 22f, 0.3f to -16f, 0.45f to 10f, 0.6f to -6f, 0.75f to 3f, 1f to 0f),
                path(g, Prop.OPACITY, s, d, Curve.Steps(1, true), 0f to 0f, 0.15f to 1f, 0.3f to 0.2f, 0.45f to 1f, 0.6f to 0.5f, 0.75f to 1f),
            )
        },
        AnimTemplate("rise-3d", "Rise 3D", 900) { g, _, s, d ->
            listOf(move(g, Prop.ROT_X, s, d, 70f, 0f, decel), move(g, Prop.Y, s, d, 90f, 0f, decel), fadeIn(g, s, d, 0.5f))
        },
        AnimTemplate("fade-rise", "Fade and rise", 500) { g, _, s, d ->
            listOf(move(g, Prop.Y, s, d, 24f, 0f, decel), fadeIn(g, s, d, 1f))
        },
        // --- уход
        AnimTemplate("roll-out", "Roll out", 700) { g, _, s, d ->
            listOf(move(g, Prop.X, s, d, 0f, 260f, accel), move(g, Prop.ROTATION, s, d, 0f, 240f, accel), fadeOut(g, s, d))
        },
        AnimTemplate("spin-out", "Spin out", 600) { g, _, s, d ->
            listOf(move(g, Prop.ROTATION, s, d, 0f, 360f, accel), move(g, Prop.SCALE, s, d, 1f, 0f, accel), fadeOut(g, s, d))
        },
        AnimTemplate("float-away", "Float away", 1400) { g, _, s, d ->
            listOf(
                move(g, Prop.Y, s, d, 0f, -220f, accel),
                path(g, Prop.X, s, d, smooth, 0f to 0f, 0.33f to 14f, 0.66f to -14f, 1f to 8f),
                fadeOut(g, s, d, 0.4f),
            )
        },
        AnimTemplate("blast-out", "Zoom past", 500) { g, _, s, d ->
            listOf(move(g, Prop.SCALE, s, d, 1f, 2.4f, accel), fadeOut(g, s, d, 0.2f))
        },
        AnimTemplate("hinge", "Hinge fall", 1600) { g, _, s, d ->
            listOf(
                path(g, Prop.ROTATION, s, d, smooth, 0f to 0f, 0.2f to 30f, 0.35f to 18f, 0.5f to 28f, 0.65f to 22f, 1f to 45f),
                path(g, Prop.Y, s, d, accel, 0.65f to 0f, 1f to 360f),
                fadeOut(g, s, d, 0.75f),
            )
        },
        AnimTemplate("glitch-out", "Glitch out", 600) { g, _, s, d ->
            listOf(
                path(g, Prop.X, s, d, Curve.Steps(1, true), 0f to 0f, 0.2f to -8f, 0.4f to 14f, 0.6f to -22f, 0.8f to 30f, 1f to 30f),
                path(g, Prop.OPACITY, s, d, Curve.Steps(1, true), 0f to 1f, 0.2f to 0.4f, 0.4f to 1f, 0.6f to 0.3f, 0.8f to 0.8f, 1f to 0f),
            )
        },
        // --- акценты
        AnimTemplate("pop-attention", "Pop", 500) { g, _, s, d ->
            listOf(path(g, Prop.SCALE, s, d, spring, 0f to 1f, 0.35f to 1.25f, 0.65f to 0.94f, 1f to 1f))
        },
        AnimTemplate("tremble", "Tremble", 600) { g, _, s, d ->
            val x = Array(13) { i -> i / 12f to if (i == 0 || i == 12) 0f else if (i % 2 == 0) 4f else -4f }
            listOf(path(g, Prop.X, s, d, Curve.Linear, *x))
        },
        AnimTemplate("lean", "Lean", 800) { g, _, s, d ->
            listOf(
                path(g, Prop.X, s, d, spring, 0f to 0f, 0.4f to 26f, 1f to 0f),
                path(g, Prop.ROTATION, s, d, spring, 0f to 0f, 0.4f to 9f, 1f to 0f),
            )
        },
        AnimTemplate("glitch", "Glitch", 500) { g, _, s, d ->
            listOf(
                path(g, Prop.X, s, d, Curve.Steps(1, true), 0f to 0f, 0.15f to -9f, 0.35f to 12f, 0.55f to -5f, 0.75f to 7f, 1f to 0f),
                path(g, Prop.SCALE_X, s, d, Curve.Steps(1, true), 0f to 1f, 0.25f to 1.12f, 0.45f to 0.9f, 0.65f to 1.05f, 1f to 1f),
            )
        },
        AnimTemplate("double-tap", "Double tap", 600) { g, _, s, d ->
            listOf(path(g, Prop.SCALE, s, d, fast, 0f to 1f, 0.2f to 0.9f, 0.4f to 1f, 0.6f to 0.9f, 1f to 1f))
        },
        AnimTemplate("stretch-jump", "Stretch jump", 900) { g, _, s, d ->
            listOf(
                path(g, Prop.Y, s, d, smooth, 0f to 0f, 0.2f to 6f, 0.5f to -60f, 0.8f to 0f, 1f to 0f),
                path(g, Prop.SCALE_X, s, d, fast, 0f to 1f, 0.2f to 1.18f, 0.45f to 0.9f, 0.8f to 1.15f, 1f to 1f),
                path(g, Prop.SCALE_Y, s, d, fast, 0f to 1f, 0.2f to 0.82f, 0.45f to 1.14f, 0.8f to 0.86f, 1f to 1f),
            )
        },
        AnimTemplate("spin-once-3d", "Turn around", 800) { g, _, s, d ->
            listOf(move(g, Prop.ROT_Y, s, d, 0f, 360f, CurvePresets.Emphasized))
        },
        // --- циклы
        AnimTemplate("circle", "Circle", 2400) { g, _, s, d -> loopPath(g, s, d, 30f, 30f, 1) },
        AnimTemplate("figure-eight", "Figure eight", 3200) { g, _, s, d -> loopPath(g, s, d, 50f, 22f, 2) },
        AnimTemplate("pendulum", "Pendulum", 2000) { g, _, s, d ->
            listOf(
                path(g, Prop.ROTATION, s, d, smooth, 0f to 18f, 0.5f to -18f, 1f to 18f),
                path(g, Prop.X, s, d, smooth, 0f to -28f, 0.5f to 28f, 1f to -28f),
                path(g, Prop.Y, s, d, smooth, 0f to -8f, 0.25f to 4f, 0.5f to -8f, 0.75f to 4f, 1f to -8f),
            )
        },
        AnimTemplate("zigzag", "Zigzag", 2000) { g, _, s, d ->
            listOf(
                path(g, Prop.X, s, d, Curve.Linear, 0f to 0f, 0.25f to 30f, 0.75f to -30f, 1f to 0f),
                path(g, Prop.Y, s, d, Curve.Linear, 0f to 0f, 0.125f to -18f, 0.375f to 18f, 0.625f to -18f, 0.875f to 18f, 1f to 0f),
            )
        },
        AnimTemplate("hover-3d", "Hover 3D", 3600) { g, _, s, d ->
            listOf(
                path(g, Prop.ROT_X, s, d, smooth, 0f to 0f, 0.25f to 12f, 0.75f to -12f, 1f to 0f),
                path(g, Prop.ROT_Y, s, d, smooth, 0f to -14f, 0.5f to 14f, 1f to -14f),
                path(g, Prop.Y, s, d, smooth, 0f to 0f, 0.5f to -12f, 1f to 0f),
            )
        },
        AnimTemplate("blur-pulse", "Focus pulse", 2000, applies = { it != null }) { g, _, s, d ->
            listOf(path(g, Prop.BLUR, s, d, smooth, 0f to 0f, 0.5f to 8f, 1f to 0f))
        },
        AnimTemplate("spin-slow", "Slow spin", 6000) { g, _, s, d ->
            listOf(move(g, Prop.ROTATION, s, d, 0f, 360f, Curve.Linear))
        },
        // --- интерфейс
        AnimTemplate("modal-in", "Dialog in", 400) { g, _, s, d ->
            listOf(move(g, Prop.SCALE, s, d, 0.9f, 1f, decel), fadeIn(g, s, d, 0.6f))
        },
        AnimTemplate("sheet-in", "Bottom sheet in", 500) { g, _, s, d ->
            listOf(move(g, Prop.Y, s, d, 420f, 0f, decel))
        },
        AnimTemplate("sheet-out", "Bottom sheet out", 350) { g, _, s, d ->
            listOf(move(g, Prop.Y, s, d, 0f, 420f, accel))
        },
        AnimTemplate("drawer-in", "Drawer in", 500) { g, _, s, d ->
            listOf(move(g, Prop.X, s, d, -360f, 0f, decel))
        },
        AnimTemplate("snackbar", "Snackbar", 3000) { g, _, s, d ->
            listOf(
                path(g, Prop.SCALE, s, d, decel, 0f to 0.85f, 0.1f to 1f),
                path(g, Prop.OPACITY, s, d, CurvePresets.Standard, 0f to 0f, 0.08f to 1f, 0.9f to 1f, 1f to 0f),
            )
        },
        AnimTemplate("check-pop", "Success check", 700) { g, _, s, d ->
            listOf(
                path(g, Prop.SCALE, s, d, spring, 0f to 0f, 0.55f to 1.2f, 1f to 1f),
                path(g, Prop.ROTATION, s, d, spring, 0f to -45f, 0.7f to 0f),
                fadeIn(g, s, d, 0.2f),
            )
        },
        AnimTemplate("error-shake", "Wrong input", 500) { g, _, s, d ->
            listOf(
                path(g, Prop.X, s, d, Curve.Linear, 0f to 0f, 0.12f to -16f, 0.3f to 14f, 0.48f to -10f, 0.66f to 7f, 0.84f to -3f, 1f to 0f),
                path(g, Prop.ROTATION, s, d, Curve.Linear, 0f to 0f, 0.12f to -2f, 0.3f to 2f, 0.48f to -1f, 1f to 0f),
            )
        },
        AnimTemplate("typing-dot", "Typing dot", 900) { g, _, s, d ->
            listOf(
                path(g, Prop.Y, s, d, smooth, 0f to 0f, 0.3f to -10f, 0.6f to 0f, 1f to 0f),
                path(g, Prop.OPACITY, s, d, smooth, 0f to 0.4f, 0.3f to 1f, 0.6f to 0.4f, 1f to 0.4f),
            )
        },
        AnimTemplate("pull-release", "Pull to refresh", 1400) { g, _, s, d ->
            listOf(
                path(g, Prop.Y, s, d, spring, 0f to 0f, 0.35f to 70f, 0.55f to 70f, 1f to 0f),
                path(g, Prop.ROTATION, s, d, CurvePresets.Standard, 0f to 0f, 0.35f to 180f, 0.75f to 540f),
            )
        },
        AnimTemplate("swipe-delete", "Swipe to delete", 800) { g, _, s, d ->
            listOf(
                path(g, Prop.X, s, d, accel, 0f to 0f, 0.55f to -420f),
                path(g, Prop.SCALE_Y, s, d, CurvePresets.Standard, 0.55f to 1f, 1f to 0f),
                path(g, Prop.OPACITY, s, d, CurvePresets.Standard, 0.4f to 1f, 0.6f to 0f),
            )
        },
        AnimTemplate("progress", "Progress fill", 1800, applies = { it != null && it.kind != NodeKind.TEXT }) { g, n, s, d ->
            val w = n?.w ?: 100f
            listOf(path(g, Prop.WIDTH, s, d, CurvePresets.Standard, 0f to 0f, 1f to w))
        },
        AnimTemplate("expand-card", "Expand card", 500, applies = { it != null && it.kind == NodeKind.RECT }) { g, n, s, d ->
            val h = n?.h ?: 100f
            val c = n?.corner ?: 0f
            listOf(
                path(g, Prop.HEIGHT, s, d, CurvePresets.Emphasized, 0f to h, 1f to h * 2f),
                path(g, Prop.CORNER, s, d, CurvePresets.Emphasized, 0f to c, 1f to c * 0.6f),
            )
        },
        // --- цвет
        AnimTemplate("color-flash", "Color flash", 600, applies = { it != null && it.kind != NodeKind.IMAGE }) { g, n, s, d ->
            val c = n?.fill ?: 0xFF808080.toInt()
            listOf(
                Track(
                    newId(), g, Prop.FILL,
                    listOf(Key(s, argb = c), Key(s + d / 3, argb = lighten(c, 0.65f)), Key(s + d, argb = c)),
                ),
            )
        },
        AnimTemplate("rainbow", "Rainbow", 4000, applies = { it != null && it.kind != NodeKind.IMAGE }) { g, n, s, d ->
            val c = n?.fill ?: 0xFFE5484D.toInt()
            val keys = (0..6).map { i ->
                Key(s + d * i / 6, argb = if (i == 0 || i == 6) c else hueShift(c, i * 60f), curve = Curve.Linear)
            }
            listOf(Track(newId(), g, Prop.FILL, keys))
        },
    )
}
