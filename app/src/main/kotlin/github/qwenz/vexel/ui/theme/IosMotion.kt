package github.qwenz.vexel.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically

/** Переходы как в iOS: плавный выезд с длинным 'хвостом' (кривая системных переходов UIKit), экран уезжает на треть ширины. */
object IosMotion {
    val ease = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    fun <T> spec(ms: Int = 480): FiniteAnimationSpec<T> = tween(ms, easing = ease)

    /** Новый экран (push) выезжает справа. */
    fun pushIn(): EnterTransition = slideInHorizontally(spec(480)) { it }
    fun pushOut(): ExitTransition = slideOutHorizontally(spec(420)) { it }

    /** Экран под новым сдвигается влево на треть (параллакс) и возвращается обратно. */
    fun underOut(): ExitTransition = slideOutHorizontally(spec(480)) { -it / 3 }
    fun underIn(): EnterTransition = slideInHorizontally(spec(420)) { -it / 3 }

    /** Модальный лист поднимается снизу. */
    fun sheetIn(): EnterTransition = slideInVertically(spec(520)) { it }
    fun sheetOut(): ExitTransition = slideOutVertically(spec(420)) { it }
}
