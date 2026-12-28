package android.graphics

import android.content.res.AssetManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asSkiaPath
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeJoin
import java.io.File
import java.io.OutputStream
import kotlin.math.cos
import kotlin.math.sin
import org.jetbrains.skia.Bitmap as SkBitmap
import org.jetbrains.skia.Canvas as SkCanvas
import org.jetbrains.skia.ColorFilter as SkColorFilter
import org.jetbrains.skia.Font as SkFont
import org.jetbrains.skia.Image as SkImage
import org.jetbrains.skia.Paint as SkPaint
import org.jetbrains.skia.Rect as SkRect
import org.jetbrains.skia.Shader as SkShader
import org.jetbrains.skia.Typeface as SkTypeface

// Замены android.graphics поверх Skia: только то, чем пользуется общий код отрисовки.

object Color {
    const val WHITE = -1
    const val BLACK = -16777216
    fun argb(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b
}

class Rect(var left: Int = 0, var top: Int = 0, var right: Int = 0, var bottom: Int = 0) {
    val isEmpty: Boolean get() = left >= right || top >= bottom
}

// Градиенты строит Compose: у Skia их конструкторы меняются между версиями.
open class Shader(internal val compose: androidx.compose.ui.graphics.Shader) {
    enum class TileMode { CLAMP }

    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    internal val sk: SkShader?
        get() = androidx.compose.ui.graphics.Paint().also { it.shader = compose }.asFrameworkPaint().shader
}

private fun stops(c0: Int, c1: Int) = listOf(androidx.compose.ui.graphics.Color(c0), androidx.compose.ui.graphics.Color(c1))

class LinearGradient(x0: Float, y0: Float, x1: Float, y1: Float, c0: Int, c1: Int, mode: Shader.TileMode) :
    Shader(androidx.compose.ui.graphics.LinearGradientShader(Offset(x0, y0), Offset(x1, y1), stops(c0, c1)))

class RadialGradient(x: Float, y: Float, radius: Float, c0: Int, c1: Int, mode: Shader.TileMode) :
    Shader(androidx.compose.ui.graphics.RadialGradientShader(Offset(x, y), radius, stops(c0, c1)))

/** Цветовая матрица 4x5, как android.graphics.ColorMatrix. */
class ColorMatrix() {
    val array = FloatArray(20).also { it[0] = 1f; it[6] = 1f; it[12] = 1f; it[18] = 1f }

    constructor(values: FloatArray) : this() { values.copyInto(array, 0, 0, 20) }

    /** Сначала действует эта матрица, потом [post]. */
    fun postConcat(post: ColorMatrix) {
        val a = post.array
        val b = array.copyOf()
        for (r in 0 until 4) for (c in 0 until 5) {
            var v = if (c == 4) a[r * 5 + 4] else 0f
            for (k in 0 until 4) v += a[r * 5 + k] * b[k * 5 + c]
            array[r * 5 + c] = v
        }
    }

    fun setSaturation(sat: Float) {
        val inv = 1f - sat
        val r = 0.213f * inv; val g = 0.715f * inv; val b = 0.072f * inv
        floatArrayOf(r + sat, g, b, 0f, 0f, r, g + sat, b, 0f, 0f, r, g, b + sat, 0f, 0f, 0f, 0f, 0f, 1f, 0f).copyInto(array)
    }
}

class BlurMaskFilter(radius: Float, style: Blur) {
    enum class Blur { NORMAL }
    /** Та же формула радиус -> сигма, что внутри Android. */
    internal val sigma = radius * 0.57735f + 0.5f
}

/** Шрифт: по умолчанию встроенный Inter, чтобы не зависеть от шрифтов системы. */
class Typeface(internal val sk: SkTypeface?) {
    companion object {
        const val NORMAL = 0
        const val BOLD = 1

        private fun load(bytes: ByteArray): Typeface =
            Typeface(FontMgr.default.makeFromData(Data.makeFromBytes(bytes)) ?: error("bad font"))

        private val byWeight = HashMap<Int, Typeface>()

        private fun builtin(weight: Int): Typeface = byWeight.getOrPut(weight) {
            val name = when {
                weight < 350 -> "Light"
                weight < 450 -> "Regular"
                weight < 550 -> "Medium"
                weight < 650 -> "SemiBold"
                else -> "Bold"
            }
            load(AssetManager().open("fonts/InterSA-$name.otf").use { it.readBytes() })
        }

        val DEFAULT: Typeface by lazy { builtin(400) }

        fun createFromAsset(assets: AssetManager, path: String): Typeface = load(assets.open(path).use { it.readBytes() })
        fun createFromFile(file: File): Typeface = load(file.readBytes())
        fun create(base: Typeface, weight: Int, italic: Boolean): Typeface = if (base === DEFAULT) builtin(weight) else base
        fun create(base: Typeface, style: Int): Typeface = create(base, if (style == BOLD) 700 else 400, false)
    }
}

class Paint() {
    enum class Style { FILL, STROKE }
    enum class Join { ROUND }
    class FontMetrics(val ascent: Float, val descent: Float)

