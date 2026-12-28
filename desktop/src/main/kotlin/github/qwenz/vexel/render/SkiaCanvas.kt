package github.qwenz.vexel.render

import android.graphics.Paint
import android.graphics.skia
import org.jetbrains.skia.Canvas

// Вызовы android.graphics.Canvas, которые общий код делает на «родном» холсте: здесь это холст Skia.

val Canvas.isHardwareAccelerated: Boolean get() = false

/** Пустая рамка означает «не отсекать». */
val Canvas.clipBounds: android.graphics.Rect get() = android.graphics.Rect()

fun Canvas.drawPath(path: android.graphics.Path, paint: Paint) {
    drawPath(path.skia(), paint.toSkia())
}

fun Canvas.drawText(text: String, x: Float, y: Float, paint: Paint) {
    drawString(text, x, y, paint.font(), paint.toSkia())
}

fun Canvas.scale(sx: Float, sy: Float, px: Float, py: Float) {
    translate(px, py)
    scale(sx, sy)
    translate(-px, -py)
}
