package github.qwenz.vexel.render

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import github.qwenz.vexel.data.AnimTween
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.Page
import github.qwenz.vexel.data.Project
import android.util.Log
import java.io.File
import java.util.concurrent.ArrayBlockingQueue
import kotlin.math.max
import kotlin.math.roundToInt

/** Параметры видео: длинная сторона в пикселях, кадров в секунду, секунды перехода и паузы на экране, замкнуть в петлю. */
class VideoOptions(
    val maxSide: Int = 1280,
    val fps: Int = 30,
    val moveSec: Float = 0.8f,
    val holdSec: Float = 0.5f,
    val loop: Boolean = false,
    /** Переход между экранами по умолчанию (id из [Transitions]); у экрана может быть свой. */
    val transition: String = Transitions.MORPH,
    /** Качество: бит на пиксель за кадр (0.07 лёгкое, 0.15 обычное, 0.3 высокое). */
    val quality: Float = 0.15f,
    /** Появление из цвета фона в начале и уход в него в конце, секунды (0 - выключено). */
    val fadeSec: Float = 0f,
)

/**
 * Видео из экранов проекта: на каждом экране пауза, между соседними - плавный переход слоёв (см. [AnimTween]).
 * Кадры рисуются теми же средствами, что PNG (стекло и размытие тоже), и кодируются в H.264 (MP4).
 */
object VideoExport {
    private class Step(val from: Int, val to: Int, val frames: Int, val tr: String = Transitions.MORPH) {   // from == to - пауза
        fun isHold() = from == to
    }

    fun frameCount(pages: Int, o: VideoOptions, list: List<Page> = emptyList()): Int = steps(pages, o, list).sumOf { it.frames }

    private fun steps(pages: Int, o: VideoOptions, list0: List<Page>): List<Step> {
        val hold = (o.holdSec * o.fps).roundToInt()
        val list = ArrayList<Step>()
        fun move(i: Int): Step {
            val pg = list0.getOrNull(i)
            val ms = if (pg != null && pg.transitionMs > 0) pg.transitionMs / 1000f else o.moveSec
            val id = pg?.transition?.takeIf { it.isNotEmpty() } ?: o.transition
            return Step(i, if (i < pages - 1) i + 1 else 0, max((ms * o.fps).roundToInt(), 1), id)
        }
        for (i in 0 until pages) {
            if (hold > 0 || i == pages - 1 && !o.loop) list += Step(i, i, max(hold, 1))
            if (i < pages - 1) list += move(i)
            else if (o.loop && pages > 1) list += move(i)
        }
        return list
    }

    /** Размер кадра: длинная сторона [VideoOptions.maxSide], стороны кратны 16 (так принимают любые кодеки). */
    fun frameSize(p: Project, o: VideoOptions): Pair<Int, Int> {
        val k = o.maxSide.toFloat() / max(p.width, p.height)
        fun al(v: Float) = (((v * k) / 16f).roundToInt() * 16).coerceAtLeast(16)
        return al(p.width) to al(p.height)
    }

