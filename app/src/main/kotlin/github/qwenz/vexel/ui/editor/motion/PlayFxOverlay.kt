package github.qwenz.vexel.ui.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import github.qwenz.vexel.render.Transitions

/** Рисует поверх листа кадр перехода между экранами в игре (в координатах документа [w] x [h]). */
fun DrawScope.drawPlayFx(fx: EditorState.PlayFx, p: Float, bg: Int, w: Float, h: Float) {
    Transitions.render(fx.id, fx.a, fx.b, p.coerceIn(0f, 1f), fx.out, bg)
    scale(w / fx.out.width, h / fx.out.height, Offset.Zero) { drawImage(fx.out.asImageBitmap()) }
}
