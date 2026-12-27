package github.qwenz.vexel.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.graphics.shapes.Cubic
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.backdropBlur
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import github.qwenz.vexel.data.LiquidField
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/** Сколько слоёв с размытием фона одновременно показывается в редакторе (остальные рисуются без размытия). */
const val MAX_BLUR_LAYERS = 8

/**
 * Источник размытого 'фона под слоем'. [drawBlurred] вызывается из drawNode внутри поворота слоя
 * и должен нарисовать размытое содержимое всего, что лежит ниже слоя [index], обрезанное по [outline].
 */
interface Backdrop {
    fun drawBlurred(scope: DrawScope, index: Int, node: Node, outline: Path)

    /** Преломление и блики рисует сам шейдер (тогда упрощённая кромка поверх не нужна). */
    val liquidShader: Boolean get() = false
}

/**
 * Живое размытие в редакторе (Android 12+): всё, что лежит ниже слоя, записывается в GraphicsLayer
 * с RenderEffect-размытием и рисуется внутри контура слоя. Слой графики - по одному на размытый слой.
 */
class LayerBackdrop(
    private val layers: List<GraphicsLayer>,
    private val nodes: List<Node>,
    private val override: (Node) -> List<Cubic>?,
    private val background: Color,
    private val width: Float,
    private val height: Float,
    /** Пикселей экрана на единицу документа (масштаб редактора): слой пишется сразу в этом разрешении. */
    private val pxPerUnit: Float = 1f,
) : Backdrop {
    override val liquidShader: Boolean get() = LiquidGlass.shaderOn()
    private val assigned = HashMap<Int, GraphicsLayer>()

    override fun drawBlurred(scope: DrawScope, index: Int, node: Node, outline: Path) {
        val layer = assigned.getOrPut(index) { layers.getOrNull(assigned.size) ?: return }
        with(scope) {
            val shader = node.liquid > 0.01f && LiquidGlass.shaderOn()
            val blur = node.backdropBlur(clear = shader)
            // записывается только область под слоем (с запасом на размытие и преломление), в разрешении экрана
            val rad = Math.toRadians(node.rotation.toDouble())
            val ca = abs(cos(rad)).toFloat(); val sa = abs(sin(rad)).toFloat()
            val bw = node.w * ca + node.h * sa
            val bh = node.w * sa + node.h * ca
            val margin = blur * 3f + (if (shader) LiquidField(node).amount else 0f) + 4f
            val ox = floor(node.cx - bw / 2f - margin)
            val oy = floor(node.cy - bh / 2f - margin)
            val rw = bw + margin * 2f
            val rh = bh + margin * 2f
            val k = pxPerUnit.coerceIn(0.05f, 8f).coerceAtMost(4096f / max(max(rw, rh), 1f))
            val size = IntSize(ceil(rw * k).toInt().coerceAtLeast(1), ceil(rh * k).toInt().coerceAtLeast(1))
            layer.renderEffect = if (shader) LiquidGlass.effect(node, k, ox, oy)
                else if (blur > 0.5f) BlurEffect(blur * k, blur * k, TileMode.Clamp) else null
            layer.record(this, layoutDirection, size) {
                scale(k, k, Offset.Zero) {
                    translate(-ox, -oy) {
                        drawRect(background, Offset(-1e5f, -1e5f), Size(2e5f, 2e5f))
                        drawNodes(nodes.subList(0, index), override, this@LayerBackdrop)
                    }
                }
            }
            clipPath(outline) {
                // drawNode уже повернул систему координат вместе со слоем, а записанный фон - не повёрнутый
                rotate(-node.rotation, Offset(node.cx, node.cy)) {
                    translate(ox, oy) { scale(1f / k, 1f / k, Offset.Zero) { drawLayer(layer) } }
                }
            }
        }
    }
}
