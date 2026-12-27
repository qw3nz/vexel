/*
 * Lens (refraction) and highlight math adapted from AndroidLiquidGlass (Backdrop) by Kyant,
 * Copyright 2025 Kyant, Apache License 2.0: https://github.com/Kyant0/AndroidLiquidGlass
 * (license text: assets/licenses/AndroidLiquidGlass-LICENSE.txt). Changed: one combined shader, rotation support,
 * node-based shape, CPU twin for PNG export.
 */
package github.qwenz.vexel.data

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Поле 'жидкого стекла' слоя: те же формулы, что в шейдере AGSL (render/LiquidGlass.kt), но на процессоре,
 * чтобы PNG выглядел как экран. Единицы - документ. Менять формулы нужно в обоих местах.
 * Линза: фон берётся из точки, сдвинутой от края к центру по профилю 1 - sqrt(1 - x^2) (сильно у самого края).
 */
class LiquidField(n: Node) {
    private val cx = n.cx
    private val cy = n.cy
    private val hx = max(n.w / 2f, 0.5f)
    private val hy = max(n.h / 2f, 0.5f)
    private val minSide = min(n.w, n.h)
    private val radius = when (n.kind) {
        NodeKind.RECT -> n.uniformRadius()
        NodeKind.ELLIPSE -> minSide / 2f
        else -> minSide * 0.28f
    }
    private val rot = Math.toRadians(n.rotation.toDouble()).toFloat()
    private val c = cos(rot)
    private val s = sin(rot)
    val strength = n.liquid.coerceIn(0f, 1f)
    /** Ширина зоны преломления от края внутрь и сила сдвига (как lens(12, 24) у кнопки высотой 48). */
    val height = (min(minSide * 0.3f, 12f) * (strength.coerceAtLeast(0.3f).coerceAtMost(1.2f) / 0.8f) * n.lqDepth.coerceIn(0.2f, 3f)).coerceAtMost(minSide / 2f)
    val amount = min(minSide * 0.5f, 24f) * (strength.coerceAtLeast(0.3f).coerceAtMost(1.2f) / 0.8f) * n.lqPower.coerceIn(0f, 3f)
    val highlightWidth = (minSide * 0.012f).coerceIn(0.8f, 1.6f) * n.lqHlW.coerceIn(0.3f, 5f)
    /** Яркость бликов (сила стекла x настройка блика). */
    val hl = strength * n.lqHl.coerceIn(0f, 3f)

    /** Параметры для Rust-версии (порядок важен): cx, cy, hx, hy, radius, cos, sin, height, amount, highlightWidth, hl. */
    fun params(): FloatArray = floatArrayOf(cx, cy, hx, hy, radius, c, s, height, amount, highlightWidth, hl)

    private fun sdRoundedRect(lx: Float, ly: Float): Float {
        val dx = abs(lx) - (hx - radius)
        val dy = abs(ly) - (hy - radius)
        val ox = max(dx, 0f); val oy = max(dy, 0f)
        return sqrt(ox * ox + oy * oy) + min(max(dx, dy), 0f) - radius
    }

    /** Градиент расстояния (внешняя нормаль) с радиусом скругления для градиента [gr]. */
    private fun grad(lx: Float, ly: Float, gr: Float, out: FloatArray) {
        val dx = abs(lx) - (hx - gr)
        val dy = abs(ly) - (hy - gr)
        val sx = Math.signum(lx); val sy = Math.signum(ly)
        if (dx >= 0f || dy >= 0f) {
            val mx = max(dx, 0f); val my = max(dy, 0f)
            val len = max(sqrt(mx * mx + my * my), 1e-5f)
            out[0] = sx * mx / len; out[1] = sy * my / len
        } else {
            val gx = if (dx >= dy) 1f else 0f
            out[0] = sx * gx; out[1] = sy * (1f - gx)
        }
    }

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }


    /**
     * Для точки документа (px, py): out[0], out[1] - на сколько сдвинуть точку выборки фона (к центру слоя),
     * out[2] - добавка света по кромке (0..0.9). Возвращает расстояние до края (меньше нуля - внутри слоя).
     */
    fun at(px: Float, py: Float, out: FloatArray): Float {
        val qx = px - cx; val qy = py - cy
        val lx = c * qx + s * qy
        val ly = -s * qx + c * qy
        val sd = sdRoundedRect(lx, ly)
        out[0] = 0f; out[1] = 0f; out[2] = 0f
        if (-sd >= height && sd < -highlightWidth) return sd
        val gr = min(radius * 1.5f, min(hx, hy))
        val tmp = FloatArray(2)   // не общий: экспорт считает точки в нескольких потоках
        grad(lx, ly, gr, tmp)
        val gl = max(sqrt(tmp[0] * tmp[0] + tmp[1] * tmp[1]), 1e-5f)
        val nlx = tmp[0] / gl; val nly = tmp[1] / gl
        val gdx = c * nlx - s * nly   // нормаль в осях документа
        val gdy = s * nlx + c * nly
        if (-sd < height) {
            val x = 1f - (-min(sd, 0f)) / height
            val d = (1f - sqrt(max(1f - x * x, 0f))) * -amount
            out[0] = d * gdx; out[1] = d * gdy
        }
        if (sd > -highlightWidth) {
            val inten = abs(gdx * 0.70710678f + gdy * 0.70710678f)
            val band = 1f - smooth(0f, highlightWidth, -sd)
            out[2] = inten * band * 0.9f * hl
        }
        return sd
    }
}
