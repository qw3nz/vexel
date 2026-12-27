package github.qwenz.vexel.render

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.max
import kotlin.math.min

/**
 * Нативная часть экспорта (Rust, libqwel_native.so из jniLibs). Библиотеки может не быть: тогда [loaded] = false,
 * и экспорт идёт на Kotlin. [wanted] - переключатель в настройках.
 */
object NativeExport {
    @Volatile var wanted = false

    val loaded: Boolean by lazy { try { System.loadLibrary("qwel_native"); version() > 0 } catch (_: Throwable) { false } }

    /** Нативный путь включён и библиотека на месте. */
    val active: Boolean get() = wanted && loaded

    @JvmStatic external fun version(): Int
    /** Преломление стекла в прямоугольнике x0..x1, y0..y1; dst - копия src. false - не вышло (считает Kotlin). */
    @JvmStatic external fun refract(
        src: IntArray, dst: IntArray, w: Int, h: Int, x0: Int, x1: Int, y0: Int, y1: Int,
        offX: Int, offY: Int, sx: Float, sy: Float, params: FloatArray,
    ): Boolean
    @JvmStatic external fun blur(px: IntArray, w: Int, h: Int, sigma: Float)
    @JvmStatic external fun yuv(
        argb: IntArray, w: Int, h: Int,
        y: java.nio.ByteBuffer, yRowStride: Int, yPixStride: Int,
        u: java.nio.ByteBuffer, uRowStride: Int, uPixStride: Int,
        v: java.nio.ByteBuffer, vRowStride: Int, vPixStride: Int,
    ): Boolean
}

/** «Экспериментальный экспорт»: все ядра в размытии, преломлении и переводе в YUV, кадры готовятся заранее, пока кодек занят. */
object ExportTuning {
    @Volatile var experimental = false

    /** Видео через входную поверхность кодека (без перевода в YUV на процессоре). */
    @Volatile var surface = false

    /** Размытие под стеклом считается на половине разрешения (в 3-4 раза быстрее, на глаз почти не видно). */
    @Volatile var halfBlur = false

    val threads: Int = max(1, min(8, java.lang.Runtime.getRuntime().availableProcessors()))

    private val pool: ExecutorService by lazy {
        Executors.newFixedThreadPool(threads) { r -> Thread(r, "qwel-export").apply { isDaemon = true } }
    }

    /** Делит 0 until [n] на куски по числу ядер и выполняет [body] (с, по) параллельно. Выключено - один вызов. */
    fun parallelRange(n: Int, body: (Int, Int) -> Unit) {
        if (!experimental || threads < 2 || n < 32) { body(0, n); return }
        val step = (n + threads - 1) / threads
        val jobs = ArrayList<Future<*>>()
        var s = 0
        while (s < n) {
            val a = s; val b = min(n, s + step)
            jobs.add(pool.submit(Runnable { body(a, b) }))
            s = b
        }
        for (j in jobs) j.get()
    }
}
