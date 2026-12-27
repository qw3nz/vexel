package github.qwenz.vexel.render

import android.graphics.ColorMatrix as AColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import github.qwenz.vexel.data.Node
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Правка вставленных картинок: цветокоррекция, готовые фильтры и обрезка. */
object ImageAdjust {
    /** Готовые фильтры: номер -> название по умолчанию (в интерфейсе trOr("imgf_<номер>")). */
    val filters: List<Pair<Int, String>> = listOf(
        0 to "Без фильтра", 1 to "Ч/б", 2 to "Сепия", 3 to "Негатив", 4 to "Тёплый", 5 to "Холодный", 6 to "Выцветший", 7 to "Яркий",
    )

    private fun hue(deg: Float): AColorMatrix {
        val r = deg * PI.toFloat() / 180f
        val c = cos(r); val s = sin(r)
        val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
        return AColorMatrix(floatArrayOf(
            lr + c * (1 - lr) + s * -lr, lg + c * -lg + s * -lg, lb + c * -lb + s * (1 - lb), 0f, 0f,
            lr + c * -lr + s * 0.143f, lg + c * (1 - lg) + s * 0.140f, lb + c * -lb + s * -0.283f, 0f, 0f,
            lr + c * -lr + s * -(1 - lr), lg + c * -lg + s * lg, lb + c * (1 - lb) + s * lb, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))
    }

    private fun contrast(k: Float): AColorMatrix {
        val t = (1f - k) * 127.5f
        return AColorMatrix(floatArrayOf(k, 0f, 0f, 0f, t, 0f, k, 0f, 0f, t, 0f, 0f, k, 0f, t, 0f, 0f, 0f, 1f, 0f))
    }

    private fun shift(r: Float, g: Float, b: Float) =
        AColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, r, 0f, 1f, 0f, 0f, g, 0f, 0f, 1f, 0f, b, 0f, 0f, 0f, 1f, 0f))

    private fun scaleRgb(r: Float, g: Float, b: Float) =
        AColorMatrix(floatArrayOf(r, 0f, 0f, 0f, 0f, 0f, g, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f))

    /** Фильтр цвета слоя-картинки, или null, если ничего не менялось. */
    fun colorFilter(n: Node): ColorFilter? {
        if (!n.hasImageAdjust) return null
        val m = AColorMatrix()
        when (n.imgFilter) {
            1 -> m.postConcat(AColorMatrix().apply { setSaturation(0f) })
            2 -> m.postConcat(AColorMatrix(floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f, 0.349f, 0.686f, 0.168f, 0f, 0f, 0.272f, 0.534f, 0.131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            3 -> m.postConcat(AColorMatrix(floatArrayOf(
                -1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))
            4 -> m.postConcat(scaleRgb(1.12f, 1.0f, 0.86f))
            5 -> m.postConcat(scaleRgb(0.88f, 1.0f, 1.14f))
            6 -> { m.postConcat(contrast(0.78f)); m.postConcat(shift(18f, 18f, 18f)) }
            7 -> { m.postConcat(AColorMatrix().apply { setSaturation(1.5f) }); m.postConcat(contrast(1.12f)) }
        }
        if (n.imgSat != 1f) m.postConcat(AColorMatrix().apply { setSaturation(n.imgSat.coerceIn(0f, 3f)) })
        if (n.imgHue != 0f) m.postConcat(hue(n.imgHue))
        if (n.imgContrast != 1f) m.postConcat(contrast(n.imgContrast.coerceIn(0f, 3f)))
        if (n.imgBright != 0f) { val d = n.imgBright.coerceIn(-1f, 1f) * 255f; m.postConcat(shift(d, d, d)) }
        return ColorFilter.colorMatrix(ColorMatrix(m.array))
    }

    private val cropCache = object : android.util.LruCache<String, ImageBitmap>(6) {}

    /** Вырезанная часть картинки (доли с каждой стороны), результат кэшируется. */
    fun cropped(src: ImageBitmap, asset: String, l: Float, t: Float, r: Float, b: Float): ImageBitmap {
        val key = "$asset|${(l * 1000).toInt()}|${(t * 1000).toInt()}|${(r * 1000).toInt()}|${(b * 1000).toInt()}|${src.width}"
        cropCache.get(key)?.let { return it }
        return runCatching {
            val x = (src.width * l).toInt().coerceIn(0, src.width - 1)
            val y = (src.height * t).toInt().coerceIn(0, src.height - 1)
            val w = (src.width * (1f - l - r)).toInt().coerceIn(1, src.width - x)
            val h = (src.height * (1f - t - b)).toInt().coerceIn(1, src.height - y)
            android.graphics.Bitmap.createBitmap(src.asAndroidBitmap(), x, y, w, h).asImageBitmap()
        }.getOrDefault(src).also { cropCache.put(key, it) }
    }
}