    var isAntiAlias = true
    var color: Int = Color.BLACK
    var alpha: Int
        get() = color ushr 24
        set(v) { color = (color and 0x00FFFFFF) or (v.coerceIn(0, 255) shl 24) }
    var textSize: Float = 12f
    var typeface: Typeface? = null
    var style: Style = Style.FILL
    var strokeWidth: Float = 0f
    var strokeJoin: Join? = null
    var shader: Shader? = null
    var maskFilter: BlurMaskFilter? = null

    constructor(flags: Int) : this() { isAntiAlias = flags and ANTI_ALIAS_FLAG != 0 }

    constructor(other: Paint) : this() {
        isAntiAlias = other.isAntiAlias; color = other.color; textSize = other.textSize; typeface = other.typeface
        style = other.style; strokeWidth = other.strokeWidth; strokeJoin = other.strokeJoin
        shader = other.shader; maskFilter = other.maskFilter
    }

    fun reset() {
        color = Color.BLACK; textSize = 12f; typeface = null; style = Style.FILL; strokeWidth = 0f
        strokeJoin = null; shader = null; maskFilter = null
    }

    internal fun font(): SkFont = SkFont((typeface ?: Typeface.DEFAULT).sk, textSize).apply { isSubpixel = true }

    fun measureText(text: String): Float = font().measureTextWidth(text)

    val fontMetrics: FontMetrics get() = font().metrics.let { FontMetrics(it.ascent, it.descent) }

    internal fun toSkia(): SkPaint {
        val p = SkPaint()
        p.isAntiAlias = isAntiAlias
        p.color = color
        p.mode = if (style == Style.STROKE) PaintMode.STROKE else PaintMode.FILL
        p.strokeWidth = strokeWidth
        if (strokeJoin == Join.ROUND) p.strokeJoin = PaintStrokeJoin.ROUND
        p.shader = shader?.sk
        maskFilter?.let { p.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, it.sigma) }
        return p
    }

    companion object {
        const val ANTI_ALIAS_FLAG = 1
        const val FILTER_BITMAP_FLAG = 2
        const val LINEAR_TEXT_FLAG = 64
        const val SUBPIXEL_TEXT_FLAG = 128
    }
}

/** Матрица 3x3 по строкам: [sx kx tx; ky sy ty; p0 p1 p2]. */
class Matrix {
    val values = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    private fun mul(a: FloatArray, b: FloatArray): FloatArray = FloatArray(9) { i ->
        val r = i / 3; val c = i % 3
        a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
    }

    private fun translation(x: Float, y: Float) = floatArrayOf(1f, 0f, x, 0f, 1f, y, 0f, 0f, 1f)

    fun preTranslate(x: Float, y: Float) { mul(values, translation(x, y)).copyInto(values) }
    fun postTranslate(x: Float, y: Float) { mul(translation(x, y), values).copyInto(values) }

    fun setRotate(degrees: Float, px: Float, py: Float) {
        val a = Math.toRadians(degrees.toDouble())
        val c = cos(a).toFloat(); val s = sin(a).toFloat()
        floatArrayOf(c, -s, px - c * px + s * py, s, c, py - s * px - c * py, 0f, 0f, 1f).copyInto(values)
    }
}

/** Наклон в перспективе, как android.graphics.Camera: сначала поворот вокруг Y, затем вокруг X. */
class Camera {
    private var rx = 0.0
    private var ry = 0.0
    private var distance = 576f

    fun rotateX(degrees: Float) { rx = Math.toRadians(degrees.toDouble()) }
    fun rotateY(degrees: Float) { ry = Math.toRadians(degrees.toDouble()) }
    fun setLocation(x: Float, y: Float, z: Float) { distance = -z * 72f }