    /** Кодирует [project] (экраны в [Project.pages]) в MP4-файл [out]. false - отменено или не вышло. */
    fun encode(project: Project, o: VideoOptions, out: File, progress: (Float) -> Unit, cancelled: () -> Boolean): Boolean {
        val pages = project.pageProjects().map { it.nodes }
        if (pages.size < 2) return false
        val (w, h) = frameSize(project, o)
        val plan = steps(pages.size, o, project.pages)
        val total = plan.sumOf { it.frames }
        val render = cachedRender(project, w, h)
        var stepIdx = 0; var inStep = 0
        // картинки двух экранов для текущего перехода считаются один раз на переход
        var pairKey = -1
        var bmpA: Bitmap? = null; var bmpB: Bitmap? = null
        val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val px = IntArray(w * h)
        val bg = project.background
        val pixelsAt: (Int) -> IntArray = pixelsAt@{
            val st = plan[stepIdx]
            val k = (inStep + 1f) / st.frames
            val res: IntArray = if (st.from == st.to) render(pages[st.from])
            else if (Transitions.isMorph(st.tr)) render(AnimTween.frame(pages[st.from], pages[st.to], AnimTween.ease(k)))
            else {
                if (pairKey != stepIdx) {
                    bmpA?.recycle(); bmpB?.recycle()
                    bmpA = Bitmap.createBitmap(render(pages[st.from]).copyOf(), w, h, Bitmap.Config.ARGB_8888)
                    bmpB = Bitmap.createBitmap(render(pages[st.to]).copyOf(), w, h, Bitmap.Config.ARGB_8888)
                    pairKey = stepIdx
                }
                Transitions.render(st.tr, bmpA!!, bmpB!!, k, frame, bg)
                frame.getPixels(px, 0, w, 0, 0, w, h)
                px
            }
            inStep++
            if (inStep >= st.frames) { stepIdx++; inStep = 0 }
            res
        }
        val fadeFrames = (o.fadeSec * o.fps).roundToInt()
        val withFade: (Int) -> IntArray = if (fadeFrames <= 0) pixelsAt else { i ->
            val src = pixelsAt(i)
            val d = minOf(i, total - 1 - i)
            if (d >= fadeFrames) src else fadeTo(src, bg, d / fadeFrames.toFloat())
        }
        // кадры без состояния (пауза и морф) можно считать в нескольких потоках сразу; переходы-картинки делят общие битмапы
        val pure: ((Int) -> IntArray)? = if (plan.any { !it.isHold() && !Transitions.isMorph(it.tr) }) null else {
            val starts = IntArray(plan.size); var acc = 0
            for (i in plan.indices) { starts[i] = acc; acc += plan[i].frames }
            val lock = Any()
            var holdKey = -1; var holdPx: IntArray? = null
            val one: (Int) -> IntArray = one@{ i ->
                var si = plan.size - 1
                while (si > 0 && starts[si] > i) si--
                val st = plan[si]
                val src: IntArray = if (st.from == st.to) {
                    synchronized(lock) { if (holdKey == si) holdPx else null } ?: renderFrameArgb(project, pages[st.from], w, h).also {
                        synchronized(lock) { holdKey = si; holdPx = it }
                    }
                } else renderFrameArgb(project, AnimTween.frame(pages[st.from], pages[st.to], AnimTween.ease((i - starts[si] + 1f) / st.frames)), w, h)
                if (fadeFrames <= 0) src else {
                    val d = minOf(i, total - 1 - i)
                    if (d >= fadeFrames) src else fadeTo(src, bg, d / fadeFrames.toFloat())
                }
            }
            one
        }
        try {
            return run(project, w, h, o.fps, total, withFade, o.quality, out, progress, cancelled, pure)
        } finally {
            bmpA?.recycle(); bmpB?.recycle(); frame.recycle()
        }
    }

