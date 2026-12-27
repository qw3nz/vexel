/*
 * Lens (refraction) and highlight math adapted from AndroidLiquidGlass (Backdrop) by Kyant,
 * Copyright 2025 Kyant, Apache License 2.0: https://github.com/Kyant0/AndroidLiquidGlass
 * (license text: assets/licenses/AndroidLiquidGlass-LICENSE.txt). Changed: one combined shader, rotation support,
 * node-based shape, CPU twin for PNG export.
 */
package github.qwenz.vexel.render

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.LiquidField
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.backdropBlur
import kotlin.math.max
import kotlin.math.min

/**
 * 'Жидкое стекло'. Два исполнения: шейдер AGSL (Android 13+): линза по кромке слоя и блик, как в библиотеке
 * AndroidLiquidGlass; и упрощённое (любая версия): размытие, светлая кромка, блик сверху и тень снизу.
 * Режим выбирается в настройках: 0 - авто (шейдер, где он есть), 1 - шейдер, 2 - упрощённое.
 * В PNG линза считается на процессоре по тем же формулам (см. LiquidField).
 */
object LiquidGlass {
    @Volatile var mode: Int = 0

    val shaderAvailable: Boolean get() = Build.VERSION.SDK_INT >= 33

    /** Выбор в проекте: -1 - как в настройках приложения, 0 авто, 1 шейдер, 2 упрощённое, 3 только размытие (без блеска и кромки). */
    @Volatile var projectMode: Int = -1

    private val effective: Int get() = if (projectMode >= 0) projectMode else mode

    /** Только размытие фона: слой остаётся матовым стеклом без линзы, блика и кромки. */
    val blurOnly: Boolean get() = effective == 3

    fun shaderOn(): Boolean = shaderAvailable && effective != 2 && effective != 3

    /** Размытие фона + преломление для слоя [n]; вызывать, только если [shaderOn]. */
    /**
     * [k] - пикселей слоя на единицу документа, [ox], [oy] - левый верхний угол записанной области в документе:
     * слой пишется в разрешении экрана, поэтому все длины умножаются на [k].
     */
    fun effect(n: Node, k: Float = 1f, ox: Float = 0f, oy: Float = 0f): RenderEffect = LiquidShader.effect(n, k, ox, oy)
}

@RequiresApi(33)
private object LiquidShader {
    private const val SRC = """
uniform shader content;
uniform float2 center;
uniform float2 halfSize;
uniform float radius;
uniform float rot;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float highlight;
uniform float hlWidth;

float sdRoundedRect(float2 coord, float2 hs, float r) {
    float2 cornerCoord = abs(coord) - (hs - float2(r));
    float outside = length(max(cornerCoord, 0.0)) - r;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 hs, float r) {
    float2 cornerCoord = abs(coord) - (hs - float2(r));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0) + float2(0.00001));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(max(1.0 - x * x, 0.0));
}

half4 main(float2 coord) {
    float c = cos(rot);
    float s = sin(rot);
    float2 q = coord - center;
    float2 lc = float2(c * q.x + s * q.y, -s * q.x + c * q.y);
    float sd = sdRoundedRect(lc, halfSize, radius);
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 gl = normalize(gradSdRoundedRect(lc, halfSize, gradRadius));
    float2 g = float2(c * gl.x - s * gl.y, s * gl.x + c * gl.y);
    half4 color;
    if (-sd >= refractionHeight) {
        color = content.eval(coord);
    } else {
        float x = 1.0 - (-min(sd, 0.0)) / refractionHeight;
        float d = circleMap(x) * refractionAmount;
        color = content.eval(coord + d * g);
    }
    if (highlight > 0.0 && sd > -hlWidth) {
        float inten = abs(dot(g, float2(0.70710678, 0.70710678)));
        float band = 1.0 - smoothstep(0.0, hlWidth, -sd);
        color.rgb += half3(inten * band * 0.9 * highlight);
    }
    return color;
}
"""

    fun effect(n: Node, k: Float, ox: Float, oy: Float): RenderEffect {
        val sh = RuntimeShader(SRC)
        val f = LiquidField(n)
        val minSide = min(n.w, n.h)
        val r = when (n.kind) {
            NodeKind.RECT -> n.uniformRadius()
            NodeKind.ELLIPSE -> minSide / 2f
            else -> minSide * 0.28f
        }
        sh.setFloatUniform("center", (n.cx - ox) * k, (n.cy - oy) * k)
        sh.setFloatUniform("halfSize", max(n.w / 2f, 0.5f) * k, max(n.h / 2f, 0.5f) * k)
        sh.setFloatUniform("radius", r * k)
        sh.setFloatUniform("rot", Math.toRadians(n.rotation.toDouble()).toFloat())
        sh.setFloatUniform("refractionHeight", f.height * k)
        sh.setFloatUniform("refractionAmount", -f.amount * k)
        sh.setFloatUniform("highlight", f.hl)
        sh.setFloatUniform("hlWidth", f.highlightWidth * k)
        val shE = android.graphics.RenderEffect.createRuntimeShaderEffect(sh, "content")
        // порядок как у библиотеки: насыщенность фона (vibrancy), размытие, линза
        val sat = 1.2f
        val inv = 1f - sat
        val m = android.graphics.ColorMatrix(floatArrayOf(
            0.213f * inv + sat, 0.715f * inv, 0.072f * inv, 0f, 0f,
            0.213f * inv, 0.715f * inv + sat, 0.072f * inv, 0f, 0f,
            0.213f * inv, 0.715f * inv, 0.072f * inv + sat, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))
        var inner = android.graphics.RenderEffect.createColorFilterEffect(android.graphics.ColorMatrixColorFilter(m))
        val blur = n.backdropBlur(clear = true) * k
        if (blur > 0.5f) inner = android.graphics.RenderEffect.createChainEffect(
            android.graphics.RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP), inner,
        )
        return android.graphics.RenderEffect.createChainEffect(shE, inner).asComposeRenderEffect()
    }
}