    fun getMatrix(m: Matrix) {
        val t = -ry
        val cosT = cos(t).toFloat(); val sinT = sin(t).toFloat()
        val cosP = cos(rx).toFloat(); val sinP = sin(rx).toFloat()
        floatArrayOf(
            cosT, 0f, 0f,
            -sinT * sinP, cosP, 0f,
            -sinT * cosP / distance, -sinP / distance, 1f,
        ).copyInto(m.values)
    }
}

/** Контур: обёртка над контуром Compose. */
class Path(internal val c: androidx.compose.ui.graphics.Path) {
    constructor() : this(androidx.compose.ui.graphics.Path())
    constructor(other: Path) : this(androidx.compose.ui.graphics.Path().apply { addPath(other.c); fillType = other.c.fillType })

    fun transform(m: Matrix) {
        val v = m.values
        val cm = androidx.compose.ui.graphics.Matrix()
        cm[0, 0] = v[0]; cm[1, 0] = v[1]; cm[3, 0] = v[2]
        cm[0, 1] = v[3]; cm[1, 1] = v[4]; cm[3, 1] = v[5]
        c.transform(cm)
    }
}

class Bitmap(internal val sk: SkBitmap) {
    enum class Config { ARGB_8888 }
    enum class CompressFormat { PNG }

    /** Только прозрачность (результат extractAlpha): при рисовании берёт цвет кисти. */
    internal var alphaOnly = false

    val width: Int get() = sk.width
    val height: Int get() = sk.height

    internal fun image(): SkImage = SkImage.makeFromBitmap(sk)

    fun compress(format: CompressFormat, quality: Int, out: OutputStream): Boolean {
        val data = image().encodeToData(EncodedImageFormat.PNG, quality) ?: return false
        out.write(data.bytes)
        return true
    }

    fun extractAlpha(): Bitmap {
        val out = createBitmap(width, height, Config.ARGB_8888)
        val p = SkPaint().apply { colorFilter = SkColorFilter.makeBlend(Color.WHITE, BlendMode.SRC_IN) }
        SkCanvas(out.sk).drawImage(image(), 0f, 0f, p)
        out.alphaOnly = true
        return out
    }

    companion object {
        fun createBitmap(width: Int, height: Int, config: Config): Bitmap {
            val b = SkBitmap()
            b.allocPixels(ImageInfo.makeN32Premul(width, height))
            b.erase(0)
            return Bitmap(b)
        }

        fun createBitmap(src: Bitmap, x: Int, y: Int, width: Int, height: Int): Bitmap {
            val out = createBitmap(width, height, Config.ARGB_8888)
            SkCanvas(out.sk).drawImage(src.image(), -x.toFloat(), -y.toFloat())
            return out
        }
    }
}

object BitmapFactory {
    class Options {
        var inJustDecodeBounds = false
        var inSampleSize = 1
        var outWidth = 0
        var outHeight = 0
        var outMimeType: String? = null
    }

    fun decodeFile(path: String, o: Options = Options()): Bitmap? {
        val bytes = runCatching { File(path).readBytes() }.getOrNull() ?: return null
        val img = runCatching { SkImage.makeFromEncoded(bytes) }.getOrNull() ?: return null
        o.outWidth = img.width
        o.outHeight = img.height
        o.outMimeType = when {
            bytes.size > 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
            bytes.size > 12 && bytes.decodeToString(8, 12) == "WEBP" -> "image/webp"
            bytes.size > 3 && bytes.decodeToString(0, 3) == "GIF" -> "image/gif"
            else -> "image/png"
        }
        if (o.inJustDecodeBounds) return null
        val k = o.inSampleSize.coerceAtLeast(1)
        val w = (img.width / k).coerceAtLeast(1)
        val h = (img.height / k).coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        SkCanvas(out.sk).drawImageRect(img, SkRect.makeWH(w.toFloat(), h.toFloat()))
        return out
    }
}

class Canvas(bitmap: Bitmap) {
    private val sk = SkCanvas(bitmap.sk)

    fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint) {
        val p = SkPaint()
        if (bitmap.alphaOnly) p.colorFilter = SkColorFilter.makeBlend(paint.color, BlendMode.SRC_IN)
        paint.maskFilter?.let { p.imageFilter = ImageFilter.makeBlur(it.sigma, it.sigma, FilterTileMode.DECAL) }
        sk.drawImage(bitmap.image(), left, top, p)
    }
}

internal fun Path.skia() = c.asSkiaPath()
