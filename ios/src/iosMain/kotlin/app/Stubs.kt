package github.qwenz.vexel.render

import android.graphics.Bitmap
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.Project

// То, что на iPhone пока не перенесено (режим «Играть» с эффектами переходов и видео). Редактор их не вызывает.

object Transitions {
    /** «Да» означает: картинку эффекта не готовить, экраны переключаются сразу. */
    fun isMorph(id: String): Boolean = true
    fun render(id: String, a: Bitmap, b: Bitmap, t: Float, out: Bitmap, background: Int) {}
}

fun renderFrameArgb(p: Project, nodes: List<Node>, w: Int, h: Int): IntArray = error("not ported")