    /** Смешивает кадр с цветом [bg] (k = 0 - целиком фон, 1 - кадр как есть) в новом массиве. */
    private fun fadeTo(src: IntArray, bg: Int, k: Float): IntArray {
        val a = (k.coerceIn(0f, 1f) * 256).toInt()
        val br = (bg shr 16) and 255; val bgG = (bg shr 8) and 255; val bb = bg and 255
        val out = IntArray(src.size)
        for (i in src.indices) {
            val c = src[i]
            val r = (br * (256 - a) + ((c shr 16) and 255) * a) shr 8
            val g = (bgG * (256 - a) + ((c shr 8) and 255) * a) shr 8
            val b = (bb * (256 - a) + (c and 255) * a) shr 8
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    /** Рисует слои в пиксели; одинаковые подряд кадры (пауза) считаются один раз. */
    private fun cachedRender(project: Project, w: Int, h: Int): (List<Node>) -> IntArray {
        var prevNodes: List<Node>? = null
        var prevPx: IntArray? = null
        return { nodes ->
            val pn = prevNodes; val pp = prevPx
            if (pn != null && pp != null && (pn === nodes || pn == nodes)) pp
            else renderFrameArgb(project, nodes, w, h).also { prevNodes = nodes; prevPx = it }
        }
    }

    /** Кодирует записанное в режиме игры: [frames] - слои каждого кадра, [fps] - частота записи. */
    fun encodeRecording(project: Project, frames: List<List<Node>>, fps: Int, maxSide: Int, out: File, progress: (Float) -> Unit, cancelled: () -> Boolean, quality: Float = 0.15f): Boolean {
        if (frames.size < 2) return false
        val (w, h) = frameSize(project, VideoOptions(maxSide, fps))
        val render = cachedRender(project, w, h)
        return run(project, w, h, fps, frames.size, { render(frames[it]) }, quality, out, progress, cancelled,
            { renderFrameArgb(project, frames[it], w, h) })
    }

    private fun run(
        project: Project, w: Int, h: Int, fps: Int, total: Int, pixelsAt: (Int) -> IntArray, quality: Float,
        out: File, progress: (Float) -> Unit, cancelled: () -> Boolean, pure: ((Int) -> IntArray)? = null,
    ): Boolean {
        if (ExportTuning.surface) {
            val r = runSurface(w, h, fps, total, pixelsAt, quality, out, progress, cancelled, pure)
            if (r != null) return r
            // поверхность кодека не открылась на этом устройстве: идём обычным путём через YUV-буферы
        }
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxStarted = false
        val t0 = System.nanoTime()
        var tFrame = 0L; var tYuv = 0L
        val pre = makeSource(total, w, h, pixelsAt, pure)
        try {
            val format = MediaFormat.createVideoFormat("video/avc", w, h).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, (w * h * fps * quality).toInt().coerceIn(1_500_000, 24_000_000))
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec = MediaCodec.createEncoderByType("video/avc")
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val info = MediaCodec.BufferInfo()
            var frame = 0; var inDone = false; var outDone = false; var track = -1
            while (!outDone) {
                if (cancelled()) return false
                if (!inDone) {
                    val i = codec.dequeueInputBuffer(5000)
                    if (i >= 0) {
                        val pts = frame * 1_000_000L / fps
                        if (frame >= total) {
                            codec.queueInputBuffer(i, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true
                        } else {
                            val img = codec.getInputImage(i)
                            if (img == null) return false
                            val tf = System.nanoTime()
                            val argb = if (pre != null) pre.next() else pixelsAt(frame)
                            val ty = System.nanoTime()
                            fillYuv(img, argb, w, h)
                            val te = System.nanoTime()
                            tFrame += ty - tf; tYuv += te - ty
                            pre?.release(argb)
                            codec.queueInputBuffer(i, 0, w * h * 3 / 2, pts, 0)
                            frame++
                            progress(frame.toFloat() / total)
                        }
                    }
                }
                val o2 = codec.dequeueOutputBuffer(info, 5000)
                when {
                    o2 == MediaCodec.INFO_TRY_AGAIN_LATER -> {}
                    o2 == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start(); muxStarted = true }
                    o2 >= 0 -> {
                        val buf = codec.getOutputBuffer(o2)
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (buf != null && info.size > 0 && muxStarted) {
                            buf.position(info.offset); buf.limit(info.offset + info.size)
                            muxer.writeSampleData(track, buf, info)
                        }
                        codec.releaseOutputBuffer(o2, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                    }
                }
            }
            return muxStarted
        } catch (e: Throwable) {
            return false
        } finally {
            pre?.close()
            runCatching {
                val all = (System.nanoTime() - t0) / 1_000_000
                Log.i("QwelExport", "видео ${w}x$h, кадров $total: всего $all мс, ждали кадр ${tFrame / 1_000_000} мс, YUV ${tYuv / 1_000_000} мс, " +
                    "экспериментальный=${ExportTuning.experimental}, Rust=${NativeExport.active}, потоков ${ExportTuning.threads}")
            }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxStarted) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    /**
     * Экспорт через входную поверхность кодека: кадр рисуется на неё, цвет в YUV переводит сам (аппаратный) кодек,
     * ни fillYuv, ни Rust-YUV не нужны. Метки времени у кадров с поверхности берутся из часов, поэтому при записи в MP4
     * они заменяются на ровные n / fps (на каждый входной кадр приходит один выходной).
     * null - не удалось даже начать (тогда вызывающий пробует обычный путь), true/false - итог.
     */
    private fun runSurface(
        w: Int, h: Int, fps: Int, total: Int, pixelsAt: (Int) -> IntArray, quality: Float,
        out: File, progress: (Float) -> Unit, cancelled: () -> Boolean, pure: ((Int) -> IntArray)? = null,
    ): Boolean? {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var surface: android.view.Surface? = null
        var muxStarted = false
        var started = false
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pre = makeSource(total, w, h, pixelsAt, pure)
        val t0 = System.nanoTime()
        try {
            val format = MediaFormat.createVideoFormat("video/avc", w, h).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, (w * h * fps * quality).toInt().coerceIn(1_500_000, 24_000_000))
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec = MediaCodec.createEncoderByType("video/avc")
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            surface = codec.createInputSurface()
            codec.start()
            muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            started = true

            val info = MediaCodec.BufferInfo()
            var track = -1
            var written = 0L
            var lastArgb: IntArray? = null
            var hw = android.os.Build.VERSION.SDK_INT >= 26   // аппаратный холст: картинка уходит на видеокарту, а не копируется процессором
            var outDone = false
            // забирает готовые выходные буферы; wait - сколько ждать (мкс)
            fun drain(wait: Long) {
                while (true) {
                    val o = codec.dequeueOutputBuffer(info, wait)
                    when {
                        o == MediaCodec.INFO_TRY_AGAIN_LATER -> return
                        o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start(); muxStarted = true }
                        o >= 0 -> {
                            val buf = codec.getOutputBuffer(o)
                            val config = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                            if (config) info.size = 0
                            if (buf != null && info.size > 0 && muxStarted) {
                                buf.position(info.offset); buf.limit(info.offset + info.size)
                                info.presentationTimeUs = written * 1_000_000L / fps
                                muxer.writeSampleData(track, buf, info)
                                written++
                            }
                            codec.releaseOutputBuffer(o, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) { outDone = true; return }
                        }
                    }
                }
            }
            var tRender = 0L; var tDraw = 0L; var tDrain = 0L
            for (frame in 0 until total) {
                if (cancelled()) return false
                val ta = System.nanoTime()
                val argb = if (pre != null) pre.next() else pixelsAt(frame)
                val tb = System.nanoTime()
                if (argb !== lastArgb) { bmp.setPixels(argb, 0, w, 0, 0, w, h); lastArgb = argb }   // пауза: тот же кадр, заливать заново не нужно
                pre?.release(argb)
                val c = if (hw) try { surface.lockHardwareCanvas() } catch (e: Throwable) { hw = false; surface.lockCanvas(null) } else surface.lockCanvas(null)
                try { c.drawBitmap(bmp, 0f, 0f, null) } finally { surface.unlockCanvasAndPost(c) }
                val tc = System.nanoTime()
                drain(0)
                tRender += tb - ta; tDraw += tc - tb; tDrain += System.nanoTime() - tc
                progress((frame + 1f) / total)
            }
            codec.signalEndOfInputStream()
            var guard = 0
            while (!outDone && guard < 4000) { if (cancelled()) return false; drain(5000); guard++ }
            Log.i("QwelExport", "видео через Surface ${w}x$h, кадров $total: ${(System.nanoTime() - t0) / 1_000_000} мс (кадры ${tRender / 1_000_000}, рисование на поверхность ${tDraw / 1_000_000}, кодек ${tDrain / 1_000_000}), записано $written, потоков ${if (pre is Ahead) "несколько" else "один"}, rust ${NativeExport.active}, эксп. ${ExportTuning.experimental}")
            return muxStarted && written > 0
        } catch (e: Throwable) {
            return if (started) false else null
        } finally {
            pre?.close()
            runCatching { surface?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            bmp.recycle()
        }
    }

    /** То же, что [fillYuv], но по полосам в нескольких потоках, а яркость пишется целыми строками. */
    private fun fillYuvFast(img: Image, argb: IntArray, w: Int, h: Int) {
        val yP = img.planes[0]; val uP = img.planes[1]; val vP = img.planes[2]
        ExportTuning.parallelRange(h) { y0, y1 ->
            val yb = yP.buffer.duplicate(); val ub = uP.buffer.duplicate(); val vb = vP.buffer.duplicate()
            val row = ByteArray(w)
            for (y in y0 until y1) {
                val base = y * w
                val even = y and 1 == 0
                for (x in 0 until w) {
                    val c = argb[base + x]
                    val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
                    row[x] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(16, 235).toByte()
                    if (even && x and 1 == 0) {
                        val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(16, 240)
                        val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(16, 240)
                        ub.put((y shr 1) * uP.rowStride + (x shr 1) * uP.pixelStride, u.toByte())
                        vb.put((y shr 1) * vP.rowStride + (x shr 1) * vP.pixelStride, v.toByte())
                    }
                }
                if (yP.pixelStride == 1) { yb.position(y * yP.rowStride); yb.put(row, 0, w) }
                else for (x in 0 until w) yb.put(y * yP.rowStride + x * yP.pixelStride, row[x])
            }
        }
    }

    /**
     * Кадры готовит отдельный поток на шаг-два вперёд, пока основной кормит кодек. Кадры копируются в свои массивы:
     * [pixelsAt] отдаёт общие (один массив переиспользуется и на паузах).
     */
    private interface FrameSource {
        fun next(): IntArray
        fun release(a: IntArray)
        fun close()
    }

    /** Режим «экспериментальный экспорт»: кадры заранее, а для кадров без состояния ещё и в нескольких потоках. null - всё по очереди. */
    private fun makeSource(total: Int, w: Int, h: Int, serial: (Int) -> IntArray, pure: ((Int) -> IntArray)?): FrameSource? {
        if (!ExportTuning.experimental) return null
        // каждый поток держит кадр и промежуточные массивы стекла (грубо 10 кадров памяти): число потоков зависит от запаса кучи,
        // иначе потоки стоят в ожидании сборки мусора (так было в логе при 5 потоках и куче 256 МБ)
        val perWorker = w.toLong() * h * 4 * 10
        val byMem = ((java.lang.Runtime.getRuntime().maxMemory() * 0.55) / perWorker).toInt()
        val workers = minOf(5, ExportTuning.threads - 1, byMem)
        return if (pure != null && workers >= 2 && total > 4) Ahead(total, workers, w * h, pure) else Prefetch(total, w * h, serial)
    }

    /** Несколько потоков считают разные кадры, отдаются они строго по порядку. Массивы общие и только читаются. */
    private class Ahead(val total: Int, workers: Int, size: Int, val produce: (Int) -> IntArray) : FrameSource {
        private val pool = java.util.concurrent.Executors.newFixedThreadPool(workers) { r -> Thread(r, "qwel-frames").apply { isDaemon = true } }
        private val queue = java.util.ArrayDeque<java.util.concurrent.Future<IntArray>>()
        private val window = (96_000_000 / (size.toLong() * 4)).toInt().coerceIn(workers, workers + 2)
        private var submitted = 0

        private fun fill() {
            while (submitted < total && queue.size < window) {
                val i = submitted++
                queue.add(pool.submit(java.util.concurrent.Callable { produce(i) }))
            }
        }

        override fun next(): IntArray {
            fill()
            val f = queue.poll() ?: throw IllegalStateException("нет кадра")
            fill()   // освободившееся место занимаем сразу, пока кадр рисуется на поверхность, а не после
            try { return f.get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
        }

        override fun release(a: IntArray) {}
        override fun close() { pool.shutdownNow() }
    }

    private class Prefetch(val total: Int, size: Int, produce: (Int) -> IntArray) : FrameSource {
        private val ready = ArrayBlockingQueue<Any>(2)
        private val free = ArrayBlockingQueue<IntArray>(4)
        @Volatile private var stop = false
        private val th = Thread({
            try {
                for (i in 0 until total) {
                    val buf = free.take()
                    val src = produce(i)
                    System.arraycopy(src, 0, buf, 0, minOf(size, src.size))
                    if (stop) return@Thread
                    ready.put(buf)
                }
            } catch (e: InterruptedException) {
            } catch (e: Throwable) {
                runCatching { ready.offer(e) }
            }
        }, "qwel-frames")

        init {
            repeat(4) { free.add(IntArray(size)) }
            th.isDaemon = true
            th.start()
        }

        override fun next(): IntArray {
            val o = ready.take()
            if (o is Throwable) throw o
            return o as IntArray
        }

        override fun release(a: IntArray) { free.offer(a) }

        override fun close() { stop = true; th.interrupt() }
    }

    /** ARGB -> YUV 4:2:0 (BT.601, видео-диапазон) прямо в плоскости входного буфера кодека. */
    private fun fillYuv(img: Image, argb: IntArray, w: Int, h: Int) {
        if (NativeExport.active) {
            val pl = img.planes
            if (pl[0].buffer.isDirect && pl[1].buffer.isDirect && pl[2].buffer.isDirect) {
                try {
                    if (NativeExport.yuv(argb, w, h, pl[0].buffer, pl[0].rowStride, pl[0].pixelStride,
                            pl[1].buffer, pl[1].rowStride, pl[1].pixelStride, pl[2].buffer, pl[2].rowStride, pl[2].pixelStride)) return
                } catch (_: Throwable) { NativeExport.wanted = false }
            }
        }
        if (ExportTuning.experimental) { fillYuvFast(img, argb, w, h); return }
        val yP = img.planes[0]; val uP = img.planes[1]; val vP = img.planes[2]
        val yb = yP.buffer; val ub = uP.buffer; val vb = vP.buffer
        for (y in 0 until h) {
            val row = y * w
            val yo = y * yP.rowStride
            for (x in 0 until w) {
                val c = argb[row + x]
                val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
                val yy = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(16, 235)
                yb.put(yo + x * yP.pixelStride, yy.toByte())
                if (y and 1 == 0 && x and 1 == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(16, 240)
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(16, 240)
                    ub.put((y shr 1) * uP.rowStride + (x shr 1) * uP.pixelStride, u.toByte())
                    vb.put((y shr 1) * vP.rowStride + (x shr 1) * vP.pixelStride, v.toByte())
                }
            }
        }
    }
}
