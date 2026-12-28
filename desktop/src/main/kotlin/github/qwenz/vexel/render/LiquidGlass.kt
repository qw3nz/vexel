package github.qwenz.vexel.render

import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import github.qwenz.vexel.data.Node

/** Компьютерная версия: шейдера линзы пока нет, стекло рисуется упрощённо (размытие, кромка, блик). */
object LiquidGlass {
    @Volatile var mode: Int = 0
    @Volatile var projectMode: Int = -1
    val shaderAvailable: Boolean get() = false
    private val effective: Int get() = if (projectMode >= 0) projectMode else mode
    val blurOnly: Boolean get() = effective == 3
    fun shaderOn(): Boolean = false
    fun effect(n: Node, k: Float = 1f, ox: Float = 0f, oy: Float = 0f): RenderEffect = BlurEffect(1f, 1f)
}
