package github.qwenz.vexel.anim

import github.qwenz.vexel.data.newId

/**
 * 3D-шаблоны: наклоны и развороты слоя в перспективе (свойства [Prop.ROT_X] и [Prop.ROT_Y]).
 * Плоский слой поворачивается вокруг своего центра, как карточка в воздухе.
 */
object Templates3D {
    private fun k(t: Int, v: Float, c: Curve = CurvePresets.Standard) = Key(t, v = v, curve = c)
    private fun tr(target: Target, prop: Prop, vararg keys: Key) = Track(newId(), target, prop, keys.toList())
    private fun seq(target: Target, prop: Prop, s: Int, d: Int, vals: FloatArray, c: Curve = CurvePresets.Standard) =
        Track(newId(), target, prop, vals.mapIndexed { i, v -> k(s + d * i / (vals.size - 1), v, c) })

    private val smooth = Curve.Bezier(0.37f, 0f, 0.63f, 1f)

    val cats: Map<String, String> = mapOf(
        "tilt-in" to "3d", "perspective-in" to "3d", "pop-3d" to "3d", "tilt-out" to "3d",
        "flip-y" to "3d", "flip-x" to "3d", "tumble" to "3d", "wobble-3d" to "3d",
        "turntable" to "3d", "swing-y" to "3d", "nod-x" to "3d", "card-sway" to "3d",
    )

    val list: List<AnimTemplate> = listOf(
        AnimTemplate("tilt-in", "Tilt in", 900) { g, _, s, d ->
            listOf(
                tr(g, Prop.ROT_X, k(s, 55f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.ROT_Y, k(s, 35f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.SCALE, k(s, 0.85f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d * 4 / 10, 1f)),
            )
        },
        AnimTemplate("perspective-in", "Perspective reveal", 1100) { g, _, s, d ->
            listOf(
                tr(g, Prop.ROT_X, k(s, 72f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.Y, k(s, 90f, CurvePresets.EmphasizedDecelerate), k(s + d, 0f)),
                tr(g, Prop.SCALE, k(s, 0.8f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d / 3, 1f)),
            )
        },
        AnimTemplate("pop-3d", "Pop turn", 800) { g, _, s, d ->
            listOf(
                tr(g, Prop.SCALE, k(s, 0f, CurvePresets.SpatialDefault), k(s + d, 1f)),
                tr(g, Prop.ROT_Y, k(s, 90f, CurvePresets.SpatialDefault), k(s + d, 0f)),
                tr(g, Prop.OPACITY, k(s, 0f, CurvePresets.EffectsDefault), k(s + d / 4, 1f)),
            )
        },
        AnimTemplate("tilt-out", "Tilt out", 700) { g, _, s, d ->
            listOf(
                tr(g, Prop.ROT_X, k(s, 0f, CurvePresets.EmphasizedAccelerate), k(s + d, -50f)),
                tr(g, Prop.SCALE, k(s, 1f, CurvePresets.EmphasizedAccelerate), k(s + d, 0.9f)),
                tr(g, Prop.OPACITY, k(s + d / 3, 1f, CurvePresets.EmphasizedAccelerate), k(s + d, 0f)),
            )
        },
        AnimTemplate("flip-y", "Flip Y", 900) { g, _, s, d ->
            listOf(tr(g, Prop.ROT_Y, k(s, 0f, CurvePresets.Emphasized), k(s + d, 360f)))
        },
        AnimTemplate("flip-x", "Flip X", 900) { g, _, s, d ->
            listOf(tr(g, Prop.ROT_X, k(s, 0f, CurvePresets.Emphasized), k(s + d, 360f)))
        },
        AnimTemplate("tumble", "Tumble", 2200) { g, _, s, d ->
            listOf(
                tr(g, Prop.ROT_X, k(s, 0f, CurvePresets.Emphasized), k(s + d, 360f)),
                tr(g, Prop.ROT_Y, k(s, 0f, CurvePresets.Emphasized), k(s + d, 360f)),
            )
        },
        AnimTemplate("wobble-3d", "Wobble 3D", 800) { g, _, s, d ->
            val c = CurvePresets.SpatialFast
            listOf(
                seq(g, Prop.ROT_Y, s, d, floatArrayOf(0f, 22f, -16f, 9f, 0f), c),
                seq(g, Prop.ROT_X, s, d, floatArrayOf(0f, -8f, 6f, -3f, 0f), c),
            )
        },
        AnimTemplate("turntable", "Turntable", 4000) { g, _, s, d ->
            listOf(tr(g, Prop.ROT_Y, k(s, 0f, Curve.Linear), k(s + d, 360f)))
        },
        AnimTemplate("swing-y", "Swing Y", 2400) { g, _, s, d ->
            listOf(seq(g, Prop.ROT_Y, s, d, floatArrayOf(-28f, 28f, -28f), smooth))
        },
        AnimTemplate("nod-x", "Nod X", 2000) { g, _, s, d ->
            listOf(seq(g, Prop.ROT_X, s, d, floatArrayOf(-20f, 20f, -20f), smooth))
        },
        AnimTemplate("card-sway", "Card sway", 3200) { g, _, s, d ->
            listOf(
                seq(g, Prop.ROT_X, s, d, floatArrayOf(16f, -12f, 16f), smooth),
                seq(g, Prop.ROT_Y, s, d, floatArrayOf(-22f, 22f, -22f), smooth),
            )
        },
    )
}
