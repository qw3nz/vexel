package github.qwenz.vexel.ui.common

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * Непрерывные углы iOS ("squircle"): кривизна нарастает плавно, без стыка с прямой.
 * Наследуется от CornerBasedShape: стеклянный эффект (Lens) принимает только такие формы и берёт радиусы углов отсюда.
 * Радиус задаёт скругление; реальная длина перехода - примерно 1.5 радиуса.
 */
class SquircleShape(
    topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    constructor(r: Dp) : this(CornerSize(r), CornerSize(r), CornerSize(r), CornerSize(r))
    /** Физические углы: левый верхний, правый верхний, правый нижний, левый нижний. */
    constructor(tl: Dp, tr: Dp, br: Dp, bl: Dp) : this(CornerSize(tl), CornerSize(tr), CornerSize(br), CornerSize(bl))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize): CornerBasedShape =
        SquircleShape(topStart, topEnd, bottomEnd, bottomStart)

    override fun createOutline(
        size: Size, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection,
    ): Outline {
        val w = size.width; val h = size.height
        val ltr = layoutDirection == LayoutDirection.Ltr
        fun ext(r: Float): Float = min(r * 1.5f, min(w, h) / 2f)
        val a = ext(if (ltr) topStart else topEnd)
        val b = ext(if (ltr) topEnd else topStart)
        val c = ext(if (ltr) bottomEnd else bottomStart)
        val d = ext(if (ltr) bottomStart else bottomEnd)
        val k = 0.62f
        val p = Path()
        p.moveTo(a, 0f)
        p.lineTo(w - b, 0f)
        p.cubicTo(w - b + b * k, 0f, w, b - b * k, w, b)
        p.lineTo(w, h - c)
        p.cubicTo(w, h - c + c * k, w - c + c * k, h, w - c, h)
        p.lineTo(d, h)
        p.cubicTo(d - d * k, h, 0f, h - d + d * k, 0f, h - d)
        p.lineTo(0f, a)
        p.cubicTo(0f, a - a * k, a - a * k, 0f, a, 0f)
        p.close()
        return Outline.Generic(p)
    }
}

fun Squircle(r: Dp): Shape = SquircleShape(r)
fun SquircleTop(r: Dp): Shape = SquircleShape(r, r, 0.dp, 0.dp)

/** В iOS-режиме - непрерывные углы, иначе обычное скругление. */
fun adaptiveShape(r: Dp): Shape =
    if (UiStyle.ios) SquircleShape(r) else androidx.compose.foundation.shape.RoundedCornerShape(r)
